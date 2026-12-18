package pt.unl.fct.di.novasys.links.manager.simulation;

import pt.unl.fct.di.novasys.links.manager.SatelliteLinksManager;

import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Enumeration of available orbit propagation simulation modes for the
 * {@link pt.unl.fct.di.novasys.links.channels.RestrictedTCPChannel}.
 *
 * <p>The active mode is selected by the {@code simulation_mode} configuration property
 * (default: {@code "dynamic"}) and controls which {@link OrbitPropagationSimulation}
 * implementation is instantiated when the channel starts.
 */
public enum SimulationMode {
    /** Real-time dynamic simulation; propagation steps are scheduled on a wall-clock timer. */
    DYNAMIC("dynamic"),
    /** Externally-controlled simulation; propagation steps are triggered on demand. */
    MANUAL("manual");
    private static final Map<String, SimulationMode> LOOKUP = new HashMap<>();

    static {
        for (SimulationMode type : SimulationMode.values()) {
            LOOKUP.put(type.id, type);
        }
    }

    private final String id;

    SimulationMode(String id) {
        this.id = id;
    }

    /**
     * Looks up a {@code SimulationMode} by its string identifier (case-insensitive).
     *
     * @param identifier the mode string, e.g., {@code "dynamic"} or {@code "manual"}.
     * @return the matching {@code SimulationMode}, or {@code null} if not found.
     */
    public static SimulationMode fromString(String identifier) {
        return LOOKUP.get(identifier.toLowerCase());
    }

    /**
     * Creates the concrete {@link OrbitPropagationSimulation} implementation for this
     * mode.
     *
     * @param props                  channel configuration properties forwarded to the
     *                               simulation constructor.
     * @param satelliteLinksManager  the link manager that the simulation will drive.
     * @return a new, uninitialised simulation instance (call {@code start()} to begin).
     */
    public OrbitPropagationSimulation getSimulation(Properties props, SatelliteLinksManager satelliteLinksManager) {
        return switch (this) {
            case DYNAMIC -> new DynamicOrbitPropagationSimulation(props, satelliteLinksManager);
            case MANUAL -> new ManualOrbitPropagationSimulation(props, satelliteLinksManager);
        };
    }
}