package pt.unl.fct.di.novasys.protocols.membership.requests;

import pt.unl.fct.di.novasys.babel.generic.ProtoRequest;
import pt.unl.fct.di.novasys.network.data.Host;

import java.util.List;
import java.util.Map;

/**
 * Babel request sent to {@link pt.unl.fct.di.novasys.protocols.membership.GossipOpportunisticMembership}
 * to advance the orbit simulation to a specific timeslot and apply new ephemerides for
 * all satellites in the constellation.
 *
 * <p>When processed, the membership protocol forwards the request to the
 * {@link pt.unl.fct.di.novasys.links.channels.RestrictedTCPChannel} and briefly
 * blocks all TCP communication while the link manager updates positions and velocities.
 * An {@link pt.unl.fct.di.novasys.protocols.membership.replies.AdvanceTimeslotReply}
 * is sent back to confirm completion.
 */
public class AdvanceTimeslotRequest extends ProtoRequest {
    /** Babel request type identifier. */
    public static final short REQUEST_ID = 108;
    private final int timeslot;
    private final Map<Host, List<Float>> ephemerides;

    /**
     * Constructs an advance-timeslot request.
     *
     * @param timeslot    the target timeslot index the simulation should jump to.
     * @param ephemerides a map from each satellite {@link Host} to a list of six
     *                    {@code Float} orbital elements {@code [x, y, z, vx, vy, vz]}
     *                    in km and km/s respectively.
     */
    public AdvanceTimeslotRequest(int timeslot, Map<Host, List<Float>> ephemerides) {
        super(REQUEST_ID);
        this.timeslot = timeslot;
        this.ephemerides = ephemerides;
    }

    /**
     * Returns the target timeslot index.
     *
     * @return the target timeslot that the simulation should jump to.
     */
    public int getTimeslot() {
        return timeslot;
    }

    /**
     * Returns the full ephemerides map.
     *
     * @return a map from each satellite host to its six-element orbital element list.
     */
    public Map<Host, List<Float>> getEphemerides() {
        return ephemerides;
    }

    /**
     * Returns the orbital elements for a specific satellite host.
     *
     * @param host the satellite whose orbital elements are requested.
     * @return the six-element list for {@code host}, or {@code null} if not present.
     */
    public List<Float> getEphemeridesForHost(Host host) {
        return ephemerides.get(host);
    }

    @Override
    public String toString() {
        return "AdvanceTimeslotRequest{" +
               "timeslot=" + timeslot +
               ", ephemerides=" + ephemerides +
               '}';
    }
}