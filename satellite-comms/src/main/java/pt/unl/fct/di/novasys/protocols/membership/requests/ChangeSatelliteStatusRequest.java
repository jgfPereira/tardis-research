package pt.unl.fct.di.novasys.protocols.membership.requests;

import pt.unl.fct.di.novasys.babel.generic.ProtoRequest;
import pt.unl.fct.di.novasys.network.data.Host;

/**
 * Babel request sent to {@link pt.unl.fct.di.novasys.protocols.membership.GossipOpportunisticMembership}
 * to change the operational status of a specific satellite.
 *
 * <p>When set to non-operational ({@code status = false}), the membership protocol removes
 * the satellite from the active membership view and emits a
 * {@link pt.unl.fct.di.novasys.protocols.membership.notifications.NeighborDown}
 * notification before updating the link manager.
 */
public class ChangeSatelliteStatusRequest extends ProtoRequest {
    /** Babel request type identifier. */
    public static final short REQUEST_ID = 109;
    private final Host satellite;
    private final boolean status;

    /**
     * Constructs a status-change request for the given satellite.
     *
     * @param satellite the satellite host whose operational status is being changed.
     * @param status    {@code true} to mark the satellite as operational;
     *                  {@code false} to mark it as non-operational/failed.
     */
    public ChangeSatelliteStatusRequest(Host satellite, boolean status) {
        super(REQUEST_ID);
        this.satellite = satellite;
        this.status = status;
    }

    /**
     * Returns the satellite host whose status is being changed.
     *
     * @return the affected satellite host.
     */
    public Host getSatellite() {
        return satellite;
    }

    /**
     * Returns the desired operational status.
     *
     * @return {@code true} if the satellite should be operational; {@code false} if it
     *         should be treated as non-operational.
     */
    public boolean getStatus() {
        return status;
    }

    @Override
    public String toString() {
        return "ChangeSatelliteStatusRequest{" +
               "satellite=" + satellite +
               ", status=" + status +
               '}';
    }
}