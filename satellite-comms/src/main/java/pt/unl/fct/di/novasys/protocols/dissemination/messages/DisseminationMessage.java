package pt.unl.fct.di.novasys.protocols.dissemination.messages;

import io.netty.buffer.ByteBuf;
import org.apache.commons.codec.binary.Hex;
import pt.unl.fct.di.novasys.babel.generic.ProtoMessage;
import pt.unl.fct.di.novasys.network.ISerializer;
import pt.unl.fct.di.novasys.network.data.Host;

import java.io.IOException;
import java.util.UUID;

/**
 * Wire message carrying a disseminated application payload in the
 * {@link pt.unl.fct.di.novasys.protocols.dissemination.EpidemicDissemination} protocol.
 *
 * <p>Each message has a unique identifier ({@code mid}), the host address of the
 * original sender, a target-protocol identifier ({@code toDeliver}), the serialised
 * application payload ({@code content}), and a hop counter incremented by each
 * forwarding node. The message is serialised as:
 * <ol>
 *   <li>8 bytes – most-significant bits of the {@link java.util.UUID}.</li>
 *   <li>8 bytes – least-significant bits of the {@link java.util.UUID}.</li>
 *   <li>{@code Host} binary encoding of the original sender.</li>
 *   <li>2 bytes – target protocol identifier.</li>
 *   <li>4 bytes – content length.</li>
 *   <li>N bytes – raw content bytes.</li>
 *   <li>4 bytes – hop count.</li>
 * </ol>
 */
public class DisseminationMessage extends ProtoMessage {
    /** Babel message type identifier for dissemination messages. */
    public static final short MSG_ID = 201;
    private static final int INITIAL_HOP_COUNT = 0;
    /** Stateless serializer/deserializer for {@link DisseminationMessage}. */
    public static ISerializer<DisseminationMessage> serializer = new ISerializer<>() {
        @Override
        public void serialize(DisseminationMessage dm, ByteBuf out) throws IOException {
            out.writeLong(dm.mid.getMostSignificantBits());
            out.writeLong(dm.mid.getLeastSignificantBits());
            Host.serializer.serialize(dm.sender, out);
            out.writeShort(dm.toDeliver);
            out.writeInt(dm.content.length);
            if (dm.content.length > 0) {
                out.writeBytes(dm.content);
            }
            out.writeInt(dm.hopCount);
        }

        @Override
        public DisseminationMessage deserialize(ByteBuf in) throws IOException {
            final UUID m = new UUID(in.readLong(), in.readLong());
            final Host s = Host.serializer.deserialize(in);
            final short td = in.readShort();
            final int l = in.readInt();
            final byte[] c = new byte[l];
            if (l > 0) {
                in.readBytes(c);
            }
            final int hc = in.readInt();
            return new DisseminationMessage(m, s, td, c, hc);
        }
    };
    private final UUID mid;
    private final Host sender;
    private final short toDeliver;
    private final byte[] content;
    private int hopCount;

    /**
     * Constructs a dissemination message with all fields, including an explicit hop count.
     *
     * @param mid       the unique message identifier.
     * @param sender    the original source host.
     * @param toDeliver the Babel protocol identifier of the delivery target.
     * @param content   the serialised application payload.
     * @param hopCount  the number of hops the message has already traversed.
     */
    public DisseminationMessage(UUID mid, Host sender, short toDeliver, byte[] content, int hopCount) {
        super(MSG_ID);
        this.mid = mid;
        this.sender = sender;
        this.toDeliver = toDeliver;
        this.content = content;
        this.hopCount = hopCount;
    }

    /**
     * Constructs a dissemination message with the hop count initialised to zero,
     * used when injecting a newly originated message.
     *
     * @param mid       the unique message identifier.
     * @param sender    the original source host.
     * @param toDeliver the Babel protocol identifier of the delivery target.
     * @param content   the serialised application payload.
     */
    public DisseminationMessage(UUID mid, Host sender, short toDeliver, byte[] content) {
        this(mid, sender, toDeliver, content, INITIAL_HOP_COUNT);
    }

    /**
     * Returns the unique message identifier used for duplicate suppression.
     *
     * @return the UUID that globally identifies this message.
     */
    public UUID getMid() {
        return mid;
    }

    /**
     * Returns the network address of the satellite that originally created this message.
     *
     * @return the original sender host.
     */
    public Host getSender() {
        return sender;
    }

    /**
     * Returns the Babel protocol identifier to which the payload should be delivered.
     *
     * @return the target protocol ID.
     */
    public short getToDeliver() {
        return toDeliver;
    }

    /**
     * Returns the raw serialised application payload carried by this message.
     *
     * @return the payload bytes; callers should not modify the returned array.
     */
    public byte[] getContent() {
        return content;
    }

    /**
     * Returns the number of hops this message has traversed so far.
     *
     * @return the current hop count, starting at 0 for newly created messages.
     */
    public int getHopCount() {
        return hopCount;
    }

    /**
     * Increments the hop count by one, called by each forwarding node before
     * re-transmitting the message to its neighbours.
     */
    public void incrementHopCount() {
        this.hopCount++;
    }

    @Override
    public String toString() {
        return "DisseminationMessage{" +
               "mid=" + mid +
               ", sender=" + sender +
               ", toDeliver=" + toDeliver +
               ", content=" + Hex.encodeHexString(content) +
               ", hopCount=" + hopCount +
               '}';
    }
}