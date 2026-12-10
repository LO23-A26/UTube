package common.dataclasses.communication.messages;
import java.util.List;

import client.communication.CommClientController;
import client.communication.RemoteClient;
import common.dataclasses.Index;
import common.dataclasses.UserLight;
import common.dataclasses.VideoLight;
import common.dataclasses.communication.ClientMessage;
import static java.lang.System.Logger.Level.INFO;

/**
 * Sent to a new user when they connect to the server, containing the full index of users and videos,
 * and the clients already connected, so that this one can contact them directly
 *
 * @author team communication
 * @version 1.0
 */
public class SendFullIndexMessage implements ClientMessage {
    private static final System.Logger logger = System.getLogger(SendFullIndexMessage.class.getName());

    private final Index index;
    private final List<RemoteClient> peers;

    /**
     * @param index the full index of users and videos
     * @param peers the clients already connected, with the address on which they listen
     */
    public SendFullIndexMessage(Index index, List<RemoteClient> peers) {
        this.index = index;
        this.peers = peers;
    }

    /**
     * Handles the message by remembering where the other clients listen, then giving the full index to the Data client.
     * @param controller The client controller.
     */
    @Override
    public void handle(CommClientController controller) {
        for (RemoteClient peer : peers) {
            controller.client_connections_manager.addClient(peer);
        }

        logger.log(INFO, "Received the address of {0} connected client(s)", peers.size());
        List<UserLight> users = index.getUserList();
        List<VideoLight> videos = index.getVideoList();
        controller.interface_comm_data_client.saveFullIndex(users, videos);
    }
}
