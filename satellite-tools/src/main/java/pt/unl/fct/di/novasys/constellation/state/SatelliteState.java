package pt.unl.fct.di.novasys.constellation.state;

import org.hipparchus.geometry.euclidean.threed.Vector3D;

/**
 * Mutable snapshot of a satellite's kinematic state, identity, and antenna configuration.
 *
 * <p>A {@code SatelliteState} stores the satellite's current Cartesian position and
 * velocity in the EME2000 inertial frame (metres / metres per second), together with the
 * original position and velocity at constellation-generation time so that each satellite
 * can be re-initialised without reloading the full constellation.
 *
 * <p>The {@link AntennaMode} governs how the boresight direction is computed for the
 * inter-satellite link beam-width check performed by
 * {@link pt.unl.fct.di.novasys.visibility.VisibilityCalculator}.
 */
public class SatelliteState {

    /**
     * {@link String#format} pattern used to generate sequential satellite identifiers,
     * e.g. {@code "SAT_0"}, {@code "SAT_1"}, …
     */
    public static final String SAT_ID_FMT = "SAT_%d";

    private final AntennaMode antennaMode;
    private final Vector3D fixedAntennaDirection;
    private final Vector3D initialPosition;
    private final Vector3D initialVelocity;
    private String id;
    private Vector3D position;
    private Vector3D velocity;

    /**
     * Fully-specified constructor setting all kinematic and antenna properties.
     *
     * @param id                     unique satellite identifier (typically formatted with
     *                               {@link #SAT_ID_FMT})
     * @param position               initial Cartesian position in the EME2000 frame (metres)
     * @param velocity               initial Cartesian velocity in the EME2000 frame (m/s)
     * @param antennaMode            strategy for computing the antenna boresight direction;
     *                               must not be {@code null}
     * @param fixedAntennaDirection  unit vector defining the boresight when
     *                               {@code antennaMode == FIXED}; ignored (and may be
     *                               {@code null}) for other modes
     */
    public SatelliteState(String id, Vector3D position, Vector3D velocity, AntennaMode antennaMode, Vector3D fixedAntennaDirection) {
        this.id = id;
        this.initialPosition = new Vector3D(position.getX(), position.getY(), position.getZ());
        this.initialVelocity = new Vector3D(velocity.getX(), velocity.getY(), velocity.getZ());
        this.position = position;
        this.velocity = velocity;
        this.antennaMode = antennaMode;
        this.fixedAntennaDirection = fixedAntennaDirection != null ? fixedAntennaDirection.normalize() : null;
    }

    /**
     * Convenience constructor for omni-directional satellites that do not impose a
     * beam-width constraint.
     *
     * @param id       unique satellite identifier
     * @param position initial Cartesian position in the EME2000 frame (metres)
     * @param velocity initial Cartesian velocity in the EME2000 frame (m/s)
     */
    public SatelliteState(String id, Vector3D position, Vector3D velocity) {
        this(id, position, velocity, AntennaMode.OMNI, null);
    }

    /**
     * Constructor for a directional antenna whose boresight direction is derived from
     * the satellite's state (velocity or nadir) rather than a fixed vector.
     *
     * @param id          unique satellite identifier
     * @param position    initial Cartesian position in the EME2000 frame (metres)
     * @param velocity    initial Cartesian velocity in the EME2000 frame (m/s)
     * @param antennaMode boresight computation strategy; must not be {@link AntennaMode#FIXED}
     *                    when using this constructor (no fixed-direction vector is provided)
     */
    public SatelliteState(String id, Vector3D position, Vector3D velocity, AntennaMode antennaMode) {
        this(id, position, velocity, antennaMode, null);
    }

    /**
     * Returns the unique identifier of this satellite.
     *
     * @return satellite identifier string, e.g. {@code "SAT_0"}
     */
    public String getId() {
        return id;
    }

    /**
     * Updates the unique identifier of this satellite.
     *
     * @param id new satellite identifier; must not be {@code null}
     */
    public void setId(String id) {
        this.id = id;
    }

    /**
     * Returns the position at the time the satellite state was first constructed (the
     * constellation-generation epoch).
     *
     * @return initial Cartesian position in the EME2000 frame (metres); immutable copy
     */
    public Vector3D getInitialPosition() {
        return initialPosition;
    }

    /**
     * Returns the velocity at the time the satellite state was first constructed (the
     * constellation-generation epoch).
     *
     * @return initial Cartesian velocity in the EME2000 frame (m/s); immutable copy
     */
    public Vector3D getInitialVelocity() {
        return initialVelocity;
    }

    /**
     * Returns the satellite's current Cartesian position in the EME2000 frame.
     *
     * @return current position in metres
     */
    public Vector3D getPosition() {
        return position;
    }

    /**
     * Updates the satellite's current position.  A defensive copy of the provided vector
     * is stored so that callers retain ownership of their original object.
     *
     * @param position new Cartesian position in the EME2000 frame (metres)
     */
    public void setPosition(Vector3D position) {
        this.position = new Vector3D(position.getX(), position.getY(), position.getZ());
    }

    /**
     * Returns the satellite's current Cartesian velocity in the EME2000 frame.
     *
     * @return current velocity in m/s
     */
    public Vector3D getVelocity() {
        return velocity;
    }

    /**
     * Updates the satellite's current velocity.  A defensive copy of the provided vector
     * is stored so that callers retain ownership of their original object.
     *
     * @param velocity new Cartesian velocity in the EME2000 frame (m/s)
     */
    public void setVelocity(Vector3D velocity) {
        this.velocity = new Vector3D(velocity.getX(), velocity.getY(), velocity.getZ());
    }

    /**
     * Returns the antenna boresight computation mode configured for this satellite.
     *
     * @return antenna mode; never {@code null}
     */
    public AntennaMode getAntennaMode() {
        return antennaMode;
    }

    /**
     * Returns the pre-normalised fixed boresight direction, or {@code null} if the
     * antenna mode is not {@link AntennaMode#FIXED}.
     *
     * @return unit boresight vector, or {@code null}
     */
    public Vector3D getFixedAntennaDirection() {
        return fixedAntennaDirection;
    }

    /**
     * Computes the antenna boresight unit vector according to the current
     * {@link AntennaMode}.
     *
     * <ul>
     *   <li>{@link AntennaMode#VELOCITY} — normalised velocity vector</li>
     *   <li>{@link AntennaMode#NADIR} — normalised negated position vector</li>
     *   <li>{@link AntennaMode#FIXED} — the pre-stored fixed direction</li>
     *   <li>{@link AntennaMode#OMNI} — {@code null} (no beam constraint)</li>
     * </ul>
     *
     * @return unit boresight vector, or {@code null} for omni-directional mode
     */
    public Vector3D computeBoresight() {
        return switch (getAntennaMode()) {
            case VELOCITY -> getVelocity().normalize();
            case NADIR -> getPosition().negate().normalize();
            case FIXED -> getFixedAntennaDirection();
            case OMNI -> null;
        };
    }

    @Override
    public String toString() {
        return "SatelliteState{" +
               "antennaMode=" + antennaMode +
               ", fixedAntennaDirection=" + fixedAntennaDirection +
               ", initialPosition=" + initialPosition +
               ", initialVelocity=" + initialVelocity +
               ", id='" + id + '\'' +
               ", position=" + position +
               ", velocity=" + velocity +
               '}';
    }
}