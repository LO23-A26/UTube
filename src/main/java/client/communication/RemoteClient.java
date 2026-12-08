package client.communication;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import static java.lang.System.Logger.Level.ERROR;
import static java.lang.System.Logger.Level.INFO;
import java.net.InetAddress;
import java.net.Socket;
import java.util.UUID;

import common.dataclasses.communication.ClientMessage;

/**
 * Represents a remote client connected to the server.
 * It can be connected to the local client for peer-to-peer communication.
 * It handles sending and receiving messages to/from the remote client.
 * When not connected, it can be sent to share the information about a remote client.
 * When connected, it holds itself the socket to the client.
 *
 * @author team Communication
 * @version 1.0
 */
public class RemoteClient implements Serializable { 

    private static final System.Logger logger = System.getLogger(RemoteClient.class.getName());
    
    // Other clients connected to the server
    private final UUID uuid;
    private final InetAddress ip;
    private final int port;

    // Whether the local client is connected to this remote client
    // transient to make sure it comes out as false when sent
    private transient boolean is_connected;

    // Object streams, transient -> not serialized
    private transient ObjectInputStream object_input_stream;
    private transient ObjectOutputStream object_output_stream;
    private transient Socket socket;
    private transient Thread receive_thread;
    private transient CommClientController client_controller;

    /**
     * @param ip   the IP address of the client
     * @param port the port on which the client listens for the other clients
     * @param uuid the UUID of the user of the client
     */
    public RemoteClient(InetAddress ip, int port, UUID uuid) {
        this.ip = ip;
        this.port = port;
        this.uuid = uuid;
    }

    /** @return the UUID of the user of the client */
    public UUID getUuid() {
        return uuid;
    }

    /** @return the IP address of the client */
    public InetAddress getIP() {
        return ip;
    }

    /** @return the port on which the client listens for the other clients */
    public int getPort() {
        return port;
    }

    /** @return whether the local client is connected to this remote client */
    public boolean isConnected() {
        return is_connected && socket != null && socket.isConnected() && !socket.isClosed();
    }

    /**
     * Establishes a connection to the remote client
     *  - Creates a socket to the remote client
     *  - Starts the listening thread
     *  - Sets connection status to true
     * This is required to send messages to the remote client.
     * Ths controller is used to handle the received messages.
     * @param socket the socket opened to the remote client
     */
    public synchronized void initiateConnection(Socket socket) {
        if (socket == null) {
            return;
        }
        if (isConnected()) {
            return;
        }

        this.socket = socket;
        try {
            // Each side creates ObjectOutputStream first and flushes it before
            // creating ObjectInputStream. This is required to avoid a stream
            // header deadlock between the two peers.
            object_output_stream = new ObjectOutputStream(socket.getOutputStream());
            object_output_stream.flush();
            object_input_stream = new ObjectInputStream(socket.getInputStream());
            is_connected = true;
            object_output_stream.writeObject(client_controller.interface_comm_data_client.askRequesterId()); // tells the other client who we are
            object_output_stream.flush();
            startReceiving();
        } catch (IOException ex) {
            is_connected = false;
            object_input_stream = null;
            object_output_stream = null;
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            logger.log(ERROR, "Could not connect to "
                    + ip.getHostAddress() + ":" + port, ex);
        }
    }

    /**
     * Registers a connection opened by the remote client itself, then starts the listening thread
     * It allows answering the remote client through the same connection
     *
     * @param socket the socket of the connection
     * @param reader the input stream of the connection
     * @param writer the output stream of the connection
     */
    public synchronized void registerConnection(Socket socket, ObjectInputStream reader, ObjectOutputStream writer) {
        if (isConnected()) {
            logger.log(ERROR, "client is already connected via a socket. Can't add another.");
            return;
        }

        this.socket = socket;
        this.object_input_stream = reader;
        this.object_output_stream = writer;
        is_connected = true;
        startReceiving();
    }

    /**
     * Disconnects from the remote client, closing the socket and streams.
     */
    public synchronized void disconnect() {
        is_connected = false;
        object_input_stream = null;
        object_output_stream = null;
        client_controller = null;
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            socket = null;
        }
    }

    /**
     * Sends a message to the remote client.
     * WARNING: Prefer calling sendToClient() in ClientConnectionsManager instead
     * of calling this method directly
     * @see ClientConnectionsManager#sendToClient(UUID, ClientMessage)
     * @param message to send
     */
    public synchronized void sendMessage(ClientMessage message) {
        if (!isConnected()) {
            logger.log(INFO, "Cannot send message to {0}:{1}: not connected", new Object[]{ip.getHostAddress(), port});
            return;
        }
        try {
            // without reset(), an object already sent on this connection is not sent again even if it changed
            object_output_stream.reset();
            object_output_stream.writeObject(message);
            object_output_stream.flush();
        } catch (IOException ex) {
            logger.log(ERROR, "Could not send message to "
                    + ip.getHostAddress() + ":" + port, ex);
            disconnect();
        }
    }

    /**
     * Setter for the client controller. 
     * Must be called inside ClientConnectionsManager.addClient()
     * @see ClientConnectionsManager#addClient(RemoteClient)
     * @param client_controller the client controller used to handle the received messages
     */
    public void setClientController(CommClientController client_controller) {
        this.client_controller = client_controller;
    }

    /**
     * Starts the receiving thread that listens for messages from the remote client.
     * The thread runs receiveLoop()
     */
    private void startReceiving() {
        if (receive_thread != null && receive_thread.isAlive()) {
            return;
        }

        receive_thread = new Thread(this::receiveLoop, "remote-client-receiver-" + uuid);
        receive_thread.setDaemon(true);
        receive_thread.start();
    }

    /**
     * The main loop of the receiving thread, which listens for messages from the remote client.
     */
    private void receiveLoop() {
        try {
            while (isConnected()) {
                handleMessage((ClientMessage) object_input_stream.readObject());
            }
        } catch (EOFException ex) {
            // fermeture normale
            logger.log(INFO, "Connection closed by {0}:{1}", new Object[]{ip.getHostAddress(), port});
        } catch (ClassNotFoundException | ClassCastException ex) {
            logger.log(ERROR, String.format("Invalid message from %s:%d", ip.getHostAddress(), port), ex);
        } catch (IOException ex) {
            if (isConnected()) {
                logger.log(ERROR, String.format("Socket error from %s:%d", ip.getHostAddress(), port), ex);
            }
        } finally {
            disconnect();
        }
    }

    /**
     * Handles a received message from the remote client.
     * It uses the handle() method in the client messages
     * @param message the received message
     */
    private void handleMessage(ClientMessage message) {
            if (client_controller == null) {
                throw new IllegalStateException("RemoteClient received a ClientMessage but no CommClientController was provided");
            }
            message.handle(client_controller);
    }
}
