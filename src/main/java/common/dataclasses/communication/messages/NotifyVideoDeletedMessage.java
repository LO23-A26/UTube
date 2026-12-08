package common.dataclasses.communication.messages;

import java.util.UUID;

import client.communication.CommClientController;
import common.dataclasses.communication.ClientMessage;

/**
 * Server-to-client message telling a client that a video was deleted.
 * On reception, the video is removed from the local index through the data client.
 *
 * @author Valentine
 * @version 1.0
 */
public class NotifyVideoDeletedMessage implements ClientMessage {
    private final UUID video_id;
    /**
     * @param video_id the UUID of the deleted video.
     */
    public NotifyVideoDeletedMessage(UUID video_id) {
        this.video_id = video_id;
    }
    /**
     * Removes the video from the local index.
     *
     * @param controller the client controller.
     */
    @Override
    public void handle(CommClientController controller) {
        controller.interface_comm_data_client.removeVideoFromUser(video_id);
    }
}