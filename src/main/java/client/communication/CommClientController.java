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

/**
 * Controller for the communication client, entry point for the communication module.
 * How to use:
 * <ol>
 *   <li>Create an instance of {@code CommClientController}; the constructor requires no interface.</li>
 * </ol>
 */
public class CommClientController {
    private static final System.Logger logger = System.getLogger(CommClientController.class.getName());

    public final ClientConnectionsManager clientConnectionsManager; // the other clients, available for a direct connection
    private ClientListeningService clientListeningService;
    public ServerConnection serverConnection;

    /**
     * External interfaces, called by this controller.
     */
    public InterfaceCommunicationCallsIHMShare interfaceCommIHMShare;
    /**
     * External interface for IHM main calls, used to give it what the other clients answer (a remote profile).
     */
    public InterfaceCommCallsIHMMain interfaceCommIHMMain;
    /**
     * External interface for data client calls. Kept public for now until the access level is clarified.
     */
    public InterfaceCommClientCallsDataClient interfaceCommDataClient;

    /**
     * Exposed interfaces for communication calls.
     */
    private final IHMMainCallsComm ihmMainCallsComm;
    private final IHMShareCallsComm ihmShareCallsComm;
    private final DataClientCallsComm dataClientCallsComm;

    /**
     * Sets the external interface used for communication with the IHM share module.
     * This must be called before {@code run()} to ensure proper initialization.
     *
     * @param interfaceCommIHMShare the interface implementation to use
     */
    public void setInterfaceCommIHMShare(InterfaceCommunicationCallsIHMShare interfaceCommIHMShare) {
        this.interfaceCommIHMShare = interfaceCommIHMShare;
    }

    /**
     * Sets the external interface used for communication with the IHM main module.
     * It must be set before a remote profile is requested, otherwise the answer cannot be displayed.
     *
     * @param interfaceCommIHMMain the interface implementation to use
     */
    public void setInterfaceCommIHMMain(InterfaceCommCallsIHMMain interfaceCommIHMMain) {
        this.interfaceCommIHMMain = interfaceCommIHMMain;
    }

    /**
     * Sets the external interface used for communication with the data client module.
     * This must be called before {@code run()} to ensure proper initialization.
     *
     * @param interfaceCommDataClient the interface implementation to use
     */
    public void setInterfaceCommDataClient(InterfaceCommClientCallsDataClient interfaceCommDataClient) {
        this.interfaceCommDataClient = interfaceCommDataClient;
    }

    /**
     * Gets the interface that exposes communication calls to the data client module.
     *
     * @return the data client communication interface
     */
    public InterfaceDataCallsComm getDataCallsComm() {
        return dataClientCallsComm;
    }

    /**
     * Gets the interface that exposes communication calls to the IHM share module.
     *
     * @return the IHM share communication interface
     */
    public IHMShareCallsComm getIhmShareCallsComm() {
        return ihmShareCallsComm;
    }

    /**
     * Gets the interface that exposes communication calls to the IHM main module.
     *
     * @return the IHM main communication interface
     */
    public InterfaceIHMMainCallsComm getIhmMainCallsComm() {
        return ihmMainCallsComm;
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
        this.serverConnection = new ServerConnection(config, this);
        serverConnection.start();
    }

    /**
     * Closes the connection with the server by sending a disconnection request message.
     */
    public void closeServerConnection() {
        if (serverConnection == null) {
            return;
        }
        serverConnection.disconnect();
        serverConnection = null;
    }

    /**
     * Starts listening for direct connections from the other clients
     * @return the port on which this client listens for the other clients
     */
    public int startClientListeningService() throws IOException {
        if (clientListeningService == null) {
            clientListeningService = new ClientListeningService(this);
            clientListeningService.startListening();
        }
        return clientListeningService.getPort();
    }

    /**
     * Requests a video download from another client :
     *  - opens the connection with the client
     *  - sends the request to the client
     * @param videoId
     * @param clientId
     */
    public void requestVideoDownloadFromClient(UUID videoId, UUID clientId) {
        clientConnectionsManager.openConnectionToClient(clientId);
        UUID requester_id = interfaceCommDataClient.askRequesterId();
        clientConnectionsManager.sendToClient(clientId, new DownloadVideoRequestMessage(videoId, requester_id));
    }

    /**
     * Requests the details of a video from the client of its owner
     * @param requester the user who wants to see the details
     * @param owner the owner of the video
     * @param videoId the video whose details are requested
     */
    public void requestVideoDetailsFromClient(UserLight requester, UserLight owner, UUID videoId) {
        if (owner == null || owner.getUuid() == null) {
            return;
        }
        UUID ownerId = owner.getUuid();
        clientConnectionsManager.openConnectionToClient(ownerId);
        clientConnectionsManager.sendToClient(ownerId, new VideoDetailsRequestMessage(videoId, requester));
    }

    /**
     * Requests the complete profile of a user from the client of that user.
     *  The answer is given to IHM Main.
     * @param owner the user whose profile is requested
     */
    public void requestRemoteProfileFromClient(UserLight owner) {
        try {
            UUID owner_id = owner.getUuid();
            UUID requester_id = interfaceCommDataClient.askRequesterId();
            clientConnectionsManager.openConnectionToClient(owner_id);
            clientConnectionsManager.sendToClient(owner_id, new RequestRemoteProfileMessage(requester_id));
            logger.log(INFO, "Requested the profile of the user {0}", owner_id);
        } catch (RuntimeException ex) {
            // for example the owner is not known (he just left): IHM Main must not wait for an answer
            logger.log(ERROR, "Could not request the remote profile", ex);
            interfaceCommIHMMain.displayRemoteProfile(null);
        }
    }

    /**
     * Constructs a new communication client controller.
     * Requires no interface, but they must be set later.
     */
    public CommClientController() {
        /**
         * Sets external interfaces to {@code null}; they must be set later.
         */
        this.interfaceCommIHMShare = null;
        this.interfaceCommIHMMain = null;
        this.interfaceCommDataClient = null;

        /**
         * Properly initializes the exposed interfaces, passing this controller.
         */
        this.ihmMainCallsComm = new IHMMainCallsComm(this);
        this.ihmShareCallsComm = new IHMShareCallsComm(this);
        this.dataClientCallsComm = new DataClientCallsComm(this);

        this.clientConnectionsManager = new ClientConnectionsManager(this);
    }
}

