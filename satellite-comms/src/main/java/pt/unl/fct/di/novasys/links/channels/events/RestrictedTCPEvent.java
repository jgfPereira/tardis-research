package pt.unl.fct.di.novasys.links.channels.events;

import pt.unl.fct.di.novasys.channel.ChannelEvent;

/**
 * Base class for channel events specific to the {@link pt.unl.fct.di.novasys.links.channels.RestrictedTCPChannel}.
 *
 * <p>Subclasses carry satellite-context data (e.g., updated orbital positions or
 * timeslot counters) that standard Babel TCP channel events do not expose. Protocols
 * register handlers for concrete subclasses via
 * {@code registerChannelEventHandler(channelId, EventType.EVENT_ID, handler)}.
 */
public class RestrictedTCPEvent extends ChannelEvent {
    /**
     * Constructs the event with the given Babel event identifier.
     *
     * @param id the unique event type identifier declared as a constant in the subclass.
     */
    public RestrictedTCPEvent(short id) {
        super(id);
    }
}