package common.dataclasses.communication.messages;

import static java.lang.System.Logger.Level.ERROR;
import static java.lang.System.Logger.Level.INFO;

import java.util.UUID;

import client.communication.CommClientController;
import common.dataclasses.communication.ClientMessage;

/**
 * Message sent by a client to the client of the owner of a video to download this video.
 *
 * @author Myriam
 * @version 1.0
 */
public class DownloadVideoRequestMessage implements ClientMessage {
    private static final System.Logger logger = System.getLogger(DownloadVideoRequestMessage.class.getName());
    private static final String VIDEO_UNAVAILABLE = "Le propriétaire n'a pas pu fournir la vidéo.";

    private final UUID video_id;
    private final UUID requester_id;

    /**
     * @param video_id     the video to download
     * @param requester_id the user who wants to download the video
     */
    public DownloadVideoRequestMessage(UUID video_id, UUID requester_id) {
        this.video_id = video_id;
        this.requester_id = requester_id;
    }

    /**
     * Handles the request on the owner's side
     * @param controller
     */
    @Override
    public void handle(CommClientController controller) {
        if (video_id == null || requester_id == null) {
            logger.log(ERROR, "Download request received without a video or a requester");
            return;
        }
        logger.log(INFO, "Download requested for video {0} by {1}", video_id, requester_id);

        controller.client_connections_manager.openConnectionToClient(requester_id);

        byte[] video_bytes;
        try {
            video_bytes = controller.interface_comm_data_client.askVideo(video_id, requester_id);
        } catch (RuntimeException ex) {
            logger.log(ERROR, "Could not get the requested video from Data", ex);
            controller.client_connections_manager.sendToClient(requester_id, new DownloadVideoErrorMessage(video_id, VIDEO_UNAVAILABLE));
            return;
        }

        controller.client_connections_manager.sendToClient(requester_id, new DownloadVideoResponseMessage(video_id, video_bytes));
    }
}
