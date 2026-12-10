package client.communication;

import java.net.InetAddress;

/**
 * Address of the server (IP and port) to which the client connects.
 *
 * @author Elias, Myriam
 * @version 1.0
 */
public class ServerConfig {
    private InetAddress ip;
    private int port;

    /**
     * @param ip the IP address of the server
     * @param port the port on which the server listens
     */
    public ServerConfig(InetAddress ip, int port) {
        this.ip = ip;
        this.port = port;
    }

    /**
     * @return the IP address of the server
     */
    public InetAddress getIP() {
        return ip;
    }

    /**
     * @param ip the new IP address of the server
     */
    public void setIP(InetAddress ip) {
        this.ip = ip;
    }

    /**
     * @return the port on which the server listens
     */
    public int getPort() {
        return port;
    }

    /**
     * @param port the new port of the server
     */
    public void setPort(int port) {
        this.port = port;
    }
}
