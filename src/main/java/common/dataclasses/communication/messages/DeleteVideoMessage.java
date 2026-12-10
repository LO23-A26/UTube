package common.dataclasses.communication.messages;

import java.util.UUID;

import common.dataclasses.communication.ServerMessage;
import server.communication.ActiveClient;
import server.communication.CommServerController;

/**
 * Client-to-server message sent when a user deletes one of their shared videos
 * The server updates the data server, then notifies the other clients
 *
 * @author Valentine Richard
 * @version 1.0
 */
public class DeleteVideoMessage implements ServerMessage {
    private final UUID video_id;
    /**
     * @param video_id the UUID of the video to delete.
     */
    public DeleteVideoMessage(UUID video_id) {
        this.video_id = video_id;
    }
    /**
     * Removes the video from the index on the data server, then broadcasts the deletion to every other client.
     *
     * @param controller the server controller.
     * @param sender     the client that sent the message, excluded from the broadcast.
     */
    @Override
    public void handle(CommServerController controller, ActiveClient sender) {
        controller.interface_comm_server_calls_data_server.deleteIndex(video_id);
        controller.broadcastVideoDeleted(sender, video_id);
    }
}