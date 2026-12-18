package pt.unl.fct.di.novasys.protocols.membership.replies;

import pt.unl.fct.di.novasys.babel.generic.ProtoReply;

/**
 * Babel reply sent by {@link pt.unl.fct.di.novasys.protocols.membership.GossipOpportunisticMembership}
 * to confirm that an {@link pt.unl.fct.di.novasys.protocols.membership.requests.AdvanceTimeslotRequest}
 * has been processed and the orbit simulation has advanced to the requested timeslot.
 *
 * <p>This reply carries no payload; its presence alone signals successful completion.
 */
public class AdvanceTimeslotReply extends ProtoReply {
    /** Babel reply type identifier. */
    public static final short REPLY_ID = 106;

    public AdvanceTimeslotReply() {
        super(REPLY_ID);
    }

    @Override
    public String toString() {
        return "AdvanceTimeslotReply{}";
    }
}