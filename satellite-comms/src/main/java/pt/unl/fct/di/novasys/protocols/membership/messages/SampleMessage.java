package pt.unl.fct.di.novasys.protocols.membership.messages;

import io.netty.buffer.ByteBuf;
import pt.unl.fct.di.novasys.babel.generic.ProtoMessage;
import pt.unl.fct.di.novasys.network.ISerializer;
import pt.unl.fct.di.novasys.network.data.Host;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

/**
 * Gossip sample message exchanged between satellites during periodic membership
 * maintenance in {@link pt.unl.fct.di.novasys.protocols.membership.GossipOpportunisticMembership}.
 *
 * <p>Each message carries a set of {@link Host} identifiers representing a random
 * subset of the sender's current membership view (including the sender itself).
 * Recipients use these identifiers to discover and connect to new peers.
 *
 * <p>The message is serialised as: a 4-byte host count followed by the binary
 * encoding of each {@link Host} using {@code Host.serializer}.
 */
public class SampleMessage extends ProtoMessage {
    /** Babel message type identifier for gossip sample messages. */
    public static final short MSG_ID = 101;
    /** Stateless serializer/deserializer for {@link SampleMessage}. */
    public static ISerializer<SampleMessage> serializer = new ISerializer<>() {
        @Override
        public void serialize(SampleMessage sm, ByteBuf out) throws IOException {
            out.writeInt(sm.sample.size());
            for (final Host h : sm.sample)
                Host.serializer.serialize(h, out);
        }

        @Override
        public SampleMessage deserialize(ByteBuf in) throws IOException {
            final int s = in.readInt();
            final Set<Host> ss = new HashSet<>(s, 1);
            for (int i = 0; i < s; i++) {
                ss.add(Host.serializer.deserialize(in));
            }
            return new SampleMessage(ss);
        }
    };
    private final Set<Host> sample;

    /**
     * Constructs a sample message containing the given host set.
     *
     * @param sample the membership sample to include; typically a randomised subset of
     *               the sender's current view plus the sender itself.
     */
    public SampleMessage(Set<Host> sample) {
        super(MSG_ID);
        this.sample = sample;
    }

    /**
     * Returns the host set carried in this sample message.
     *
     * @return the set of hosts included in the gossip sample.
     */
    public Set<Host> getSample() {
        return sample;
    }

    @Override
    public String toString() {
        return "SampleMessage{" +
               "sample=" + sample +
               '}';
    }
}