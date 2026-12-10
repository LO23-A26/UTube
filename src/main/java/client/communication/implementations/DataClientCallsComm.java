package client.communication.implementations;

import java.io.IOException;
import static java.lang.System.Logger.Level.ERROR;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import client.communication.CommClientController;
import client.communication.ServerConfig;
import common.dataclasses.UserLight;
import common.dataclasses.VideoLight;
import common.dataclasses.communication.ServerMessage;
import common.dataclasses.communication.messages.ConnectionRequestMessage;
import common.dataclasses.communication.messages.ShareVideoMessage;
import common.interfaces.comm.InterfaceDataCallsComm;

/**
 * Implementation of the InterfaceDataCallsComm interface.
 * This class is responsible for handling communication calls related to the DataClient interface
 *
 * @author team Communication
 * @version 1.0
 */
public class DataClientCallsComm implements InterfaceDataCallsComm {

    private static final System.Logger logger = System.getLogger(DataClientCallsComm.class.getName());

    private final CommClientController comm_client_controller;

    /**
     * @param comm_client_controller the client controller, to which the calls are forwarded
     */
    public DataClientCallsComm(CommClientController comm_client_controller) {
        this.comm_client_controller = comm_client_controller;
    }

    @Override
    public void sendProfileInfo(String ip_address, int port, List<VideoLight> video_list, String pseudo) { // Should send a video Set instead
        // listening for the other clients first so that we know the port to announce to the server
        int listening_port;
        try {
            listening_port = comm_client_controller.startClientListeningService();
        } catch (IOException ex) {
            logger.log(ERROR, "Cannot listen for the other clients", ex);
            return;
        }

        InetAddress server_ip;
        try {
            server_ip = InetAddress.getByName(ip_address);
        } catch (UnknownHostException ex) {
            logger.log(ERROR, "invalid IP address for the server", ex);
            return;
        }
        ServerConfig config = new ServerConfig(server_ip, port);
        
        // creates socket with server and sends UUID
        comm_client_controller.initializeServerConnexion(config);
        // Send profile to server with the port on which the other clients can reach
        ServerMessage message = new ConnectionRequestMessage( 
            comm_client_controller.interface_comm_data_client.getMyProfile().getSharedInfo(),
            listening_port,
            new HashSet<>(video_list)  // Temporary conversion waiting for parameter type to change
        );
        comm_client_controller.server_connection.sendMessage(message);
    }

    /**  
     * Inform the server of a new uploaded video. 
     * This will inform the other clients.
     * @see common.interfaces.comm.InterfaceDataCallsComm#sendNewVideo(common.dataclasses.VideoLight)
     */
    @Override
    public void sendNewVideo(VideoLight video_info) {
        comm_client_controller.server_connection.sendMessage(new ShareVideoMessage(video_info));
    }

    @Override
    public void giveDetailsRequest(UserLight requester_profile, UserLight owner_profile, UUID video) {
        comm_client_controller.requestVideoDetailsFromClient(requester_profile, owner_profile, video);
    }

    /**
     * Asks the client of another user for the profile of that user.
     * @see common.interfaces.comm.InterfaceDataCallsComm#requestFetchRemoteProfile(common.dataclasses.UserLight)
     */
    @Override
    public void requestFetchRemoteProfile(UserLight owner_profile) {
        comm_client_controller.requestRemoteProfileFromClient(owner_profile);
    }

}
