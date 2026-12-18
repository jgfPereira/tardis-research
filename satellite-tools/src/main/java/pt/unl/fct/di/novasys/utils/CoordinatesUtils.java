package pt.unl.fct.di.novasys.utils;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.orekit.bodies.GeodeticPoint;
import org.orekit.bodies.OneAxisEllipsoid;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.frames.TopocentricFrame;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;
import org.orekit.utils.Constants;
import org.orekit.utils.IERSConventions;

public final class CoordinatesUtils {
    private static final OneAxisEllipsoid EARTH = generateEarth();
    private static final String POINT_NAME = "point";
    private static final AbsoluteDate REFERENCE_DATE = new AbsoluteDate(2000, 1, 1, 0, 0, 0.0, TimeScalesFactory.getUTC());

    private CoordinatesUtils() {
    }

    private static OneAxisEllipsoid generateEarth() {
        final Frame earthFrame = FramesFactory.getITRF(IERSConventions.IERS_2010, true);
        return new OneAxisEllipsoid(Constants.WGS84_EARTH_EQUATORIAL_RADIUS, Constants.WGS84_EARTH_FLATTENING, earthFrame);
    }

    public static Vector3D geographicToCartesian(double latitude, double longitude, double altitude) {
        final GeodeticPoint geographicPoint = new GeodeticPoint(Math.toRadians(latitude), Math.toRadians(longitude), altitude);
        final TopocentricFrame topocentricFrame = new TopocentricFrame(EARTH, geographicPoint, POINT_NAME);
        return topocentricFrame.getPVCoordinates(REFERENCE_DATE, FramesFactory.getITRF(IERSConventions.IERS_2010, true)).getPosition();
    }

    public static Vector3D cartesianToGeographic(Vector3D cartesianPosition) {
        final GeodeticPoint geographicPoint = EARTH.transform(cartesianPosition, FramesFactory.getITRF(IERSConventions.IERS_2010, true), REFERENCE_DATE);
        return new Vector3D(Math.toDegrees(geographicPoint.getLatitude()), Math.toDegrees(geographicPoint.getLongitude()), geographicPoint.getAltitude());
    }
}