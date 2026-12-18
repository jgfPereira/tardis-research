package pt.unl.fct.di.novasys.links.manager.simulation;

import org.hipparchus.geometry.euclidean.threed.Vector3D;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Immutable container for a pre-computed orbit trajectory and a mutable read cursor.
 *
 * <p>Holds the full sequence of ECI position vectors produced by a single run of the
 * orbit propagator, together with an {@link AtomicInteger} index that tracks which
 * position in the sequence has been consumed most recently by the
 * {@link ManualOrbitPropagationSimulation}. When the index reaches the end of the
 * trajectory the simulation re-propagates and replaces this instance with a new one
 * via an atomic compare-and-set on the host's {@code AtomicReference<OrbitState>}.
 */
public class OrbitState {
    /** The starting index value for a freshly created {@code OrbitState}. */
    public static final int INITIAL_INDEX = 0;
    private final List<Vector3D> orbit;
    private final AtomicInteger index;

    /**
     * Constructs an orbit state with a specified initial read cursor.
     *
     * @param orbit the pre-computed sequence of ECI position vectors (km).
     * @param index the starting read position within {@code orbit}.
     */
    public OrbitState(List<Vector3D> orbit, int index) {
        this.orbit = orbit;
        this.index = new AtomicInteger(index);
    }

    /**
     * Constructs an orbit state with the read cursor initialised to
     * {@link #INITIAL_INDEX}.
     *
     * @param orbit the pre-computed sequence of ECI position vectors (km).
     */
    public OrbitState(List<Vector3D> orbit) {
        this(orbit, INITIAL_INDEX);
    }

    /**
     * Returns the full pre-computed orbit trajectory.
     *
     * @return an ordered list of ECI position vectors in km; should not be modified.
     */
    public List<Vector3D> getOrbit() {
        return orbit;
    }

    /**
     * Returns the atomic read-cursor used to track the current position in the
     * orbit trajectory.
     *
     * @return the mutable, thread-safe index into the {@link #getOrbit()} list.
     */
    public AtomicInteger getIndex() {
        return index;
    }

    @Override
    public String toString() {
        return "OrbitState{" +
               "orbit=" + orbit +
               ", index=" + index.get() +
               '}';
    }
}