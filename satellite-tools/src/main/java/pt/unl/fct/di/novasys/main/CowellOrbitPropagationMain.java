package pt.unl.fct.di.novasys.main;

import pt.unl.fct.di.novasys.orbit_propagation.CowellOrbitPropagation;
import pt.unl.fct.di.novasys.utils.ArgsChecker;
import pt.unl.fct.di.novasys.utils.PropertiesLoader;

import java.util.Properties;

public class CowellOrbitPropagationMain {

    public static void main(String[] args) {
        if (!ArgsChecker.check(args, 1)) {
            System.err.println("Usage: java " + CowellOrbitPropagationMain.class.getSimpleName() + " <path-to-config-file>");
            System.exit(1);
        }
        final Properties properties = PropertiesLoader.load(args[0]);
        CowellOrbitPropagation.initializeGeophysicalData(properties);
        new CowellOrbitPropagation(properties).propagateOrbitToFile();
    }
}