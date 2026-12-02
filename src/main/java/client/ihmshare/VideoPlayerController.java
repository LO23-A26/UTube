package client.ihmshare;

import common.dataclasses.VideoFormat;
import common.dataclasses.VideoFull;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.media.Media;
import javafx.scene.media.MediaException;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import javafx.util.Duration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Controller of the video player (06): plays a local MP4 video with the JavaFX MediaPlayer
 * (design document §3, use case 4.2.3, sequence 5.2.4).
 *
 * @author IHM-Share
 * @author Romain Tesseyre
 * @version 1.2
 */
public class VideoPlayerController extends ShareController {

    public static final String VIEW = "/client/ihmshare/video-player-view.fxml";

    private static final String NOT_AVAILABLE = "La vidéo n'est pas disponible sur cette machine.";
    private static final String NOT_READABLE = "Ce format vidéo ne peut pas être lu.";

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
    /** Player of the loaded video, null if no video can be played. */
    private MediaPlayer media_player;
    /** Display of the player, placed in screen_pane under the play icon. */
    private MediaView media_view;

    /**
     * Load the local video to play
     *
     * @param video (VideoFull) downloaded or shared video, with its local file path
     */
    public void loadVideo(VideoFull video) {
        disposePlayer();
        this.video = video;
        this.playing = false;
        String error = checkPlayable(video.getFilePath());
        playable = error == null;
        displayProgress(Duration.ZERO, Duration.UNKNOWN);
        refreshView();
        if (error != null) {
            showError(error);
            return;
        }
        try {
            // Media needs a URI ("file:///..."), not a plain path
            Media media = new Media(Path.of(video.getFilePath()).toUri().toString());
            media_player = new MediaPlayer(media);
        } catch (MediaException e) {
            playable = false;
            showError(NOT_READABLE);
            return;
        }

        media_view = new MediaView(media_player);
        media_view.setPreserveRatio(true);
        media_view.fitWidthProperty().bind(screen_pane.widthProperty());
        media_view.fitHeightProperty().bind(screen_pane.heightProperty());
        screen_pane.getChildren().add(0, media_view);

        media_player.currentTimeProperty().addListener(
                (observable, old_time, new_time) -> displayProgress(new_time, media_player.getTotalDuration()));
        media_player.setOnReady(() -> displayProgress(media_player.getCurrentTime(), media_player.getTotalDuration()));
        media_player.setOnEndOfMedia(() -> {
            media_player.stop();
            playing = false;
            refreshView();
        });
        media_player.setOnError(() -> {
            playable = false;
            playing = false;
            refreshView();
            showError(NOT_READABLE);
        });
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
        if (!playable || media_player == null) {
            return;
        }
        if (playing) {
            media_player.pause();
        } else {
            media_player.play();
        }
        playing = !playing;
        // TODO: play() or pause() the MediaPlayer once javafx-media is a dependency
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
     * Stop the player and free the video file, so that the sound stops when leaving the screen
     */
    private void disposePlayer() {
        if (media_player != null) {
            media_player.stop();
            media_player.dispose();
            media_player = null;
        }
        if (media_view != null) {
            screen_pane.getChildren().remove(media_view);
            media_view = null;
        }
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
