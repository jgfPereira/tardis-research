package pt.unl.fct.di.novasys.orbit_propagation;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.time.AbsoluteDate;
import pt.unl.fct.di.novasys.data.DirectoryDataLoader;

import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

public class WeightedLeastSquaresOrbitPropagation implements IOrbitPropagation {
    private static final String GEOPHYSICAL_DATA_PATH_PROP = "geophysical_data_path";
    private static final String GEOPHYSICAL_DATA_PATH_DEFAULT = "./geophysical-data";
    private static final String TLE_LINE1_PROP = "tle_line1";
    private static final String TLE_LINE2_PROP = "tle_line2";
    private static final String ORBIT_RESULTS_PATH_PROP = "orbit_results_path";
    private static final String ORBIT_RESULTS_PATH_DEFAULT = "./orbit_data.csv";
    private static final String PROPAGATION_DURATION_PROP = "propagation_duration";
    private static final String PROPAGATION_DURATION_DEFAULT = "6000";
    private static final String PROPAGATION_TIME_STEP_PROP = "propagation_time_step";
    private static final String PROPAGATION_TIME_STEP_DEFAULT = "10";
    private static final Lock INITIALIZATION_LOCK = new ReentrantLock();
    private static boolean isGeophysicalDataInitialized = false;
    private final Frame inertialFrame;
    private final AbsoluteDate initialDate;
    private final TLEPropagator propagator;
    private final String orbitResultsPath;
    private final int propagationDuration;
    private final int propagationTimeStep;

    public WeightedLeastSquaresOrbitPropagation(Properties props) {
        inertialFrame = FramesFactory.getEME2000();

        final String tle1 = props.getProperty(TLE_LINE1_PROP);
        final String tle2 = props.getProperty(TLE_LINE2_PROP);
        if (tle1 == null || tle2 == null) {
            System.err.println("TLE lines must be provided in the configuration file.");
            System.exit(1);
        }
        final TLE tle = new TLE(tle1, tle2);
        propagator = TLEPropagator.selectExtrapolator(tle);
        initialDate = tle.getDate();

        orbitResultsPath = props.getProperty(ORBIT_RESULTS_PATH_PROP, ORBIT_RESULTS_PATH_DEFAULT);
        propagationDuration = Integer.parseInt(props.getProperty(PROPAGATION_DURATION_PROP, PROPAGATION_DURATION_DEFAULT));
        propagationTimeStep = Integer.parseInt(props.getProperty(PROPAGATION_TIME_STEP_PROP, PROPAGATION_TIME_STEP_DEFAULT));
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

    @Override
    public void propagateOrbitToFile() {
        try (final FileWriter fileWriter = new FileWriter(orbitResultsPath)) {
            fileWriter.write("Time,X,Y,Z\n");
            for (int t = 0; t <= propagationDuration; t += propagationTimeStep) {
                final AbsoluteDate currentDate = initialDate.shiftedBy(t);
                final SpacecraftState state = propagator.propagate(currentDate);
                final double x = state.getPVCoordinates().getPosition().getX();
                final double y = state.getPVCoordinates().getPosition().getY();
                final double z = state.getPVCoordinates().getPosition().getZ();
                fileWriter.write(t + "," + x + "," + y + "," + z + "\n");
            }
            System.out.println("Orbit data saved to '" + orbitResultsPath + "' successfully!");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    public List<Vector3D> propagateOrbit() {
        final List<Vector3D> orbitData = new ArrayList<>();
        for (int t = 0; t <= propagationDuration; t += propagationTimeStep) {
            final AbsoluteDate currentDate = initialDate.shiftedBy(t);
            final SpacecraftState state = propagator.propagate(currentDate);
            orbitData.add(state.getPVCoordinates().getPosition());
        }
        return orbitData;
    }
}