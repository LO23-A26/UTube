package client.ihmshare;

import common.dataclasses.VideoFull;
import common.interfaces.IHMShare.InterfaceCommunicationCallsIHMShare;
import javafx.application.Platform;
import javafx.scene.control.Alert;

/**
 * Implementation of the Communication calls IHM Share Interface.
 * The calls come from the network threads, so the display is done on the JavaFX thread.
 *
 * @author IHM-Share
 * @author Romain Tesseyre
 * @version 1.2
 */
public class CommunicationCallsIHMShareImpl implements InterfaceCommunicationCallsIHMShare {

    private IHMShareCore core;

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
     */
    @Override
    public void downloadDone(String video_path) {
        Platform.runLater(() -> core.getDownloadVideo().downloadDone(video_path));
    }

    /**
     * Display an error sent back by the owner of a video, when adding or editing
     * a comment or a rating failed. The user is warned even if the video detail is closed
     *
     * @param error (String) message to display to the user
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
