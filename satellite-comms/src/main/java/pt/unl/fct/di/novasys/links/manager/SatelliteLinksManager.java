package pt.unl.fct.di.novasys.links.manager;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import pt.unl.fct.di.novasys.constellation.ConstellationType;
import pt.unl.fct.di.novasys.constellation.SatelliteNetwork;
import pt.unl.fct.di.novasys.constellation.state.SatellitePropagationData;
import pt.unl.fct.di.novasys.constellation.state.SatelliteState;
import pt.unl.fct.di.novasys.data.DirectoryDataLoader;
import pt.unl.fct.di.novasys.links.manager.listeners.NewTimeslotListener;
import pt.unl.fct.di.novasys.links.manager.listeners.PositionUpdateListener;
import pt.unl.fct.di.novasys.links.manager.parser.HostsConfigParser;
import pt.unl.fct.di.novasys.network.data.Host;
import pt.unl.fct.di.novasys.utils.PropertiesLoader;
import pt.unl.fct.di.novasys.visibility.SyntheticVisibilityMatrix;
import pt.unl.fct.di.novasys.visibility.VisibilityCalculator;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Central manager for inter-satellite link state in the satellite swarm system.
 *
 * <p>Maintains a map of all known satellites (identified by their network {@link Host})
 * together with their current orbital state ({@link SatelliteLinkInfo}). Provides the
 * core link-admission decision ({@link #canCommunicate}) used by
 * {@link pt.unl.fct.di.novasys.links.channels.RestrictedTCPChannel} to gate TCP
 * connections, and exposes hooks for the orbit simulation to push position and velocity
 * updates.
 *
 * <p>Three visibility modes are supported, selected at construction time:
 * <ol>
 *   <li><strong>Real orbital mechanics</strong> – uses a {@code VisibilityCalculator}
 *       to compute line-of-sight between satellite pairs based on current ECI positions.</li>
 *   <li><strong>Synthetic visibility matrix</strong> – uses a pre-computed random
 *       {@link pt.unl.fct.di.novasys.visibility.SyntheticVisibilityMatrix} with
 *       configurable connectivity density (enabled by {@code synthetic_visibility=true}).</li>
 *   <li><strong>Total visibility</strong> – every pair of satellites is always considered
 *       reachable (enabled by {@code total_visibility=true}; useful for debugging).</li>
 * </ol>
 *
 * <p>All state-mutating operations ({@link #updatePosition}, {@link #newTimeslot},
 * {@link #advanceTimeslot}, {@link #changeStatus}) are guarded by an internal
 * {@link java.util.concurrent.locks.ReentrantLock} to allow concurrent access from the
 * simulation thread and the Netty event-loop.
 *
 * <h3>Registered listeners</h3>
 * <ul>
 *   <li>{@link PositionUpdateListener} – notified after every call to
 *       {@link #updatePosition}.</li>
 *   <li>{@link NewTimeslotListener} – notified after every call to
 *       {@link #newTimeslot} or {@link #advanceTimeslot}.</li>
 * </ul>
 */
public class SatelliteLinksManager {
    /** Default path to the geophysical data directory consumed by the orbit propagator. */
    public static final String GEOPHYSICAL_DATA_PATH_DEFAULT = "./geophysical-data";
    /** Default path to the orbit configuration {@code .properties} file. */
    public static final String ORBIT_CONFIG_PATH_DEFAULT = "./config-orbit.properties";
    private static final String PROPAGATION_DURATION_PROP = "propagation_duration";
    private static final String PROPAGATION_DURATION_DEFAULT = "4000";
    private static final String PROPAGATION_TIME_STEP_PROP = "propagation_time_step";
    private static final String PROPAGATION_TIME_STEP_DEFAULT = "10";
    private static final String SAT_ID_SPLIT_REGEX = "_";
    private final Map<Host, SatelliteLinkInfo> satellites;
    private final VisibilityCalculator visibilityCalculator;
    private final ReentrantLock lock;
    private final List<PositionUpdateListener> positionUpdateListeners;
    private final List<NewTimeslotListener> newTimeslotListeners;
    private final SyntheticVisibilityMatrix syntheticVisibilityMatrix;
    private final boolean totalVisibility;
    private final AtomicBoolean blockCommunication;

    /**
     * Constructs the link manager and initialises the satellite network.
     *
     * <p>Loads the hosts configuration and orbit properties, creates one
     * {@link SatelliteLinkInfo} per satellite, and configures the visibility subsystem.
     *
     * @param hostsConfigPath    path to the JSON hosts configuration file (e.g.,
     *                           {@code hosts.json}).
     * @param orbitConfigPath    path to the orbit propagation {@code .properties} file.
     * @param myself             the local satellite host; used to normalise the host list
     *                           so that the local node is always assigned a deterministic
     *                           satellite index.
     * @param syntheticVisibility when {@code true}, a random
     *                            {@link pt.unl.fct.di.novasys.visibility.SyntheticVisibilityMatrix}
     *                            is used instead of real orbital mechanics.
     * @param totalVisibility    when {@code true}, all satellite pairs are always considered
     *                           mutually visible, overriding all other visibility logic.
     */
    public SatelliteLinksManager(String hostsConfigPath, String orbitConfigPath, Host myself, boolean syntheticVisibility, boolean totalVisibility) {
        final Properties orbitProps = PropertiesLoader.load(orbitConfigPath);
        satellites = createSatelliteNetwork(hostsConfigPath, orbitProps, myself);
        visibilityCalculator = new VisibilityCalculator(orbitProps);
        lock = new ReentrantLock();
        positionUpdateListeners = new CopyOnWriteArrayList<>();
        newTimeslotListeners = new CopyOnWriteArrayList<>();
        final double connectivityPercentage = Double.parseDouble(orbitProps.getProperty(SyntheticVisibilityMatrix.CONNECTIVITY_PERCENTAGE_PROP, SyntheticVisibilityMatrix.CONNECTIVITY_PERCENTAGE_DEFAULT));
        final boolean isConnected = Boolean.parseBoolean(orbitProps.getProperty(SyntheticVisibilityMatrix.IS_CONNECTED_PROP, SyntheticVisibilityMatrix.IS_CONNECTED_DEFAULT));
        this.syntheticVisibilityMatrix = syntheticVisibility ? new SyntheticVisibilityMatrix(satellites.size(), calculateNumOfTimeslots(orbitProps), connectivityPercentage, isConnected) : null;
        this.totalVisibility = totalVisibility;
        blockCommunication = new AtomicBoolean(false);
    }

    public static void main(String[] args) throws UnknownHostException {
        new DirectoryDataLoader(GEOPHYSICAL_DATA_PATH_DEFAULT).loadData();
        final Host h1 = new Host(InetAddress.getByName("127.0.0.1"), 12345);
        final Host h2 = new Host(InetAddress.getByName("127.0.0.1"), 12346);
        final Host h3 = new Host(InetAddress.getByName("127.0.0.1"), 12347);
        final Host h4 = new Host(InetAddress.getByName("127.0.0.1"), 12348);
        final Host h5 = new Host(InetAddress.getByName("127.0.0.1"), 12349);
        SatelliteLinksManager manager = new SatelliteLinksManager(HostsConfigParser.DEFAULT_CONFIG_PATH, ORBIT_CONFIG_PATH_DEFAULT, h1, false, false);

        System.out.println("Host 1 can communicate with host 2: " + manager.canCommunicate(h1, h2));
        System.out.println("Host 1 can communicate with host 3: " + manager.canCommunicate(h1, h3));
        System.out.println("Host 1 can communicate with host 4: " + manager.canCommunicate(h1, h4));
        System.out.println("Host 1 can communicate with host 5: " + manager.canCommunicate(h1, h5));
        System.out.println();

        System.out.println("Host 2 can communicate with host 1: " + manager.canCommunicate(h2, h1));
        System.out.println("Host 2 can communicate with host 3: " + manager.canCommunicate(h2, h3));
        System.out.println("Host 2 can communicate with host 4: " + manager.canCommunicate(h2, h4));
        System.out.println("Host 2 can communicate with host 5: " + manager.canCommunicate(h2, h5));
        System.out.println();

        System.out.println("Host 3 can communicate with host 1: " + manager.canCommunicate(h3, h1));
        System.out.println("Host 3 can communicate with host 2: " + manager.canCommunicate(h3, h2));
        System.out.println("Host 3 can communicate with host 4: " + manager.canCommunicate(h3, h4));
        System.out.println("Host 3 can communicate with host 5: " + manager.canCommunicate(h3, h5));
        System.out.println();

        System.out.println("Host 4 can communicate with host 1: " + manager.canCommunicate(h4, h1));
        System.out.println("Host 4 can communicate with host 2: " + manager.canCommunicate(h4, h2));
        System.out.println("Host 4 can communicate with host 3: " + manager.canCommunicate(h4, h3));
        System.out.println("Host 4 can communicate with host 5: " + manager.canCommunicate(h4, h5));
        System.out.println();

        System.out.println("Host 5 can communicate with host 1: " + manager.canCommunicate(h5, h1));
        System.out.println("Host 5 can communicate with host 2: " + manager.canCommunicate(h5, h2));
        System.out.println("Host 5 can communicate with host 3: " + manager.canCommunicate(h5, h3));
        System.out.println("Host 5 can communicate with host 4: " + manager.canCommunicate(h5, h4));
    }

    /**
     * Creates a satellite network from the hosts configuration and orbit properties.
     *
     * <p>Loads and normalises the host list (ensuring {@code myself} is included and the
     * ordering is deterministic), generates propagation data for a LEO global constellation,
     * and maps each host to a {@link SatelliteLinkInfo} keyed by its index-based satellite
     * identifier.
     *
     * @param hostsConfigPath path to the JSON hosts configuration file.
     * @param orbitProps      loaded orbit propagation properties.
     * @param myself          the local host used to normalise and sort the host list.
     * @return a mutable, concurrent map of all satellite hosts to their link-info records.
     */
    public static Map<Host, SatelliteLinkInfo> createSatelliteNetwork(String hostsConfigPath, Properties orbitProps, Host myself) {
        final Map<Host, SatelliteLinkInfo> sats = new ConcurrentHashMap<>();
        final List<String> hosts = HostsConfigParser.loadNormalizedConfig(hostsConfigPath, myself);
        final List<SatellitePropagationData> satellitesPropagationData = SatelliteNetwork.createSatelliteNetwork(hosts.size(), ConstellationType.LEO_GLOBAL, orbitProps);
        for (int i = 0; i < hosts.size(); i++) {
            final SatellitePropagationData propagationData = satellitesPropagationData.get(i);
            propagationData.getState().setId(String.format(SatelliteState.SAT_ID_FMT, i));
            final Host host = HostsConfigParser.parseHost(hosts.get(i));
            sats.put(host, new SatelliteLinkInfo(host, propagationData));
        }
        return sats;
    }

    /**
     * Resolves the initial ECI position of the given host in the constellation.
     *
     * <p>Convenience factory method used by
     * {@link pt.unl.fct.di.novasys.protocols.app.DisseminationApp} to seed the local
     * {@link pt.unl.fct.di.novasys.protocols.app.state.SatelliteState} model without
     * needing to construct a full {@link SatelliteLinksManager}.
     *
     * @param hostsConfigPath path to the JSON hosts configuration file.
     * @param orbitConfigPath path to the orbit propagation {@code .properties} file.
     * @param host            the satellite whose initial position is required.
     * @return the initial 3-D position vector (km, ECI frame).
     */
    public static Vector3D getInitialPosition(String hostsConfigPath, String orbitConfigPath, Host host) {
        final Map<Host, SatelliteLinkInfo> satellites = createSatelliteNetwork(hostsConfigPath, PropertiesLoader.load(orbitConfigPath), host);
        return satellites.get(host).getPropagationData().getState().getInitialPosition();
    }

    /**
     * Globally blocks or unblocks all inter-satellite communication checks.
     *
     * <p>When blocked, {@link #canCommunicate} always returns {@code false} regardless of
     * orbital geometry. Used by the membership protocol during timeslot transitions to
     * prevent connections from being established against stale link information.
     *
     * @param block {@code true} to block communication; {@code false} to resume normal
     *              visibility checks.
     */
    public void setBlockCommunication(boolean block) {
        blockCommunication.set(block);
    }

    private int calculateNumOfTimeslots(Properties orbitProps) {
        final int propagationDuration = Integer.parseInt(orbitProps.getProperty(PROPAGATION_DURATION_PROP, PROPAGATION_DURATION_DEFAULT));
        final int propagationTimeStep = Integer.parseInt(orbitProps.getProperty(PROPAGATION_TIME_STEP_PROP, PROPAGATION_TIME_STEP_DEFAULT));
        return propagationDuration / propagationTimeStep;
    }

    /**
     * Registers a listener to be called after every satellite position update.
     *
     * @param listener the listener to add; must not be {@code null}.
     */
    public void registerPositionUpdateListener(PositionUpdateListener listener) {
        positionUpdateListeners.add(listener);
    }

    /**
     * Registers a listener to be called after every timeslot advance.
     *
     * @param listener the listener to add; must not be {@code null}.
     */
    public void registerNewTimeslotListener(NewTimeslotListener listener) {
        newTimeslotListeners.add(listener);
    }

    /**
     * Updates the current ECI position of the given satellite and notifies all
     * registered {@link PositionUpdateListener}s.
     *
     * @param host     the satellite whose position is being updated.
     * @param position the new three-dimensional position vector (km, ECI frame).
     */
    public void updatePosition(Host host, Vector3D position) {
        lock.lock();
        try {
            satellites.get(host).setPosition(position);
        } finally {
            lock.unlock();
        }
        notifyPositionUpdate(host, position);
    }

    private void notifyPositionUpdate(Host host, Vector3D position) {
        for (final PositionUpdateListener pul : positionUpdateListeners) {
            pul.onPositionUpdated(host, position);
        }
    }

    /**
     * Increments the timeslot counter for the given satellite and notifies all
     * registered {@link NewTimeslotListener}s.
     *
     * <p>Called by the dynamic orbit simulation on every scheduled propagation step.
     *
     * @param host the satellite whose timeslot counter should be incremented.
     */
    public void newTimeslot(Host host) {
        lock.lock();
        long timeslot;
        try {
            final SatelliteLinkInfo satelliteInfo = satellites.get(host);
            satelliteInfo.incrementTimeslot();
            timeslot = satelliteInfo.getTimeslot();
        } finally {
            lock.unlock();
        }
        notifyNewTimeslot(host, timeslot);
    }

    private void notifyNewTimeslot(Host host, long timeslot) {
        for (final NewTimeslotListener ntl : newTimeslotListeners) {
            ntl.onNewTimeslot(host, timeslot);
        }
    }

    /**
     * Determines whether {@code senderHost} can currently communicate with
     * {@code receiverHost} given the active visibility mode.
     *
     * <p>Returns {@code false} immediately if a global communication block is in
     * effect. Otherwise, delegates to the configured visibility strategy:
     * total-visibility shortcut, synthetic visibility matrix, or real orbital-mechanics
     * calculation.
     *
     * @param senderHost   the satellite attempting to initiate or maintain communication.
     * @param receiverHost the target satellite.
     * @return {@code true} if the two satellites are mutually visible and communication
     *         is not blocked; {@code false} otherwise.
     */
    public boolean canCommunicate(Host senderHost, Host receiverHost) {
        lock.lock();
        try {
            if (blockCommunication.get()) {
                return false;
            }
            final SatelliteLinkInfo senderInfo = satellites.get(senderHost);
            final SatelliteLinkInfo receiverInfo = satellites.get(receiverHost);
            final int senderIndex = getSatelliteIndex(senderInfo);
            final int receiverIndex = getSatelliteIndex(receiverInfo);
            if (totalVisibility) {
                return true;
            } else if (syntheticVisibilityMatrix != null) {
                return syntheticVisibilityMatrix.areVisible(senderIndex, receiverIndex);
            }
            return visibilityCalculator.areSatellitesVisible(senderInfo.getPropagationData().getState(), receiverInfo.getPropagationData().getState());
        } finally {
            lock.unlock();
        }
    }

    private int getSatelliteIndex(SatelliteLinkInfo info) {
        final String id = info.getPropagationData().getState().getId();
        return Integer.parseInt(id.split(SAT_ID_SPLIT_REGEX)[1]);
    }

    /**
     * Returns an unmodifiable view of all tracked satellites and their link-info records.
     *
     * @return an unmodifiable map from {@link Host} to {@link SatelliteLinkInfo}.
     */
    public Map<Host, SatelliteLinkInfo> getSatellites() {
        return Collections.unmodifiableMap(satellites);
    }

    /**
     * Computes the current predicted up-links and down-links for the given satellite.
     *
     * <p>Iterates over all tracked satellites and calls {@link #canCommunicate} for each
     * pair, partitioning them into reachable and unreachable sets.
     *
     * @param host the satellite for which link predictions are computed.
     * @return a {@link PossibleLinks} snapshot containing the predicted up-link and
     *         down-link sets.
     */
    public PossibleLinks computePossibleLinks(Host host) {
        final List<Host> possibleUpLinks = new ArrayList<>();
        final List<Host> possibleDownLinks = new ArrayList<>();
        satellites.keySet().forEach(h -> {
            if (canCommunicate(host, h)) {
                possibleUpLinks.add(h);
            } else {
                possibleDownLinks.add(h);
            }
        });
        return new PossibleLinks(possibleUpLinks, possibleDownLinks);
    }

    /**
     * Changes the operational status of the given satellite.
     *
     * <p>A non-operational satellite is excluded from all future visibility checks,
     * effectively isolating it from the network until re-enabled.
     *
     * @param host   the satellite whose status is being changed.
     * @param status {@code true} to mark the satellite as operational; {@code false}
     *               to mark it as non-operational.
     */
    public void changeStatus(Host host, boolean status) {
        lock.lock();
        try {
            satellites.get(host).setOperational(status);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Explicitly sets the timeslot for the given satellite to the specified value and
     * notifies all registered {@link NewTimeslotListener}s.
     *
     * <p>Used by the manual orbit simulation when an external controller supplies a
     * specific timeslot index together with new ephemerides, rather than incrementing
     * monotonically.
     *
     * @param host     the satellite whose timeslot is being set.
     * @param timeslot the target timeslot index; must not be in the past when called
     *                 from {@link ManualOrbitPropagationSimulation}.
     */
    public void advanceTimeslot(Host host, int timeslot) {
        lock.lock();
        try {
            final SatelliteLinkInfo satelliteInfo = satellites.get(host);
            satelliteInfo.setTimeslot(timeslot);
        } finally {
            lock.unlock();
        }
        notifyNewTimeslot(host, timeslot);
    }

    /**
     * Updates the current ECI velocity of the given satellite.
     *
     * <p>Velocity is stored in the {@link SatelliteLinkInfo} but is not currently used
     * in visibility calculations; it is kept for completeness when external ephemerides
     * supply full state vectors.
     *
     * @param host     the satellite whose velocity is being updated.
     * @param velocity the new three-dimensional velocity vector (km/s, ECI frame).
     */
    public void updateVelocity(Host host, Vector3D velocity) {
        lock.lock();
        try {
            satellites.get(host).setVelocity(velocity);
        } finally {
            lock.unlock();
        }
    }
}