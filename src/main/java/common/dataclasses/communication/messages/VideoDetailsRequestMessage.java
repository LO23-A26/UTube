package common.dataclasses.communication.messages;

import java.util.UUID;

import client.communication.CommClientController;
import common.dataclasses.UserLight;
import common.dataclasses.VideoFull;
import common.dataclasses.communication.ClientMessage;
import common.exceptions.AccessDeniedException;

/**
 * Message sent by a client to the client of the owner of a video, to get the details of this video
 *
 * @author Eliott, Myriam
 * @version 1.0
 */
public class VideoDetailsRequestMessage implements ClientMessage {

    private final UUID video_id;
    private final UserLight requester;

    /**
     * @param video_id   the video whose details are requested
     * @param requester the user who wants to see the details
     */
    public VideoDetailsRequestMessage(UUID video_id, UserLight requester) {
        this.video_id = video_id;
        this.requester = requester;
    }

    /**
     * Handles the request on the owner's side : asks Data for the details and gives them to the requester
     *
     * @param controller The client controller
     */
    @Override
    public void handle(CommClientController controller) {
        if (requester == null || requester.getUuid() == null) {
            throw new IllegalArgumentException("Requester cannot be null and must have a valid UUID");
        }

        VideoFull details;
        try {
            details = controller.interface_comm_data_client.giveDetailsAccess(requester, video_id);
        } catch (AccessDeniedException ex) {
            // The requester does not have access to the video details
            throw new IllegalStateException("Access denied for video with ID: " + video_id, ex);
        }
        if (details == null) {
            throw new IllegalStateException("No details found for video with ID: " + video_id);
        }

        UUID requester_id = requester.getUuid();
        controller.client_connections_manager.openConnectionToClient(requester_id);
        controller.client_connections_manager.sendToClient(requester_id, new VideoDetailsResponseMessage(details));
    }
}