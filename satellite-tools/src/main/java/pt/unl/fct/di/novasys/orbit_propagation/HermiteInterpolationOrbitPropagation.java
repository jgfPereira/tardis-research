package pt.unl.fct.di.novasys.orbit_propagation;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.hipparchus.util.Pair;
import org.orekit.bodies.CelestialBodyFactory;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.orbits.CartesianOrbit;
import org.orekit.orbits.Orbit;
import org.orekit.orbits.OrbitHermiteInterpolator;
import org.orekit.propagation.SpacecraftState;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeInterpolator;
import org.orekit.time.TimeScalesFactory;
import org.orekit.utils.CartesianDerivativesFilter;
import org.orekit.utils.PVCoordinates;
import pt.unl.fct.di.novasys.data.DirectoryDataLoader;
import pt.unl.fct.di.novasys.utils.CSVRecord;
import pt.unl.fct.di.novasys.utils.CSVUtils;

import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

public class HermiteInterpolationOrbitPropagation implements IOrbitPropagation {
    private static final String GEOPHYSICAL_DATA_PATH_PROP = "geophysical_data_path";
    private static final String GEOPHYSICAL_DATA_PATH_DEFAULT = "./geophysical-data";
    private static final String INTERPOLATION_POINTS_PROP = "interpolation_points";
    private static final String INTERPOLATION_POINTS_DEFAULT = "10";
    private static final String EXTRAPOLATION_THRESHOLD_PROP = "extrapolation_threshold";
    private static final String EXTRAPOLATION_THRESHOLD_DEFAULT = "0.001";
    private static final String ORBIT_RESULTS_PATH_PROP = "orbit_results_path";
    private static final String ORBIT_RESULTS_PATH_DEFAULT = "./orbit_data.csv";
    private static final String INPUT_ORBIT_DATA_PATH_PROP = "hermite_input_orbit_data_path";
    private static final String INPUT_ORBIT_DATA_PATH_DEFAULT = "./orbit_data.csv";
    private static final String VELOCITY_X_PROP = "hermite_velocity_x";
    private static final String VELOCITY_X_DEFAULT = "0.001";
    private static final String VELOCITY_Y_PROP = "hermite_velocity_y";
    private static final String VELOCITY_Y_DEFAULT = "0.002";
    private static final String VELOCITY_Z_PROP = "hermite_velocity_z";
    private static final String VELOCITY_Z_DEFAULT = "-0.003";
    private static final String TARGET_YEAR_PROP = "target_year";
    private static final String TARGET_YEAR_DEFAULT = "2030";
    private static final String TARGET_MONTH_PROP = "target_month";
    private static final String TARGET_MONTH_DEFAULT = "1";
    private static final String TARGET_DAY_PROP = "target_day";
    private static final String TARGET_DAY_DEFAULT = "1";
    private static final String TARGET_HOUR_PROP = "target_hour";
    private static final String TARGET_HOUR_DEFAULT = "0";
    private static final String TARGET_MINUTE_PROP = "target_minute";
    private static final String TARGET_MINUTE_DEFAULT = "0";
    private static final String TARGET_SECOND_PROP = "target_second";
    private static final String TARGET_SECOND_DEFAULT = "0.0";
    private static final int BACKWARD_EXTRAPOLATION_DIRECTION = -1;
    private static final int FORWARD_EXTRAPOLATION_DIRECTION = 1;
    private static final Lock INITIALIZATION_LOCK = new ReentrantLock();
    private static boolean isGeophysicalDataInitialized = false;
    private final Pair<List<SpacecraftState>, List<Orbit>> inputStates;
    private final Frame inertialFrame;
    private final int interpolationPoints;
    private final double extrapolationThreshold;
    private final TimeInterpolator<Orbit> interpolator;
    private final String inputOrbitDataPath;
    private final String orbitResultsPath;
    private final Vector3D velocity;
    private final int targetYear;
    private final int targetMonth;
    private final int targetDay;
    private final int targetHour;
    private final int targetMinute;
    private final double targetSecond;

    public HermiteInterpolationOrbitPropagation(Properties props) {
        inputOrbitDataPath = props.getProperty(INPUT_ORBIT_DATA_PATH_PROP, INPUT_ORBIT_DATA_PATH_DEFAULT);

        final double velocityX = Double.parseDouble(props.getProperty(VELOCITY_X_PROP, VELOCITY_X_DEFAULT));
        final double velocityY = Double.parseDouble(props.getProperty(VELOCITY_Y_PROP, VELOCITY_Y_DEFAULT));
        final double velocityZ = Double.parseDouble(props.getProperty(VELOCITY_Z_PROP, VELOCITY_Z_DEFAULT));
        velocity = new Vector3D(velocityX, velocityY, velocityZ);

        inputStates = getInputStates();
        inertialFrame = FramesFactory.getEME2000();

        interpolationPoints = Integer.parseInt(props.getProperty(INTERPOLATION_POINTS_PROP, INTERPOLATION_POINTS_DEFAULT));
        extrapolationThreshold = Double.parseDouble(props.getProperty(EXTRAPOLATION_THRESHOLD_PROP, EXTRAPOLATION_THRESHOLD_DEFAULT));
        interpolator = new OrbitHermiteInterpolator(interpolationPoints, extrapolationThreshold, inertialFrame, CartesianDerivativesFilter.USE_PV);

        orbitResultsPath = props.getProperty(ORBIT_RESULTS_PATH_PROP, ORBIT_RESULTS_PATH_DEFAULT);
        targetYear = Integer.parseInt(props.getProperty(TARGET_YEAR_PROP, TARGET_YEAR_DEFAULT));
        targetMonth = Integer.parseInt(props.getProperty(TARGET_MONTH_PROP, TARGET_MONTH_DEFAULT));
        targetDay = Integer.parseInt(props.getProperty(TARGET_DAY_PROP, TARGET_DAY_DEFAULT));
        targetHour = Integer.parseInt(props.getProperty(TARGET_HOUR_PROP, TARGET_HOUR_DEFAULT));
        targetMinute = Integer.parseInt(props.getProperty(TARGET_MINUTE_PROP, TARGET_MINUTE_DEFAULT));
        targetSecond = Double.parseDouble(props.getProperty(TARGET_SECOND_PROP, TARGET_SECOND_DEFAULT));
    }

