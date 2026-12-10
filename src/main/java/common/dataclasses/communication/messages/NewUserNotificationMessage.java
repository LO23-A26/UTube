package common.dataclasses.communication.messages;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Set;

import client.communication.CommClientController;
import client.communication.RemoteClient;
import common.dataclasses.UserLight;
import common.dataclasses.VideoLight;
import common.dataclasses.communication.ClientMessage;
import static java.lang.System.Logger.Level.ERROR;

/**
 * Message sent to all clients when a new user connects to the server.
 * It contains the new user's information and their videos.
 *
 * @author Elias, Eliott, Valentine
 * @version 1.0
 */
public class NewUserNotificationMessage implements ClientMessage {
    private static final System.Logger logger = System.getLogger(NewUserNotificationMessage.class.getName());

    private final UserLight new_user;
    private final Set<VideoLight> new_user_videos;
    private final String new_user_ip;
    private final int new_user_port;
    /**
     * @param new_user the profile of the new user
     * @param new_user_ip the IP address of the new user's client
     * @param new_user_port the port on which the new user's client listens
     * @param new_user_videos the videos shared by the new user
     */
    public NewUserNotificationMessage(UserLight new_user, String new_user_ip, int new_user_port, Set<VideoLight> new_user_videos) {
        this.new_user = new_user;
        this.new_user_ip = new_user_ip;
        this.new_user_port = new_user_port;
        this.new_user_videos = new_user_videos;
    }

    /**
     * Handles the message by saving the new user and their videos.
     * Adds the client information in the map of active users
     * @param controller The client controller.
     */
    @Override
    public void handle(CommClientController controller) {
        
        InetAddress ip; // Is converted here, but should be sent to server as InetAdress directly 
        try {
            ip = InetAddress.getByName(new_user_ip);
        } catch (UnknownHostException ex) {
            logger.log(ERROR, "Invalid IP address for the new client, the client is not added", ex);
            return;
        }
        
        controller.client_connections_manager.addClient(new RemoteClient(ip, new_user_port, new_user.getUuid()));
        controller.interface_comm_data_client.saveNewUser(this.new_user,new ArrayList<>(this.new_user_videos));

    }
}