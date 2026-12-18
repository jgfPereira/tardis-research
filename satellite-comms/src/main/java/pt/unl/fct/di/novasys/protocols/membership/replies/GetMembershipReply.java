package pt.unl.fct.di.novasys.protocols.membership.replies;

import pt.unl.fct.di.novasys.babel.generic.ProtoReply;
import pt.unl.fct.di.novasys.network.data.Host;

import java.util.Set;

/**
 * Babel reply sent by {@link pt.unl.fct.di.novasys.protocols.membership.GossipOpportunisticMembership}
 * in response to a {@link pt.unl.fct.di.novasys.protocols.membership.requests.GetMembershipRequest}.
 *
 * <p>Carries a snapshot of the current active membership set at the time the request
 * was processed.
 */
public class GetMembershipReply extends ProtoReply {
    /** Babel reply type identifier. */
    public static final short REPLY_ID = 107;
    private final Set<Host> membership;

    /**
     * Constructs a reply containing the given membership snapshot.
     *
     * @param membership a snapshot of the current active membership set; should be a
     *                   defensive copy to avoid aliasing issues.
     */
    public GetMembershipReply(Set<Host> membership) {
        super(REPLY_ID);
        this.membership = membership;
    }

    /**
     * Returns the membership snapshot carried in this reply.
     *
     * @return the set of currently active member hosts.
     */
    public Set<Host> getMembership() {
        return membership;
    }

    @Override
    public String toString() {
        return "GetMembershipReply{" +
               "membership=" + membership +
               '}';
    }
}