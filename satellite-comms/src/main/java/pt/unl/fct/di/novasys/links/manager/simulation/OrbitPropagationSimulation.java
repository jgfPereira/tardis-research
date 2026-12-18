package pt.unl.fct.di.novasys.links.manager.simulation;

/**
 * Lifecycle interface for orbit propagation simulations used by the
 * {@link pt.unl.fct.di.novasys.links.channels.RestrictedTCPChannel}.
 *
 * <p>Implementations drive the orbital mechanics that determine when inter-satellite
 * links are available. Two concrete strategies exist:
 * <ul>
 *   <li>{@link DynamicOrbitPropagationSimulation} – schedules periodic propagation
 *       steps at wall-clock intervals using a Quartz scheduler.</li>
 *   <li>{@link ManualOrbitPropagationSimulation} – advances the simulation only when
 *       explicitly triggered by an external controller via
 *       {@link pt.unl.fct.di.novasys.protocols.membership.requests.AdvanceTimeslotRequest}.</li>
 * </ul>
 *
 * <p>The active strategy is selected by the {@code simulation_mode} property
 * ({@code dynamic} or {@code manual}) via {@link SimulationMode}.
 */
public interface OrbitPropagationSimulation {
    /**
     * Starts the orbit propagation simulation.
     *
     * <p>For the dynamic strategy this schedules recurring propagation jobs immediately.
     * For the manual strategy this performs the initial orbit propagation for all
     * satellites and populates the per-host {@link OrbitState} references.
     */
    void start();

    /**
     * Shuts down the simulation and releases all associated resources.
     *
     * <p>After this call no further position updates or timeslot notifications will be
     * generated. Implementations should attempt a clean shutdown without blocking
     * indefinitely.
     */
    void shutdown();
}