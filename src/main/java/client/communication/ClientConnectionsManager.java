package client.communication;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import static java.lang.System.Logger.Level.ERROR;
import java.net.Socket;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import common.dataclasses.communication.ClientMessage;

/**
 * The other clients connected (P2P)
 *
 * @author team Communication
 * @version 1.0
 */
public class ClientConnectionsManager {

    private static final System.Logger logger = System.getLogger(ClientConnectionsManager.class.getName());

    // available clients by their user uuid
    private final Map<UUID, RemoteClient> available_clients;
    private final CommClientController client_controller;

    /**
     * @param client_controller the client controller
     */
    public ClientConnectionsManager(CommClientController client_controller) {
        this.available_clients = new ConcurrentHashMap<>();
        this.client_controller = client_controller;
    }

    /**
     * Creates a manager without a controller (for the tests)
     */
    public ClientConnectionsManager() {
        this(null);
    }

    /**
     * Remembers a client who is connected to the server
     *
     * @param client the client to remember
     */
    public void addClient(RemoteClient client) {
        if (client == null || client.getUuid() == null || client.getIP() == null) {
            return;
        }
        client.setClientController(client_controller);
        available_clients.put(client.getUuid(), client);
    }

    /**
     * Forgets a client who left
     *
     * @param uuid the UUID of the client to forget
     * @return true if the client was known, that is if this call actually forgot it
     */
    public boolean removeClient(UUID uuid) {
        if (uuid == null) {
            return false;
        }

        // if client is connected, disconnect it first
        RemoteClient client = available_clients.get(uuid);
        if (client != null && client.isConnected()) {
            client.disconnect();
        }

        return available_clients.remove(uuid) != null;
    }

    /**
     * Gets a client, to contact it directly.
     *
     * @param uuid the UUID of the client
     * @return the client, or null if it is not known (it is not connected, or its address was not announced)
     */
    private RemoteClient getClient(UUID uuid) {
        if (uuid == null) {
            return null;
        }
        return available_clients.get(uuid);
    }

    /**
     * Returns a string representation of the client, for logging purposes.
     * For now just the IP address and port, or "forgotten" if the client is not known.
     * @param uuid of the client
     * @return the IP address and port of the client
     */
    public String getClientString(UUID uuid) {
        RemoteClient remote = this.getClient(uuid);
        return (remote == null
                ? "forgotten"
                : remote.getIP().getHostAddress() + ":" + remote.getPort());
    }

    /**
     * @param uuid the UUID of the client
     * @return true if the local client is connected to this client
     */
    public boolean isConnectedTo(UUID uuid) {
        RemoteClient client = this.getClient(uuid);
        return client != null && client.isConnected();
    }

    /**
     * Opens a connection to a remote client, if it is known and not already connected.
     * @param uuid the UUID of the client to connect to
     */
    public void openConnectionToClient(UUID uuid) {
        RemoteClient client = this.getClient(uuid);
        if (client == null) {
            throw new IllegalArgumentException("Client with UUID " + uuid + " is not known");
        }
        if (client.isConnected()) {
            return;
        }

        try {
            Socket socket = new Socket(client.getIP(), client.getPort());
            client.initiateConnection(socket);
        } catch (IOException ex) {
            logger.log(ERROR, "Could not open connection to "
                + client.getIP().getHostAddress() + ":" + client.getPort(), ex);
        }
    }

    /**
     * Registers the socket initiated by another client by the listening thread
     * @param uuid the UUID of the client that opened the connection
     * @param socket the socket of the connection
     * @param reader the input stream of the connection
     * @param writer the output stream of the connection
     */
    public void receiveConnectionFromClient(UUID uuid, Socket socket, ObjectInputStream reader, ObjectOutputStream writer) {
        RemoteClient client = getClient(uuid); 
        client.registerConnection(socket, reader, writer);
    }

    /**
     * Sends a message to a remote client, if it is known and connected.
     * If not connected, it tries to connect first.
     * If the message is for the user of this client (the owner of a video who comments or rates it himself),
     * there is nobody to send it to: it is handled here, as the owner would handle it when receiving it.
     * @param uuid the UUID of the client to send the message to
     * @param message the message to send
     */
    public void sendToClient(UUID uuid, ClientMessage message) {
        UUID my_id = client_controller.interface_comm_data_client.askRequesterId();
        if (my_id != null && my_id.equals(uuid)) {
            message.handle(client_controller);
            return;
        }

        RemoteClient client = this.getClient(uuid);
        if (client == null || message == null) {
            return;
        }

        if (!client.isConnected()) {
            // try connecting
            try {
                this.openConnectionToClient(uuid);
            } catch (Exception ex) {
                logger.log(ERROR, "Could not send message to client, connection failed: " + uuid, ex);
                return;
            }
        }

        client.sendMessage(message);
    }
}
