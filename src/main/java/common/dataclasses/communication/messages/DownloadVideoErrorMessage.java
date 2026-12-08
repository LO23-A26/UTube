package common.dataclasses.communication.messages;

import java.util.UUID;

import client.communication.CommClientController;
import common.dataclasses.communication.ClientMessage;

/**
 * Message sent by the client of the owner of a video to the client that asked to download it when the owner cannot give the video.
 *
 * @author Myriam
 * @version 1.0
 */
public class DownloadVideoErrorMessage implements ClientMessage {
    private final UUID video_id;
    private final String error;

    /**
     * @param video_id the UUID of the requested video
     * @param error    the description of the error
     */
    public DownloadVideoErrorMessage(UUID video_id, String error) {
        this.video_id = video_id;
        this.error = error;
    }

    /**
     * Handles the message on the requester's side and ends the download with a failure
     *
     * @param controller the client controller
     */
    @Override
    public void handle(CommClientController controller) {
        controller.downloadFailed(video_id, error);
    }
}