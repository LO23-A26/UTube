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
     * @param video_id (UUID) id of the downloaded video
     * @param video_path (String) local path of the downloaded video
     */
    @Override
    public void downloadDone(UUID video_id, String video_path) {
        Platform.runLater(() -> core.getDownloadVideo().downloadDone(video_id, video_path));
    }

    /**
     * Information that the download is done (old version, without the video id):
     * matched with the oldest pending download 
     *
     * @param video_path (String) local path of the downloaded video
     * @deprecated kept until Communication uses {@link #downloadDone(UUID, String)}
     */
    @Override
    @Deprecated
    public void downloadDone(String video_path) {
        Platform.runLater(() -> core.getDownloadVideo().downloadDone(video_path));
    }

    /**
     * Information that the download of a video failed
     *
     * @param video_id (UUID) id of the video
     * @param error    (String) error message, may be null
     */
    @Override
    public void downloadFailed(UUID video_id, String error) {
        Platform.runLater(() -> core.getDownloadVideo().downloadFailed(video_id, error));
    }


    /**
     * Information that the owner refused the download (access denied, error 403)
     *
     * @param error (String) error sent back by the owner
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
