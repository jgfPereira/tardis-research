package pt.unl.fct.di.novasys.main;

import pt.unl.fct.di.novasys.orbit_propagation.AdamsBasedOrbitPropagation;
import pt.unl.fct.di.novasys.utils.ArgsChecker;
import pt.unl.fct.di.novasys.utils.PropertiesLoader;

import java.util.Properties;

public class AdamsBasedOrbitPropagationMain {

    public static void main(String[] args) {
        if (!ArgsChecker.check(args, 1)) {
            System.err.println("Usage: java " + AdamsBasedOrbitPropagationMain.class.getSimpleName() + " <path-to-config-file>");
            System.exit(1);
        }
        final Properties properties = PropertiesLoader.load(args[0]);
        AdamsBasedOrbitPropagation.initializeGeophysicalData(properties);
        new AdamsBasedOrbitPropagation(properties).propagateOrbitToFile();
    }
}