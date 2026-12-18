package pt.unl.fct.di.novasys.protocols.membership.requests;

import pt.unl.fct.di.novasys.babel.generic.ProtoRequest;

/**
 * Babel request sent to {@link pt.unl.fct.di.novasys.protocols.membership.GossipOpportunisticMembership}
 * to obtain a snapshot of the current active membership set.
 *
 * <p>The membership protocol responds with a
 * {@link pt.unl.fct.di.novasys.protocols.membership.replies.GetMembershipReply}
 * containing the set of currently connected peers.
 */
public class GetMembershipRequest extends ProtoRequest {
    /** Babel request type identifier. */
    public static final short REQUEST_ID = 111;

    public GetMembershipRequest() {
        super(REQUEST_ID);
    }

    @Override
    public String toString() {
        return "GetMembershipRequest{}";
    }
}