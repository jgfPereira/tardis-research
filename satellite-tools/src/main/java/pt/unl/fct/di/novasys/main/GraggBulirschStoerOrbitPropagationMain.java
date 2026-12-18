package pt.unl.fct.di.novasys.main;

import pt.unl.fct.di.novasys.orbit_propagation.GraggBulirschStoerOrbitPropagation;
import pt.unl.fct.di.novasys.utils.ArgsChecker;
import pt.unl.fct.di.novasys.utils.PropertiesLoader;

import java.util.Properties;

public class GraggBulirschStoerOrbitPropagationMain {

    public static void main(String[] args) {
        if (!ArgsChecker.check(args, 1)) {
            System.err.println("Usage: java " + GraggBulirschStoerOrbitPropagationMain.class.getSimpleName() + " <path-to-config-file>");
            System.exit(1);
        }
        final Properties properties = PropertiesLoader.load(args[0]);
        GraggBulirschStoerOrbitPropagation.initializeGeophysicalData(properties);
        new GraggBulirschStoerOrbitPropagation(properties).propagateOrbitToFile();
    }
}