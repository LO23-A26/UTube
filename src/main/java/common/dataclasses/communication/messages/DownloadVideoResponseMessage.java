package common.dataclasses.communication.messages;

import static java.lang.System.Logger.Level.ERROR;
import static java.lang.System.Logger.Level.INFO;

import client.communication.CommClientController;
import common.dataclasses.VideoLight;
import common.dataclasses.communication.ClientMessage;
import common.dataclasses.VideoFull;
import common.dataclasses.UserFull;
import java.util.UUID;

/**
 * Message sent by the client of the owner of a video to the client that asked to download it
 *
 * @author Myriam
 * @version 1.0
 */

public class DownloadVideoResponseMessage implements ClientMessage {
    private static final System.Logger logger = System.getLogger(DownloadVideoResponseMessage.class.getName());

    // error given to IHM Share when the received video cannot be saved
    private static final String SAVE_ERROR = "La vidéo n'a pas pu être enregistrée.";

    private final UUID video_id;
    private final byte[] video_bytes;

    /**
     * @param video_id    the UUID of the requested video
     * @param video_bytes the video file and its data, as returned by Data in askVideo()
     */
    public DownloadVideoResponseMessage(UUID video_id, byte[] video_bytes) {
        this.video_id = video_id;
        this.video_bytes = video_bytes;
    }

    /**
     * Handles the answer on the requester's side: gives the video to Data to save it,
     * then tells IHM Share whether the download succeeded or failed
     *
     * @param controller the client controller
     */
    @Override
    public void handle(CommClientController controller) {
        if (!controller.isDownloadInProgress(video_id)) {
            logger.log(INFO, "Ignored a video received for a download that is not in progress: {0}", video_id);
            return;
        }
        if (video_bytes == null || video_bytes.length == 0) {
            logger.log(ERROR, "Received an empty video");
            controller.downloadFailed(video_id, SAVE_ERROR);
            return;
        }

        VideoLight saved_video_light;
        try {
            saved_video_light = controller.interface_comm_data_client.saveVideo(video_bytes);
        } catch (RuntimeException ex) {
            logger.log(ERROR, "Could not save the downloaded video", ex);
            controller.downloadFailed(video_id, SAVE_ERROR);
            return;
        }
        logger.log(INFO, "Video downloaded and saved: {0}", saved_video_light);

        // Data does not return the path of the saved file (it returns a VideoLight): it is found in the videos of the local user
        UserFull my_profile = controller.interface_comm_data_client.getMyProfile();
        VideoFull saved_video_full = null;
        if (saved_video_light != null && my_profile != null && my_profile.getUploadedVideos() != null) {
            saved_video_full = my_profile.getUploadedVideos().get(saved_video_light.getVideoId());
        }
        if (saved_video_full == null) {
            logger.log(ERROR, "Could not find the downloaded video in the local profile");
            controller.downloadFailed(video_id, SAVE_ERROR);
            return;
        }
        controller.downloadSucceeded(video_id, saved_video_full.getFilePath());
    }
}