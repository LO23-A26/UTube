package client.ihmshare;

import java.util.UUID;

import common.dataclasses.VideoFull;
import common.interfaces.IHMShare.InterfaceCommunicationCallsIHMShare;
import javafx.application.Platform;
import javafx.scene.control.Alert;

/**
 * Implementation of the Communication calls IHM Share Interface.
 * The calls come from the network threads, so the display is done on the JavaFX thread.
 *
 * @author IHM-Share
 * @version 1.1
 */
public class CommunicationCallsIHMShareImpl implements InterfaceCommunicationCallsIHMShare {

    private final IHMShareCore core;

    /**
     * Class constructor. Keep a pointer to IHMShareCore object
     *
     * @param core (IHMShareCore) pointer to the parent object
     */
    public CommunicationCallsIHMShareImpl(IHMShareCore core) {
        this.core = core;
    }

    /**
     * Display the details of a remote video, received from its owner
     *
     * @param video_details (VideoFull) data of the video to read
     */
    @Override
    public void displayVideoDetails(VideoFull video_details) {
        Platform.runLater(() -> {
            DisplayVideoController controller = core.getControllerDisplayVideo();
            if (controller != null) {
                controller.displayVideoDetails(video_details);
            }
        });
    }

    /**
     * Information that the download is done
     *
     * @param video_path (String) local path of the downloaded video
     * @param videoId (UUID) ID of the downloaded video
     */
    @Override 
    public void downloadDone(String video_path, UUID videoId) {
        Platform.runLater(() -> core.getDownloadVideo().downloadDone(video_path, videoId));
    }


    /**    
     * Information that the download failed
     * @param error (String) error sent back by the owner
     * @param videoId (UUID) ID of the video for which the download failed
     */

    @Override
    public void downloadFailed(String error, UUID videoId) {
        Platform.runLater(() -> core.getDownloadVideo().downloadFailed(error, videoId));
    }

    /**
     * Information that the owner refused the download (access denied, error 403)
     *
     * @param error (String) error sent back by the owner
     * @param videoId (UUID) ID of the video for which the download was refused
     */
    @Override
    public void printError(String error) {
        String message = (error == null || error.isBlank())
                ? "Votre commentaire ou votre note n'a pas pu être enregistré."
                : error;
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.ERROR, message);
            alert.setHeaderText(null);
            alert.showAndWait();
        });
    }
}
