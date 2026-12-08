package client.communication;

import java.io.IOException;
import static java.lang.System.Logger.Level.ERROR;
import static java.lang.System.Logger.Level.INFO;
import java.util.UUID;

import client.communication.implementations.DataClientCallsComm;
import client.communication.implementations.IHMMainCallsComm;
import client.communication.implementations.IHMShareCallsComm;
import common.dataclasses.UserLight;
import common.dataclasses.communication.messages.DownloadVideoRequestMessage;
import common.dataclasses.communication.messages.RequestRemoteProfileMessage;
import common.dataclasses.communication.messages.VideoDetailsRequestMessage;
import common.interfaces.IHMMain.InterfaceCommCallsIHMMain;
import common.interfaces.IHMShare.InterfaceCommunicationCallsIHMShare;
import common.interfaces.comm.InterfaceDataCallsComm;
import common.interfaces.comm.InterfaceIHMMainCallsComm;
import common.interfaces.data.InterfaceCommClientCallsDataClient;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Controller of the communication module on the client side and its entry point
 * It manages the connection to the server and also direct connections with the other clients
 *
 * @author Eliott
 * @version 1.0
 */
public class CommClientController {
    private static final System.Logger logger = System.getLogger(CommClientController.class.getName());

    public final ClientConnectionsManager client_connections_manager; // the other clients, available for a direct connection
    // downloads asked to the other clients and not finished
    private final Map<UUID, UUID> pending_downloads = new ConcurrentHashMap<>();

    // errors given to IHM Share when a download fails
    private static final String OWNER_UNREACHABLE = "Le propriétaire de la vidéo est injoignable.";
    private static final String OWNER_DISCONNECTED = "Le propriétaire de la vidéo s'est déconnecté.";
    private ClientListeningService client_listening_service;
    public ServerConnection server_connection;

    /**
     * External interfaces, called by this controller.
     */
    public InterfaceCommunicationCallsIHMShare interface_comm_ihm_share;
    /**
     * External interface for IHM main calls, used to give it what the other clients answer (a remote profile).
     */
    public InterfaceCommCallsIHMMain interface_comm_ihm_main;
    /**
     * External interface for data client calls. Kept public for now until the access level is clarified.
     */
    public InterfaceCommClientCallsDataClient interface_comm_data_client;

    /**
     * Exposed interfaces for communication calls.
     */
    private final IHMMainCallsComm ihm_main_calls_comm;
    private final IHMShareCallsComm ihm_share_calls_comm;
    private final DataClientCallsComm data_client_calls_comm;

    /**
     * Sets the external interface used for communication with the IHM share module.
     * This must be called before {@code run()} to ensure proper initialization.
     *
     * @param interface_comm_ihm_share the interface implementation to use
     */
    public void setInterfaceCommIHMShare(InterfaceCommunicationCallsIHMShare interface_comm_ihm_share) {
        this.interface_comm_ihm_share = interface_comm_ihm_share;
    }

    /**
     * Sets the external interface used for communication with the IHM main module.
     * It must be set before a remote profile is requested, otherwise the answer cannot be displayed.
     *
     * @param interface_comm_ihm_main the interface implementation to use
     */
    public void setInterfaceCommIHMMain(InterfaceCommCallsIHMMain interface_comm_ihm_main) {
        this.interface_comm_ihm_main = interface_comm_ihm_main;
    }

    /**
     * Sets the external interface used for communication with the data client module.
     * This must be called before {@code run()} to ensure proper initialization.
     *
     * @param interface_comm_data_client the interface implementation to use
     */
    public void setInterfaceCommDataClient(InterfaceCommClientCallsDataClient interface_comm_data_client) {
        this.interface_comm_data_client = interface_comm_data_client;
    }

    /**
     * Gets the interface that exposes communication calls to the data client module.
     *
     * @return the data client communication interface
     */
    public InterfaceDataCallsComm getDataCallsComm() {
        return data_client_calls_comm;
    }

    /**
     * Gets the interface that exposes communication calls to the IHM share module.
     *
     * @return the IHM share communication interface
     */
    public IHMShareCallsComm getIhmShareCallsComm() {
        return ihm_share_calls_comm;
    }

    /**
     * Gets the interface that exposes communication calls to the IHM main module.
     *
     * @return the IHM main communication interface
     */
    public InterfaceIHMMainCallsComm getIhmMainCallsComm() {
        return ihm_main_calls_comm;
    }

    /**
     * Creates the server connection object.
     * <ul>
     *   <li>Creates the socket.</li>
     *   <li>Sends the UUID to the server as an initial message.</li>
     * </ul>
     *
     * @param config the server configuration to use
     */
    public void initializeServerConnexion(ServerConfig config) {
        this.server_connection = new ServerConnection(config, this);
        server_connection.start();
    }

