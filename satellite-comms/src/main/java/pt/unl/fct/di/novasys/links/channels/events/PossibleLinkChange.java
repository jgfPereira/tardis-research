package pt.unl.fct.di.novasys.links.channels.events;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import pt.unl.fct.di.novasys.links.manager.PossibleLinks;
import pt.unl.fct.di.novasys.network.data.Host;

/**
 * Channel event fired when the local satellite's position update results in a change to
 * its predicted set of reachable (up) and unreachable (down) neighbours.
 *
 * <p>This event is delivered by the {@link pt.unl.fct.di.novasys.links.channels.RestrictedTCPChannel}
 * whenever {@link pt.unl.fct.di.novasys.links.manager.listeners.PositionUpdateListener#onPositionUpdated}
 * is called for the local listen address. The membership protocol uses it to proactively
 * open connections to newly reachable satellites and to evict satellites that have moved
 * out of range.
 */
public class PossibleLinkChange extends RestrictedTCPEvent {
    /** Babel channel event identifier for this event type. */
    public static final short EVENT_ID = 500;
    private final Host host;
    private final Vector3D position;
    private final PossibleLinks possibleLinks;

    /**
     * Constructs a possible-link-change event.
     *
     * @param host          the local satellite host whose position was updated.
     * @param position      the updated three-dimensional position vector (km, ECI frame).
     * @param possibleLinks the computed set of hosts now predicted to be reachable or
     *                      unreachable from {@code host}.
     */
    public PossibleLinkChange(Host host, Vector3D position, PossibleLinks possibleLinks) {
        super(EVENT_ID);
        this.host = host;
        this.position = position;
        this.possibleLinks = possibleLinks;
    }

    /**
     * Returns the local satellite host for which the position was updated.
     *
     * @return the host that triggered the link-change computation.
     */
    public Host getHost() {
        return host;
    }

    /**
     * Returns the updated three-dimensional position of the local satellite.
     *
     * @return position in km relative to the Earth-centred inertial (ECI) frame.
     */
    public Vector3D getPosition() {
        return position;
    }

    /**
     * Returns the predicted link state computed from the updated position.
     *
     * @return a {@link PossibleLinks} record partitioning all known hosts into
     *         those now predicted to be reachable (up-links) and those predicted
     *         to be unreachable (down-links).
     */
    public PossibleLinks getPossibleLinks() {
        return possibleLinks;
    }

    @Override
    public String toString() {
        return "PossibleLinkChange{" +
               "host=" + host +
               ", position=" + position +
               ", possibleLinks=" + possibleLinks +
               '}';
    }
}