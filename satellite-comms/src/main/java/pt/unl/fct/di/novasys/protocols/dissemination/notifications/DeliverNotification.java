package pt.unl.fct.di.novasys.protocols.dissemination.notifications;

import org.apache.commons.codec.binary.Hex;
import pt.unl.fct.di.novasys.babel.generic.ProtoNotification;
import pt.unl.fct.di.novasys.network.data.Host;

import java.util.UUID;

/**
 * Babel notification emitted by {@link pt.unl.fct.di.novasys.protocols.dissemination.EpidemicDissemination}
 * to deliver a previously unseen application-level message to subscribers.
 *
 * <p>Subscribers such as {@link pt.unl.fct.di.novasys.protocols.app.DisseminationApp}
 * receive this notification once per unique message identifier; duplicate messages are
 * suppressed by the dissemination protocol.
 */
public class DeliverNotification extends ProtoNotification {
    /** Babel notification type identifier. */
    public static final short NOTIFICATION_ID = 202;
    private final Host sender;
    private final UUID msgId;
    private final byte[] msg;
    private final int hopCount;

    /**
     * Constructs a delivery notification.
     *
     * @param msgId    the unique identifier of the delivered message.
     * @param sender   the original host that created and first disseminated the message.
     * @param msg      the raw serialised application payload.
     * @param hopCount the number of hops the message traversed before reaching this node.
     */
    public DeliverNotification(UUID msgId, Host sender, byte[] msg, int hopCount) {
        super(NOTIFICATION_ID);
        this.msgId = msgId;
        this.sender = sender;
        this.msg = msg;
        this.hopCount = hopCount;
    }

    /**
     * Returns the original sender host.
     *
     * @return the host that first created and injected this message into the network.
     */
    public Host getSender() {
        return sender;
    }

    /**
     * Returns the unique message identifier.
     *
     * @return the UUID identifying this message.
     */
    public UUID getMsgId() {
        return msgId;
    }

    /**
     * Returns the raw serialised application payload.
     *
     * @return the payload bytes delivered to the subscribing protocol.
     */
    public byte[] getMsg() {
        return msg;
    }

    /**
     * Returns the hop count at delivery time.
     *
     * @return the number of inter-satellite forwarding hops the message traversed.
     */
    public int getHopCount() {
        return hopCount;
    }

    @Override
    public String toString() {
        return "DeliverNotification{" +
               "sender=" + sender +
               ", msgId=" + msgId +
               ", msg=" + Hex.encodeHexString(msg) +
               ", hopCount=" + hopCount +
               '}';
    }
}