package pt.unl.fct.di.novasys.main;

import pt.unl.fct.di.novasys.orbit_propagation.HermiteInterpolationOrbitPropagation;
import pt.unl.fct.di.novasys.utils.ArgsChecker;
import pt.unl.fct.di.novasys.utils.PropertiesLoader;

import java.util.Properties;

public class HermiteInterpolationOrbitPropagationMain {

    public static void main(String[] args) {
        if (!ArgsChecker.check(args, 1)) {
            System.err.println("Usage: java " + HermiteInterpolationOrbitPropagationMain.class.getSimpleName() + " <path-to-config-file>");
            System.exit(1);
        }
        final Properties properties = PropertiesLoader.load(args[0]);
        HermiteInterpolationOrbitPropagation.initializeGeophysicalData(properties);
        new HermiteInterpolationOrbitPropagation(properties).propagateOrbitToFile();
    }
}