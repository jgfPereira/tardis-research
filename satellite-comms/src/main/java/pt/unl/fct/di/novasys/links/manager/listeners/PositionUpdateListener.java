package pt.unl.fct.di.novasys.links.manager.listeners;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import pt.unl.fct.di.novasys.network.data.Host;

/**
 * Callback interface for components that need to react when a satellite's ECI position
 * is updated by the orbit simulation.
 *
 * <p>Implementations are registered with {@link pt.unl.fct.di.novasys.links.manager.SatelliteLinksManager}
 * via {@code registerPositionUpdateListener}. The {@link pt.unl.fct.di.novasys.links.channels.RestrictedTCPChannel}
 * uses this callback to recompute the set of reachable neighbours and deliver a
 * {@link pt.unl.fct.di.novasys.links.channels.events.PossibleLinkChange} event to the
 * protocol layer when the local satellite's position changes.
 */
public interface PositionUpdateListener {
    /**
     * Called after the position of {@code host} has been updated in the
     * {@link pt.unl.fct.di.novasys.links.manager.SatelliteLinksManager}.
     *
     * @param host        the satellite whose position was updated.
     * @param newPosition the new three-dimensional position vector (km, ECI frame).
     */
    void onPositionUpdated(Host host, Vector3D newPosition);
}