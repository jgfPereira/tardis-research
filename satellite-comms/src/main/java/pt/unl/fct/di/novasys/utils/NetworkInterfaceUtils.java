package pt.unl.fct.di.novasys.utils;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.security.InvalidParameterException;
import java.util.Enumeration;
import java.util.Properties;

public final class NetworkInterfaceUtils {
    public static final String INTERFACE_PROP = "interface";
    public static final String ADDRESS_PROP = "address";
    public static final String PORT_PROP = "port";
    private static final String LOOPBACK_INTERFACE = "lo";
    private static final String LOOPBACK_ADDRESS = "127.0.0.1";

    private NetworkInterfaceUtils() {
    }

    public static String getIpOfInterface(String interfaceName) throws SocketException {
        if (interfaceName.equalsIgnoreCase(LOOPBACK_INTERFACE)) {
            return LOOPBACK_ADDRESS;
        }
        final NetworkInterface networkInterface = NetworkInterface.getByName(interfaceName);
        System.out.println(networkInterface);
        final Enumeration<InetAddress> inetAddress = networkInterface.getInetAddresses();
        InetAddress currentAddress;
        while (inetAddress.hasMoreElements()) {
            currentAddress = inetAddress.nextElement();
            if (currentAddress instanceof Inet4Address && !currentAddress.isLoopbackAddress()) {
                return currentAddress.getHostAddress();
            }
        }
        return null;
    }

    public static void addInterfaceIp(Properties props) throws SocketException, InvalidParameterException {
        String interfaceName;
        if ((interfaceName = props.getProperty(INTERFACE_PROP)) != null) {
            String ip = getIpOfInterface(interfaceName);
            if (ip != null)
                props.setProperty(ADDRESS_PROP, ip);
            else {
                throw new InvalidParameterException("Property '" + INTERFACE_PROP + "' is set to " + interfaceName + ", but has no IP.");
            }
        }
    }
}