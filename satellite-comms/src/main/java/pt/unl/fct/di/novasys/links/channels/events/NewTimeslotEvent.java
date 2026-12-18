package pt.unl.fct.di.novasys.links.channels.events;

import pt.unl.fct.di.novasys.network.data.Host;

/**
 * Channel event delivered when the orbit simulation advances to a new timeslot
 * for a specific satellite host.
 *
 * <p>The {@link pt.unl.fct.di.novasys.links.channels.RestrictedTCPChannel} fires this
 * event via {@link pt.unl.fct.di.novasys.links.manager.listeners.NewTimeslotListener#onNewTimeslot}
 * only for the local listen address, so protocols receive timeslot advances exclusively
 * for their own host. The membership protocol converts this event into a
 * {@link pt.unl.fct.di.novasys.protocols.membership.notifications.NewTimeslot}
 * notification broadcast to all subscribers.
 */
public class NewTimeslotEvent extends RestrictedTCPEvent {
    /** Babel channel event identifier for this event type. */
    public static final short EVENT_ID = 501;
    private final Host host;
    private final long timeslot;

    /**
     * Constructs a new timeslot event.
     *
     * @param host     the satellite host for which the timeslot has advanced.
     * @param timeslot the new timeslot index (monotonically increasing).
     */
    public NewTimeslotEvent(Host host, long timeslot) {
        super(EVENT_ID);
        this.host = host;
        this.timeslot = timeslot;
    }

    /**
     * Returns the satellite host for which the timeslot has advanced.
     *
     * @return the host whose orbit simulation epoch was incremented.
     */
    public Host getHost() {
        return host;
    }

    /**
     * Returns the new timeslot index.
     *
     * @return a monotonically increasing counter representing the current orbital epoch.
     */
    public long getTimeslot() {
        return timeslot;
    }

    @Override
    public String toString() {
        return "NewTimeslotEvent{" +
               "host=" + host +
               ", timeslot=" + timeslot +
               '}';
    }
}