    public static void initializeGeophysicalData(Properties props) {
        INITIALIZATION_LOCK.lock();
        try {
            if (!isGeophysicalDataInitialized) {
                new DirectoryDataLoader(props.getProperty(GEOPHYSICAL_DATA_PATH_PROP, GEOPHYSICAL_DATA_PATH_DEFAULT)).loadData();
                isGeophysicalDataInitialized = true;
            }
        } finally {
            INITIALIZATION_LOCK.unlock();
        }
    }

    private Pair<List<SpacecraftState>, List<Orbit>> getInputStates() {
        final List<CSVRecord> records = CSVUtils.readOrbitData(inputOrbitDataPath);
        final Pair<List<SpacecraftState>, List<Orbit>> statesPair = new Pair<>(new ArrayList<>(), new ArrayList<>());
        for (final CSVRecord csvRecord : records) {
            final PVCoordinates pvCoordinates = new PVCoordinates(new Vector3D(csvRecord.getX(), csvRecord.getY(), csvRecord.getZ()), velocity);
            final AbsoluteDate currentDate = AbsoluteDate.J2000_EPOCH.shiftedBy(csvRecord.getTime());
            final Orbit orbit = new CartesianOrbit(pvCoordinates, FramesFactory.getEME2000(), currentDate, CelestialBodyFactory.getEarth().getGM());
            statesPair.getFirst().add(new SpacecraftState(orbit));
            statesPair.getSecond().add(orbit);
        }
        return statesPair;
    }

    @Override
    public void propagateOrbitToFile() {
        if (!checkStates()) {
            System.err.println("Not enough states for interpolation");
            System.exit(1);
        }
        try (final FileWriter fileWriter = new FileWriter(orbitResultsPath)) {
            fileWriter.write("Time,X,Y,Z\n");
            final List<SpacecraftState> spacecraftStates = inputStates.getFirst();
            final List<Orbit> orbits = inputStates.getSecond();
            for (final SpacecraftState state : spacecraftStates) {
                final AbsoluteDate targetDate = state.getDate();
                final Orbit interpolatedOrbit = interpolator.interpolate(targetDate, orbits);
                final Vector3D interpolatedPos = interpolatedOrbit.getPVCoordinates().getPosition();
                fileWriter.write(Math.round(targetDate.durationFrom(AbsoluteDate.J2000_EPOCH)) + "," +
                                 interpolatedPos.getX() + "," +
                                 interpolatedPos.getY() + "," +
                                 interpolatedPos.getZ() + "\n");
            }
            System.out.println("Orbit data saved to '" + orbitResultsPath + "' successfully!");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private boolean checkStates() {
        return inputStates.getFirst().size() >= interpolationPoints;
    }

    public Orbit extrapolateOrbit() {
        final AbsoluteDate targetDate = new AbsoluteDate(targetYear, targetMonth, targetDay, targetHour, targetMinute, targetSecond, TimeScalesFactory.getUTC());
        final List<Orbit> orbits = inputStates.getSecond();
        final Orbit firstOrbit = orbits.get(0);
        final Orbit lastOrbit = orbits.get(orbits.size() - 1);

        if (targetDate.isBefore(firstOrbit.getDate())) {
            return extrapolate(firstOrbit, targetDate, BACKWARD_EXTRAPOLATION_DIRECTION);
        } else if (targetDate.isAfter(lastOrbit.getDate())) {
            return extrapolate(lastOrbit, targetDate, FORWARD_EXTRAPOLATION_DIRECTION);
        }
        return null;
    }

    private Orbit extrapolate(Orbit referenceOrbit, AbsoluteDate targetDate, int direction) {
        final double timeDelta = targetDate.durationFrom(referenceOrbit.getDate());
        final PVCoordinates referencePV = referenceOrbit.getPVCoordinates();
        final Vector3D extrapolatedPos = referencePV.getPosition().add(referencePV.getVelocity().scalarMultiply(timeDelta * direction));
        final PVCoordinates extrapolatedPV = new PVCoordinates(extrapolatedPos, referencePV.getVelocity());
        return new CartesianOrbit(extrapolatedPV, FramesFactory.getEME2000(), targetDate, CelestialBodyFactory.getEarth().getGM());
    }

    @Override
    public List<Vector3D> propagateOrbit() {
        final List<Vector3D> orbitData = new ArrayList<>();
        final List<SpacecraftState> spacecraftStates = inputStates.getFirst();
        final List<Orbit> orbits = inputStates.getSecond();
        for (final SpacecraftState state : spacecraftStates) {
            final AbsoluteDate targetDate = state.getDate();
            final Orbit interpolatedOrbit = interpolator.interpolate(targetDate, orbits);
            orbitData.add(interpolatedOrbit.getPVCoordinates().getPosition());
        }
        return orbitData;
    }
}