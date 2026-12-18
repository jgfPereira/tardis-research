package pt.unl.fct.di.novasys.ephemerides;

import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.orbits.KeplerianOrbit;
import org.orekit.orbits.Orbit;
import org.orekit.orbits.PositionAngleType;
import org.orekit.time.AbsoluteDate;
import org.orekit.utils.Constants;
import org.orekit.utils.PVCoordinates;

import java.util.List;

/**
 * Utility class for computing Cartesian position-velocity (PV) coordinates from a set
 * of classical Keplerian orbital elements.
 *
 * <p>All computations use the WGS84 Earth gravitational parameter and the EME2000
 * inertial reference frame anchored at the J2000 epoch.
 *
 * <p>This class is non-instantiable.
 */
public final class EphemeridesCalculator {

    private EphemeridesCalculator() {
    }

    /**
     * Converts a list of Keplerian orbital elements into a Cartesian
     * position-velocity coordinate pair.
     *
     * <p>The input list must have at least 6 elements ordered as follows:
     * <ol start="0">
     *   <li>Semi-major axis (metres)</li>
     *   <li>Eccentricity (dimensionless)</li>
     *   <li>Inclination (radians)</li>
     *   <li>Right ascension of the ascending node — RAAN (radians)</li>
     *   <li>Argument of perigee (radians)</li>
     *   <li>Mean anomaly (radians)</li>
     * </ol>
     *
     * <p>The conversion is performed via an Orekit {@link org.orekit.orbits.KeplerianOrbit}
     * anchored at the J2000 epoch in the EME2000 frame.
     *
     * @param orbitalElements list of six Keplerian elements in the order described above;
     *                        must have at least 6 entries
     * @return Cartesian PV coordinates in the EME2000 frame (metres / m/s)
     * @throws IndexOutOfBoundsException if {@code orbitalElements} has fewer than 6 entries
     */
    public static PVCoordinates calculatePVCoordinates(List<Float> orbitalElements) {
        final Frame inertialFrame = FramesFactory.getEME2000();
        final AbsoluteDate epoch = AbsoluteDate.J2000_EPOCH;
        final Orbit orbit = new KeplerianOrbit(
                orbitalElements.get(0),
                orbitalElements.get(1),
                orbitalElements.get(2),
                orbitalElements.get(4),
                orbitalElements.get(3),
                orbitalElements.get(5),
                PositionAngleType.MEAN,
                inertialFrame,
                epoch,
                Constants.WGS84_EARTH_MU
        );
        return orbit.getPVCoordinates();
    }
}