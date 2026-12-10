package client.ihmshare;

import common.dataclasses.VideoFormat;
import common.dataclasses.VideoFull;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.beans.binding.Bindings;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import javafx.scene.media.Media;
import javafx.scene.media.MediaException;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Controller of the video player (06).
 * <p>
 * Plays the local MP4 file with a MediaPlayer displayed in screen_pane. The player is released
 * as soon as the screen is left, and playback errors (unsupported codec...) are shown to the user.
 *
 * @author IHM-Share
 * @author Romain Tesseyre
 * @version 1.1
 */
public class VideoPlayerController extends ShareController {

    public static final String VIEW = "/client/ihmshare/video-player-view.fxml";

    private static final String NOT_AVAILABLE = "La vidéo n'est pas disponible sur cette machine.";

    @FXML
    private StackPane screen_pane;
    @FXML
    private ImageView play_icon;
    @FXML
    private Button play_button;
    @FXML
    private ProgressBar progress_bar;
    @FXML
    private Label time_label;
    @FXML
    private Label title_label;

    private VideoFull video;
    private boolean playing;
    /** True if the file of the video exists and can be read by the player. */
    private boolean playable;
    private boolean ended;
    private MediaPlayer mediaPlayer;

    /**
     * Load the local video to play
     *
     * @param video (VideoFull) downloaded or shared video, with its local file path
     */
    public void loadVideo(VideoFull video) {
        this.video = video;
        this.playing = false;
        this.ended = false;
        String error = checkPlayable(video.getFilePath());
        playable = error == null;
        if (error != null) {
            showError(error);
        }
        displayProgress(Duration.ZERO, Duration.UNKNOWN);
        disposePlayer();
        if (playable) {
            createPlayer(Path.of(video.getFilePath()).toUri().toString());
        }
        refreshView();
    }

    /**
     * Create the MediaPlayer and its MediaView in screen_pane, with the play icon on top
     *
     * @param source (String) URI of the local video file
     */
    private void createPlayer(String source) {
        Media media;
        try {
            media = new Media(source);
            mediaPlayer = new MediaPlayer(media);
        } catch (MediaException e) {
            onPlayerError(e);
            return;
        }
        MediaPlayer player = mediaPlayer;
        media.setOnError(() -> onPlayerError(media.getError()));
        player.setOnError(() -> onPlayerError(player.getError()));

        MediaView mediaView = new MediaView(player);
        mediaView.setPreserveRatio(true);
        // Not managed: the size of screen_pane must not depend on the size of the video,
        // otherwise binding the fit size to the pane size makes a layout loop (stutter)
        mediaView.setManaged(false);
        mediaView.fitWidthProperty().bind(screen_pane.widthProperty());
        mediaView.fitHeightProperty().bind(screen_pane.heightProperty());
        // Center the video in the pane (StackPane does not lay out unmanaged nodes)
        mediaView.layoutXProperty().bind(Bindings.createDoubleBinding(
                () -> (screen_pane.getWidth() - mediaView.getLayoutBounds().getWidth()) / 2,
                screen_pane.widthProperty(), mediaView.layoutBoundsProperty()));
        mediaView.layoutYProperty().bind(Bindings.createDoubleBinding(
                () -> (screen_pane.getHeight() - mediaView.getLayoutBounds().getHeight()) / 2,
                screen_pane.heightProperty(), mediaView.layoutBoundsProperty()));
        screen_pane.getChildren().setAll(mediaView, play_icon);

        player.currentTimeProperty().addListener((obs, old_time, new_time) ->
                displayProgress(new_time, player.getTotalDuration())
        );
        player.setOnEndOfMedia(() -> {
            playing = false;
            ended = true;
            player.pause();   // keeps the last frame on screen
            refreshView();    // button back to "Lecture", play icon visible
        });

        // Release the player as soon as the screen is left, whatever the way (Retour, side menu...)
        screen_pane.sceneProperty().addListener((obs, old_scene, new_scene) -> {
            if (new_scene == null && mediaPlayer == player) {
                playing = false;
                disposePlayer();
            }
        });
    }

    /**
     * Error of the Media or the MediaPlayer (unsupported codec, corrupted file...):
     * the player is released and the user is informed
     *
     * @param error (MediaException) error raised by JavaFX Media
     */
    private void onPlayerError(MediaException error) {
        playable = false;
        playing = false;
        disposePlayer();
        refreshView();
        String details = error != null && error.getMessage() != null ? "\n(" + error.getMessage() + ")" : "";
        // showAndWait is not allowed during a layout or an animation: show it on the next pulse
        Platform.runLater(() -> showError("Impossible de lire cette vidéo : format ou codec non supporté "
                + "(seules les vidéos MP4 H.264/AAC peuvent être lues)." + details));
    }

    /**
     * Stop and release the current MediaPlayer, if any
     */
    private void disposePlayer() {
        if (mediaPlayer != null) {
            MediaPlayer player = mediaPlayer;
            mediaPlayer = null;
            player.stop();
            player.dispose();
        }
    }

    @Override
    public void refreshView() {
        if (video == null) {
            return;
        }
        title_label.setText(video.getSharedInfo() != null ? video.getSharedInfo().getTitle() : "");
        play_button.setText(playing ? "Pause" : "Lecture");
        play_icon.setVisible(!playing);
    }

    /**
     * Toggle the video playing
     */
    @FXML
    private void togglePlay() {
        if (!playable) {
            return;
        }
        playing = !playing;
        if (mediaPlayer != null) {
            if (playing) {
                if (ended) {
                    mediaPlayer.seek(Duration.ZERO);
                    ended = false;
                }
                mediaPlayer.play();
            } else {
                mediaPlayer.pause();
            }
        }
        refreshView();
    }

    /** "Retour": back to the video detail (05b or 05c). */
    @FXML
    private void goBack() {
        playing = false;
        disposePlayer();
        core.goBack();
    }

    /**
     * Update the progress bar and the "elapsed / total" time label
     *
     * @param current (Duration) elapsed time
     * @param total   (Duration) total duration of the video, unknown before the video is loaded
     */
    private void displayProgress(Duration current, Duration total) {
        double progress = 0;
        if (current != null && total != null && !total.isUnknown() && !total.isIndefinite() && total.toMillis() > 0) {
            progress = Math.min(1, Math.max(0, current.toMillis() / total.toMillis()));
        }
        progress_bar.setProgress(progress);
        time_label.setText(formatTime(current) + " / " + formatTime(total));
    }

    /**
     * Check that the video can be played on this machine
     *
     * @param file_path (String) local path of the video file
     * @return (String) the error message to display, or null if the video can be played
     */
    static String checkPlayable(String file_path) {
        if (file_path == null || file_path.isBlank()) {
            return NOT_AVAILABLE;
        }
        Path file = Path.of(file_path);
        if (!Files.isRegularFile(file)) {
            return NOT_AVAILABLE;
        }
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (!name.endsWith("." + VideoFormat.mp4.name())) {
            return "Ce format vidéo ne peut pas être lu (MP4 uniquement).";
        }
        return null;
    }

    /**
     * Format a duration as "mm:ss"
     *
     * @param time (Duration) the duration to format
     * @return (String) e.g. "01:23" for 83 seconds, "00:00" if the duration is unknown
     */
    static String formatTime(Duration time) {
        if (time == null || time.isUnknown() || time.isIndefinite()) {
            return "00:00";
        }
        long seconds = (long) Math.floor(time.toSeconds());
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }
}
