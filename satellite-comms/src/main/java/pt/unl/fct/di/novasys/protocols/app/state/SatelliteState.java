package pt.unl.fct.di.novasys.protocols.app.state;


import org.hipparchus.geometry.euclidean.threed.Vector3D;

/**
 * Simplified two-dimensional circular orbital state model for a single satellite.
 *
 * <p>Used by the application layer ({@link pt.unl.fct.di.novasys.protocols.app.DisseminationApp})
 * as the payload disseminated across the swarm. Each instance is initialised with an
 * initial ECI position and timestamp; subsequent calls to {@link #update(long)} advance
 * the modelled position around the orbit using constant angular velocity derived from the
 * initial orbital radius and Earth's standard gravitational parameter.
 *
 * <p>This is a self-contained analytical model — it does not call the Runge-Kutta
 * propagator — and assumes a perfectly circular, equatorial orbit in the XY plane.
 * Receiving nodes use it to predict where the sender satellite should be now, then
 * compare that prediction to the actual received position to compute a propagation-error
 * metric.
 *
 * <p>The class is serialised to/from JSON via Jackson using
 * {@link pt.unl.fct.di.novasys.protocols.app.serialization.SerializationUtils}; the
 * no-arg constructor exists solely for Jackson deserialisation.
 */
public class SatelliteState {
    private static final double EARTH_RADIUS = 6378.0;
    private static final double EARTH_MU = 398600.0;
    private static final double CIRCULAR_ORBIT_ECCENTRICITY = 0.0;
    private static final double KM_TO_METERS = 1000.0;
    private static final Vector3D DUMMY_VELOCITY = new Vector3D(0, 7.5, 0);
    private Vector3D initialPosition;
    private Vector3D initialVelocity;
    private long initialTimestamp;
    private double altitude;
    private double orbitalRadius;
    private double orbitalSpeed;
    private double angularVelocity;
    private Vector3D position;
    private Vector3D velocity;
    private long timestamp;

    /**
     * No-arg constructor required by Jackson for JSON deserialisation.
     */
    public SatelliteState() {
    }

    /**
     * Constructs and fully initialises a satellite state from an initial position and
     * timestamp.
     *
     * <p>Derives orbital radius, altitude, orbital speed, and angular velocity from the
     * norm of {@code position} using the circular-orbit assumption. Sets both the initial
     * and current position/velocity fields.
     *
     * @param position  the initial ECI position vector in km.
     * @param timestamp the wall-clock time in milliseconds corresponding to
     *                  {@code position}.
     */
    public SatelliteState(Vector3D position, long timestamp) {
        this.initialPosition = position;
        this.initialVelocity = DUMMY_VELOCITY;
        this.initialTimestamp = timestamp;

        this.orbitalRadius = position.getNorm();
        this.altitude = orbitalRadius - EARTH_RADIUS;
        this.orbitalSpeed = Math.sqrt(EARTH_MU / orbitalRadius);
        this.angularVelocity = Math.sqrt(EARTH_MU / Math.pow(orbitalRadius, 3));

        this.position = position;
        this.velocity = initialVelocity;
        this.timestamp = timestamp;
    }

    public static void main(String[] args) throws InterruptedException {
        final double altitude = 500.0;
        final double orbitalRadius = 6378.0 + altitude;
        final double angle = 0.0;
        final double x = orbitalRadius * Math.cos(angle);
        final double y = orbitalRadius * Math.sin(angle);
        final Vector3D initialPosition = new Vector3D(x, y, 0);
        final long t0 = System.currentTimeMillis();

        final SatelliteState satellite = new SatelliteState(initialPosition, t0);
        System.out.println("Initial State:");
        System.out.println(satellite);

        Thread.sleep(2000);
        long t1 = System.currentTimeMillis();
        satellite.update(t1);
        System.out.println("Updated State (after ~2s):");
        System.out.println(satellite);

        long t2 = t0 + 10_000;
        satellite.update(t2);
        System.out.println("Updated State (after +10s):");
        System.out.println(satellite);
    }

    /**
     * Advances the orbital state to the given wall-clock time using the analytical
     * circular-orbit propagation model.
     *
     * <p>Computes the new angle by adding {@code angularVelocity * deltaT} to the
     * initial angle derived from {@link #getInitialPosition()}, where {@code deltaT}
     * is the elapsed time in seconds since {@link #getInitialTimestamp()}.
     *
     * @param newTimestamp the new wall-clock time in milliseconds.
     */
    public void update(long newTimestamp) {
        final double deltaT = (newTimestamp - initialTimestamp) / KM_TO_METERS;
        final double theta0 = Math.atan2(initialPosition.getY(), initialPosition.getX());
        final double theta = theta0 + angularVelocity * deltaT;

        final double x = orbitalRadius * Math.cos(theta);
        final double y = orbitalRadius * Math.sin(theta);
        this.position = new Vector3D(x, y, 0);

        this.velocity = new Vector3D(-orbitalSpeed * Math.sin(theta), orbitalSpeed * Math.cos(theta), 0);
        this.timestamp = newTimestamp;
    }

    public Vector3D getInitialPosition() {
        return initialPosition;
    }

    public Vector3D getInitialVelocity() {
        return initialVelocity;
    }

    public long getInitialTimestamp() {
        return initialTimestamp;
    }

    public double getAltitude() {
        return altitude;
    }

    public double getOrbitalRadius() {
        return orbitalRadius;
    }

    public double getOrbitalSpeed() {
        return orbitalSpeed;
    }

    public double getAngularVelocity() {
        return angularVelocity;
    }

    public Vector3D getPosition() {
        return position;
    }

    public Vector3D getVelocity() {
        return velocity;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public double getEarthCenteredDistance() {
        return position.getNorm();
    }

    public double getSpeed() {
        return velocity.getNorm();
    }

    public double getOrbitalEnergy() {
        double r = getEarthCenteredDistance();
        double v = getSpeed();
        return 0.5 * v * v - (EARTH_MU / r);
    }

    public double getOrbitalPeriod() {
        return 2 * Math.PI * Math.sqrt(Math.pow(orbitalRadius, 3) / EARTH_MU);
    }

    public double getOrbitalInclination() {
        double z = position.getZ();
        double r = getEarthCenteredDistance();
        return Math.toDegrees(Math.acos(z / r));
    }

    public double getTrueAnomaly() {
        return Math.atan2(position.getY(), position.getX());
    }

    public double getEccentricity() {
        return CIRCULAR_ORBIT_ECCENTRICITY;
    }

    @Override
    public String toString() {
        return String.format(
                "+-----------------------------------------------------------------------+\n" +
                "| Position:               %s km             \n" +
                "| Velocity:               %s km/s           \n" +
                "| Altitude:               %.3f km           \n" +
                "| Speed:                  %.3f km/s         \n" +
                "| Orbital Energy:         %.3f km^2/s^2     \n" +
                "| Orbital Period:         %.3f s            \n" +
                "| Orbital Inclination:    %.3f degrees      \n" +
                "| True Anomaly:           %.3f radians      \n" +
                "| Eccentricity:           %.3f              \n" +
                "| Timestamp:              %d ms             \n" +
                "+-----------------------------------------------------------------------+\n",
                position, velocity, altitude, getSpeed(), getOrbitalEnergy(),
                getOrbitalPeriod(), getOrbitalInclination(), getTrueAnomaly(),
                getEccentricity(), timestamp);
    }
}