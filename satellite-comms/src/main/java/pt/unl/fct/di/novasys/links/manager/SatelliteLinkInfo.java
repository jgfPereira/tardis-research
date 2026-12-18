package pt.unl.fct.di.novasys.links.manager;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import pt.unl.fct.di.novasys.constellation.state.SatellitePropagationData;
import pt.unl.fct.di.novasys.network.data.Host;

/**
 * Mutable runtime state record for a single satellite tracked by the
 * {@link SatelliteLinksManager}.
 *
 * <p>Each satellite in the constellation is represented by one instance of this class,
 * which combines the static propagation metadata ({@link SatellitePropagationData})
 * with dynamic, mutable state: the current ECI position and velocity vectors, the
 * current timeslot counter, and a boolean indicating whether the satellite is
 * operationally active.
 *
 * <p>Instances are created during manager initialisation and then mutated by the
 * orbit simulation as time advances. All mutating access from the simulation must be
 * performed inside the lock held by {@link SatelliteLinksManager} to ensure thread safety.
 */
public class SatelliteLinkInfo {
    private static final boolean INITIAL_STATUS = true;
    private static final long INITIAL_TIMESLOT = -1;
    private final Host host;
    private final SatellitePropagationData propagationData;
    private long timeslot;
    private boolean isOperational;

    /**
     * Creates a new link-info record for the given satellite.
     *
     * <p>The satellite is initially operational and its timeslot is set to
     * {@code -1} (before the first simulation step).
     *
     * @param host            the network identity of the satellite.
     * @param propagationData the orbital propagation data including initial state and
     *                        the configured propagator instance.
     */
    public SatelliteLinkInfo(Host host, SatellitePropagationData propagationData) {
        this.host = host;
        this.propagationData = propagationData;
        this.timeslot = INITIAL_TIMESLOT;
        this.isOperational = INITIAL_STATUS;
    }

    public Host getHost() {
        return host;
    }

    public SatellitePropagationData getPropagationData() {
        return propagationData;
    }

    public Vector3D getPosition() {
        return propagationData.getState().getPosition();
    }

    public void setPosition(Vector3D position) {
        propagationData.getState().setPosition(new Vector3D(position.getX(), position.getY(), position.getZ()));
    }

    public Vector3D getVelocity() {
        return propagationData.getState().getVelocity();
    }

    public void setVelocity(Vector3D velocity) {
        propagationData.getState().setVelocity(new Vector3D(velocity.getX(), velocity.getY(), velocity.getZ()));
    }

    public long getTimeslot() {
        return timeslot;
    }

    public void setTimeslot(long timeslot) {
        this.timeslot = timeslot;
    }

    public void incrementTimeslot() {
        this.timeslot++;
    }

    public boolean isOperational() {
        return isOperational;
    }

    public void setOperational(boolean operational) {
        isOperational = operational;
    }

    @Override
    public String toString() {
        return "SatelliteLinkInfo{" +
               "host=" + host +
               ", propagationData=" + propagationData +
               ", timeslot=" + timeslot +
               ", isOperational=" + isOperational +
               '}';
    }
}