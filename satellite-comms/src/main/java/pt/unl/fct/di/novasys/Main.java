package pt.unl.fct.di.novasys;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import pt.unl.fct.di.novasys.babel.core.Babel;
import pt.unl.fct.di.novasys.data.DirectoryDataLoader;
import pt.unl.fct.di.novasys.links.channels.RestrictedTCPChannel;
import pt.unl.fct.di.novasys.links.channels.RestrictedTCPChannelInitializer;
import pt.unl.fct.di.novasys.network.data.Host;
import pt.unl.fct.di.novasys.protocols.app.DisseminationApp;
import pt.unl.fct.di.novasys.protocols.dissemination.EpidemicDissemination;
import pt.unl.fct.di.novasys.protocols.membership.GossipOpportunisticMembership;
import pt.unl.fct.di.novasys.utils.NetworkInterfaceUtils;

import java.net.InetAddress;
import java.util.Properties;

public class Main {
    private static final Logger LOGGER = LogManager.getLogger(Main.class.getName());
    private static final String DEFAULT_CONFIG = "config.properties";
    private static final String LOG4J_CONFIG_PROP = "log4j.configurationFile";
    private static final String LOG4J_CONFIG = "log4j2.xml";
    private static final String EXIT_MESSAGE = "Goodbye";
    private static final String GEOPHYSICAL_DATA_PATH_PROP = "geophysical_data_path";
    private static final String GEOPHYSICAL_DATA_PATH_DEFAULT = "./geophysical-data";

    static {
        System.setProperty(LOG4J_CONFIG_PROP, LOG4J_CONFIG);
    }

    public static void main(String[] args) throws Exception {
        final Babel babel = Babel.getInstance();
        babel.registerChannelInitializer(RestrictedTCPChannel.NAME, new RestrictedTCPChannelInitializer());
        final Properties props = Babel.loadConfig(args, DEFAULT_CONFIG);

        NetworkInterfaceUtils.addInterfaceIp(props);
        final Host myself = new Host(InetAddress.getByName(props.getProperty(NetworkInterfaceUtils.ADDRESS_PROP)),
                Integer.parseInt(props.getProperty(NetworkInterfaceUtils.PORT_PROP)));
        LOGGER.info("Hello, I am {}", myself);

        initializeGeophysicalData(props);
        final DisseminationApp disseminationApp = new DisseminationApp(props, myself, EpidemicDissemination.PROTOCOL_ID);
        final EpidemicDissemination epidemicDissemination = new EpidemicDissemination(props, myself);
        final GossipOpportunisticMembership gossipOpportunisticMembership = new GossipOpportunisticMembership(props, myself);

        babel.registerProtocol(disseminationApp);
        babel.registerProtocol(epidemicDissemination);
        babel.registerProtocol(gossipOpportunisticMembership);

        disseminationApp.init(props);
        epidemicDissemination.init(props);
        gossipOpportunisticMembership.init(props);

        babel.start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> LOGGER.info(EXIT_MESSAGE)));
    }

    private static void initializeGeophysicalData(Properties props) {
        final String geophysicalDataPath = props.getProperty(GEOPHYSICAL_DATA_PATH_PROP, GEOPHYSICAL_DATA_PATH_DEFAULT);
        new DirectoryDataLoader(geophysicalDataPath).loadData();
    }
}