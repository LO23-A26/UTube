package server.communication;

import java.io.Closeable;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import static java.lang.System.Logger.Level.ERROR;
import static java.lang.System.Logger.Level.INFO;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import client.communication.RemoteClient;
import common.dataclasses.communication.ClientMessage;
import common.dataclasses.communication.ServerMessage;

/**
 * An active client connected to the server.
 *
 * @author team Communication
 * @version 1.0
 */
public class ActiveClient {

    private static final System.Logger logger = System.getLogger(ActiveClient.class.getName());

    private final UUID uuid;
    private final String ip_address;
    private final int port;
    private volatile RemoteClient remote_client;

    private final Socket socket;
    private final ObjectInputStream in;
    private final ObjectOutputStream out;
    private final AtomicBoolean connected;
    private final CommServerController server_controller;

    /**
     * @param socket the socket of the connection with the client
     * @param uuid the UUID of the user of this client
     * @param reader the input stream of the connection
     * @param writer the output stream of the connection
     * @param server_controller the server controller, used to handle the messages of this client
     */
    public ActiveClient(
            Socket socket, 
            UUID uuid, 
            ObjectInputStream reader, 
            ObjectOutputStream writer, 
            CommServerController server_controller
        ) {
        this.socket = Objects.requireNonNull(socket, "socket cannot be null");
        this.uuid = Objects.requireNonNull(uuid, "uuid cannot be null");

        this.ip_address = this.socket.getInetAddress() != null
                ? this.socket.getInetAddress().getHostAddress()
                : "unknown";

        this.port = this.socket.getPort();

        this.in = Objects.requireNonNull(reader);
        this.out = Objects.requireNonNull(writer);
        
        this.connected = new AtomicBoolean(true);
        this.server_controller = server_controller;
    }

    /**
     * Returns the UUID of the client.
     * @return the UUID of the client.
     */
    public UUID getUuid() {
        return uuid;
    }

    /**
     * Returns the IP address of the client.
     * @return the IP address of the client.
     */
    public String getIpAddress() {
        return ip_address;
    }

    /**
     * Returns the port of the client.
     * @return the port of the client.
     */
    public int getPort() {
        return port;
    }

    /**
     * Returns where the client listens for the other clients
     * @return the address of the client or null if not announced yet
     */
    public RemoteClient getRemoteClient() {
        return remote_client;
    }

    /**
     * Remembers where the client listens for the other clients
     * @param remote_client the address built from the address announced by the client.
     */
    public void setRemoteClient(RemoteClient remote_client) {
        this.remote_client = remote_client;
    }

    /**
     * Sends a message to the client.
     * @param message the message to send.
     * @throws IOException if the client is disconnected
     */
    public void send(ClientMessage message) throws IOException {
        if (!isConnected()) {
            throw new IOException("Client " + uuid + " is disconnected");
        }

        synchronized (out) {
            out.reset();
            out.writeObject(message);
            out.flush();
        }
    }

    /**
     * Closes the client connection and releases resources.
     */
    public void close() {
        if (!connected.compareAndSet(true, false)) {
            return;
        }

        closeQuietly(socket); // unblocks the read loop
        closeQuietly(in);
        closeQuietly(out);
    }

    private boolean isConnected() {
        return connected.get() && !socket.isClosed();
    }

    /**
     * Read loop of this client: blocks until the client leaves (or an error occurs).
     */
    public void readLoop() {
        try {
            while (connected.get()) {
                ServerMessage message;
                try {
                        message = (ServerMessage) in.readObject();
                        handleMessage(message);
                } catch (SocketTimeoutException ex) {
                    // Socket timeout is expected when no client data arrives; keep waiting.
                } catch (ClassNotFoundException ex) {
                    logger.log(ERROR,"Received object is not of class ServerMessage", ex);
                } 
            }
        } catch (IOException ex) {
            if (connected.get()) {
                logger.log(ERROR, "Read error from client " + uuid, ex);
            }
        } finally {
            close();
        }
    }

    private void handleMessage(ServerMessage message) {
        logger.log(INFO, "received from {0} : {1}", new Object[]{uuid, message});
        message.handle(this.server_controller, this);
        
    }
    
    private static void closeQuietly(Socket socket) {
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }

    private static void closeQuietly(Closeable closeable) {
        try {
            closeable.close();
        } catch (IOException ignored) {
        }
    }
}