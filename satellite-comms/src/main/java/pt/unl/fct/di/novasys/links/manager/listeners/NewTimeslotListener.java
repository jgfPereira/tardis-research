package pt.unl.fct.di.novasys.links.manager.listeners;

import pt.unl.fct.di.novasys.network.data.Host;

/**
 * Callback interface for components that need to react when the orbit simulation
 * advances to a new timeslot for a specific satellite.
 *
 * <p>Implementations are registered with {@link pt.unl.fct.di.novasys.links.manager.SatelliteLinksManager}
 * via {@code registerNewTimeslotListener} and are called synchronously (under the
 * manager's internal lock) after each timeslot increment.
 */
public interface NewTimeslotListener {
    /**
     * Called when the orbit simulation increments or explicitly sets the timeslot for
     * the given satellite host.
     *
     * @param host     the satellite whose orbital epoch has advanced.
     * @param timeslot the new (current) timeslot index; monotonically increasing in
     *                 normal operation.
     */
    void onNewTimeslot(Host host, long timeslot);
}