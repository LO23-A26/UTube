package server.communication;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import client.communication.RemoteClient;
import common.dataclasses.communication.messages.NotifyVideoDeletedMessage;
import common.dataclasses.communication.messages.NotifyVideoSharedMessage;
import common.dataclasses.Index;
import common.dataclasses.UserLight;
import common.dataclasses.VideoLight;
import common.dataclasses.communication.messages.NewUserNotificationMessage;
import common.dataclasses.communication.messages.NotifyDisconnectionMessage;
import common.dataclasses.communication.messages.SendFullIndexMessage;
import common.interfaces.comm.InterfaceDataServerCallsCommServer;
import common.interfaces.data.InterfaceCommServerCallsDataServer;
import server.communication.implementations.DataServerCallsCommServer;

/**
 * Controller for the communication server, entry point for the communication module on the server side.
 * How to use :
 * 1. Create an instance of CommServerController, the constructor requires no interface
 * 2. Set the external interface with setInterfaceCommServerCallsDataServer()
 * 3. Call start()
 *
 * @author team Communiacation
 * @version 1.0
 */
public class CommServerController {
    private final ConnectionsManager connections_manager;
    private final NewConnectionListeningThread new_connection_listening_thread;

    // External interface, called by this controller
    public InterfaceCommServerCallsDataServer interface_comm_server_calls_data_server; // public: the messages call it through the controller

    // Exposed interface, called by the Data server
    private final DataServerCallsCommServer data_server_calls_comm_server;

    /**
     * Constructor for the CommServerController class.
     * Requires no interface, but the external one must be set before start().
     */
    public CommServerController() {
        // sets the external interface to null, it must be set later
        this.interface_comm_server_calls_data_server = null;

        this.connections_manager = new ConnectionsManager();
        this.new_connection_listening_thread = new NewConnectionListeningThread(connections_manager, this);

        // Properly initialize the exposed interface, passing this controller
        this.data_server_calls_comm_server = new DataServerCallsCommServer(this);
    }

    /**
     * Sets the external interface, used to call the Data module of the server.
     * It must be called before {@link #start(int)}.
     *
     * @param interface_comm_server_calls_data_server the interface implementation to use
     */
    public void setInterfaceCommServerCallsDataServer(InterfaceCommServerCallsDataServer interface_comm_server_calls_data_server) {
        this.interface_comm_server_calls_data_server = interface_comm_server_calls_data_server;
    }

    /**
     * @return the interface that the Data module of the server calls
     */
    public InterfaceDataServerCallsCommServer getDataServerCallsCommServer() {
        return data_server_calls_comm_server;
    }

    /**
     * Starts the server: begins listening for new connections(the external interface must have been set first)
     * @deprecated Use start(int port) instead to specify the listening port.
     */
    @Deprecated (since = "Use start(int port) instead to specify the listening port.")
    public void start() {
        if (this.interface_comm_server_calls_data_server == null) {
            throw new IllegalStateException("CommServerController is not initialized. Please set the required interface before starting.");
        }
        new_connection_listening_thread.start();
    }

    /**
     * Starts the server: begins listening for new connections (the external interface must have been set first)
     * @param port the port to listen on
     */
    public void start(int port) {
        if (this.interface_comm_server_calls_data_server == null) {
            throw new IllegalStateException("CommServerController is not initialized. Please set the required interface before starting.");
        }
        new_connection_listening_thread.port = port;
        start();
    }

    /**
     * Stops the server: stops listening for new connections.
     */
    public void stop() {
        new_connection_listening_thread.interrupt();
    }

    /**
     * Notifies every connected client, except the new one, that a new user connected (NewUserNotificationMessage)
     *
     * @param new_client the client of the new user, excluded from the broadcast
     * @param user       the profile of the new user
     * @param ip         the IP address of the new user's client
     * @param port       the port on which the new user's client listens for the other clients
     * @param videos     the videos shared by the new user
     */
    public void broadcastNewUserNotification(ActiveClient new_client, UserLight user,
                                             String ip, int port, Set<VideoLight> videos) {
        connections_manager.broadcastMessageExcept(
                new_client.getUuid(),
                new NewUserNotificationMessage(user, ip, port, videos));
    }

    /**
     * Sends the full index to a new user (SendFullIndexMessage), with the address of the clients already connected for the P2P
     * @param receiver The new user.
     * @param index The full index.
     */
    public void sendFullIndex(ActiveClient receiver, Index index) {
        List<RemoteClient> others = connections_manager.getRemoteClientsExcept(receiver.getUuid());
        connections_manager.sendMessageToClient(receiver.getUuid(), new SendFullIndexMessage(index, others));
    }
    /**
     * Notifies every connected client except the sender that a video was shared.
     *
     * @param sender the client that shared the video, excluded from the broadcast.
     * @param video  the shared video.
     */
    public void broadcastVideoShared(ActiveClient sender, VideoLight video) {
        connections_manager.broadcastMessageExcept(sender.getUuid(), new NotifyVideoSharedMessage(video));
    }
    /**
     * Notifies every connected client except the sender that a video was deleted.
     *
     * @param sender  the client that deleted the video, excluded from the broadcast.
     * @param video_id the UUID of the deleted video.
     */
    public void broadcastVideoDeleted(ActiveClient sender, UUID video_id) {
        connections_manager.broadcastMessageExcept(sender.getUuid(), new NotifyVideoDeletedMessage(video_id));
    }

    /**
     * Handles the disconnection of a client: removes it from the connected clients and from the index,
     * then notifies the other clients
     *
     * @param client the client that disconnected
     */
    public void handleClientDisconnected(ActiveClient client) {
        // Only the first call for this client goes further (voluntary + socket closed = 1 treatment)
        if (!connections_manager.disconnectClient(client)) {
            return;
        }
        UUID user_id = client.getUuid();
        if (user_id == null) {
            return; // never registered: nothing in the index, nobody to notify
        }
        interface_comm_server_calls_data_server.removeUser(user_id);
        connections_manager.broadcastMessage(new NotifyDisconnectionMessage(user_id));
    }

}