    /**
     * Closes the connection with the server by sending a disconnection request message.
     */
    public void closeServerConnection() {
        if (server_connection == null) {
            return;
        }
        server_connection.disconnect();
        server_connection = null;
    }

    /**
     * Starts listening for direct connections from the other clients
     * @return the port on which this client listens for the other clients
     * @throws IOException if the listening socket cannot be opened
     */
    public int startClientListeningService() throws IOException {
        if (client_listening_service == null) {
            client_listening_service = new ClientListeningService(this);
            client_listening_service.startListening();
        }
        return client_listening_service.getPort();
    }

    /**
     * Requests a video download from another client: opens the connection with the client of the owner,
     * then sends it the request
     *
     * @param video_id  the video to download
     * @param client_id the client of the owner of the video
     */
    public void requestVideoDownloadFromClient(UUID video_id, UUID client_id) {
        pending_downloads.put(video_id, client_id);
        try {
            client_connections_manager.openConnectionToClient(client_id);
        } catch (IllegalArgumentException ex) {
            logger.log(ERROR, "Cannot download a video from an unknown client", ex);
        }
        if (!client_connections_manager.isConnectedTo(client_id)) {
            downloadFailed(video_id, OWNER_UNREACHABLE);
            return;
        }
        UUID requester_id = interface_comm_data_client.askRequesterId();
        client_connections_manager.sendToClient(client_id, new DownloadVideoRequestMessage(video_id, requester_id));
    }

    /**
     * @param video_id the UUID of the video
     * @return true if the download of this video was asked and is not finished yet
     */
    public boolean isDownloadInProgress(UUID video_id) {
        return pending_downloads.containsKey(video_id);
    }

    /**
     * Ends a download that succeeded and tells IHM Share where the video was saved
     *
     * @param video_id   the UUID of the downloaded video
     * @param video_path the path of the saved file
     */
    public void downloadSucceeded(UUID video_id, String video_path) {
        if (pending_downloads.remove(video_id) == null) {
            return;
        }
        interface_comm_ihm_share.downloadDone(video_path, video_id);
    }

    /**
     * Ends a download that failed and tells IHM Share
     *
     * @param video_id the UUID of the video
     * @param error    the description of the error, displayed to the user
     */
    public void downloadFailed(UUID video_id, String error) {
        if (pending_downloads.remove(video_id) == null) {
            return;
        }
        logger.log(INFO, "Download of video {0} failed: {1}", video_id, error);
        interface_comm_ihm_share.downloadFailed(error, video_id);
    }

    /**
     * Makes all the downloads in progress from a user fail when this user disconnects
     *
     * @param owner_id the UUID of the user who disconnected
     */
    public void failDownloadsFrom(UUID owner_id) {
        for (Map.Entry<UUID, UUID> download : pending_downloads.entrySet()) {
            if (download.getValue().equals(owner_id)) {
                downloadFailed(download.getKey(), OWNER_DISCONNECTED);
            }
        }
    }

    /**
     * Requests the details of a video from the client of its owner
     * @param requester the user who wants to see the details
     * @param owner the owner of the video
     * @param video_id the video whose details are requested
     */
    public void requestVideoDetailsFromClient(UserLight requester, UserLight owner, UUID video_id) {
        if (owner == null || owner.getUuid() == null) {
            return;
        }
        UUID owner_id = owner.getUuid();
        client_connections_manager.openConnectionToClient(owner_id);
        client_connections_manager.sendToClient(owner_id, new VideoDetailsRequestMessage(video_id, requester));
    }

    /**
     * Requests the complete profile of a user from the client of that user.
     *  The answer is given to IHM Main.
     * @param owner the user whose profile is requested
     */
    public void requestRemoteProfileFromClient(UserLight owner) {
        try {
            UUID owner_id = owner.getUuid();
            UUID requester_id = interface_comm_data_client.askRequesterId();
            client_connections_manager.openConnectionToClient(owner_id);
            client_connections_manager.sendToClient(owner_id, new RequestRemoteProfileMessage(requester_id));
            logger.log(INFO, "Requested the profile of the user {0}", owner_id);
        } catch (RuntimeException ex) {
            // for example the owner is not known (he just left): IHM Main must not wait for an answer
            logger.log(ERROR, "Could not request the remote profile", ex);
            interface_comm_ihm_main.displayRemoteProfile(null);
        }
    }

    /**
     * Constructs a new communication client controller.
     * Requires no interface, but they must be set later.
     */
    public CommClientController() {
        // the external interfaces are set later, with the setters
        this.interface_comm_ihm_share = null;
        this.interface_comm_ihm_main = null;
        this.interface_comm_data_client = null;

        // the exposed interfaces, which forward the calls to this controller
        this.ihm_main_calls_comm = new IHMMainCallsComm(this);
        this.ihm_share_calls_comm = new IHMShareCallsComm(this);
        this.data_client_calls_comm = new DataClientCallsComm(this);

        this.client_connections_manager = new ClientConnectionsManager(this);
    }
}

