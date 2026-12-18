package pt.unl.fct.di.novasys.protocols.membership.requests;

import pt.unl.fct.di.novasys.babel.generic.ProtoRequest;
import pt.unl.fct.di.novasys.network.data.Host;

import java.util.HashSet;
import java.util.Set;

/**
 * Babel request sent to {@link pt.unl.fct.di.novasys.protocols.membership.GossipOpportunisticMembership}
 * to confirm or correct the current membership view.
 *
 * <p>An external controller (e.g., a Nimbus-based orchestrator) may use this request
 * to provide an authoritative membership set. If {@link #isMembershipCorrect()} returns
 * {@code false} and {@link #getCorrectMembership()} is non-empty, the membership protocol
 * replaces its current view with the supplied set and re-establishes connections to
 * those hosts. In all cases the communication block is lifted after processing.
 */
public class ConfirmMembershipRequest extends ProtoRequest {
    /** Babel request type identifier. */
    public static final short REQUEST_ID = 110;
    private final boolean isMembershipCorrect;
    private final Set<Host> correctMembership;

    /**
     * Constructs a confirmation request with an optional replacement membership set.
     *
     * @param isMembershipCorrect {@code true} if the current membership view is correct
     *                            and no correction is needed; {@code false} if the view
     *                            should be replaced.
     * @param correctMembership   the authoritative membership set; only used when
     *                            {@code isMembershipCorrect} is {@code false} and this
     *                            set is non-empty.
     */
    public ConfirmMembershipRequest(boolean isMembershipCorrect, Set<Host> correctMembership) {
        super(REQUEST_ID);
        this.isMembershipCorrect = isMembershipCorrect;
        this.correctMembership = correctMembership;
    }

    /**
     * Constructs a confirmation request that signals no correction is needed.
     *
     * @param isMembershipCorrect {@code true} to indicate the current view is correct.
     */
    public ConfirmMembershipRequest(boolean isMembershipCorrect) {
        this(isMembershipCorrect, new HashSet<>());
    }

    /**
     * Indicates whether the current membership view is considered correct by the sender.
     *
     * @return {@code true} if no correction is needed; {@code false} if the view should
     *         be replaced with {@link #getCorrectMembership()}.
     */
    public boolean isMembershipCorrect() {
        return isMembershipCorrect;
    }

    /**
     * Returns the authoritative membership set supplied by the sender.
     *
     * @return the set of hosts that should constitute the corrected membership view;
     *         may be empty if no correction is provided.
     */
    public Set<Host> getCorrectMembership() {
        return correctMembership;
    }

    @Override
    public String toString() {
        return "ConfirmMembershipRequest{" +
               "isMembershipCorrect=" + isMembershipCorrect +
               ", correctMembership=" + correctMembership +
               '}';
    }
}