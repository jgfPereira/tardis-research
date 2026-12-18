package pt.unl.fct.di.novasys.protocols.membership.notifications;

import pt.unl.fct.di.novasys.babel.generic.ProtoNotification;

/**
 * Babel notification emitted by {@link pt.unl.fct.di.novasys.protocols.membership.GossipOpportunisticMembership}
 * when the orbit simulation advances to a new timeslot.
 *
 * <p>The membership protocol converts the {@link pt.unl.fct.di.novasys.links.channels.events.NewTimeslotEvent}
 * channel event into this application-level notification and broadcasts it to all
 * subscribers. {@link pt.unl.fct.di.novasys.protocols.app.DisseminationApp} uses this
 * notification to advance the timeslot counter in its {@link pt.unl.fct.di.novasys.protocols.app.state.SwarmData}
 * store, so that subsequently received states are correctly attributed to the new epoch.
 */
public class NewTimeslot extends ProtoNotification {
    /** Babel notification type identifier. */
    public static final short NOTIFICATION_ID = 105;
    private final long timeslot;

    /**
     * Constructs a new-timeslot notification.
     *
     * @param timeslot the new (current) timeslot index.
     */
    public NewTimeslot(long timeslot) {
        super(NOTIFICATION_ID);
        this.timeslot = timeslot;
    }

    /**
     * Returns the timeslot index carried in this notification.
     *
     * @return the monotonically increasing timeslot counter representing the current
     *         orbital epoch.
     */
    public long getTimeslot() {
        return timeslot;
    }

    @Override
    public String toString() {
        return "NewTimeslot{" +
               "timeslot=" + timeslot +
               '}';
    }
}