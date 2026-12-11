package client.ihmshare;

import common.dataclasses.VideoFormat;
import common.dataclasses.VideoFull;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import javafx.stage.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Controller of the video player (06).
 * <p>
 * TODO: real playback needs the javafx-media module (MediaPlayer + MediaView in screen_pane),
 * which is not a dependency of the project yet. For now the view checks the file and shows the controls.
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
    private Button rewind_button;
    @FXML
    private Button forward_button;
    @FXML
    private Button fullscreen_button;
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
    /** True once the listener on the full screen state of the window is registered. */
    private boolean fullScreenListened;

    /** Time skipped by the "rewind" and "forward" buttons. */
    private static final Duration SKIP = Duration.seconds(10);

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
        refreshView();
        // TODO: once javafx-media is a dependency, create the Media, the MediaPlayer and a MediaView in screen_pane,
        //  then call displayProgress from the listener of the current time of the player
        if (playable) {
            if (mediaPlayer != null) {
                mediaPlayer.stop();
                mediaPlayer.dispose();
            }
            String source = Path.of(video.getFilePath()).toUri().toString();
            Media media = new Media(source);
            mediaPlayer = new MediaPlayer(media);

            MediaView mediaView = new MediaView(mediaPlayer);
            mediaView.setPreserveRatio(true);
            mediaView.fitWidthProperty().bind(screen_pane.widthProperty());
            mediaView.fitHeightProperty().bind(screen_pane.heightProperty());
            // the view is not managed: its size never feeds back into the size of screen_pane
            mediaView.setManaged(false);
            mediaView.layoutBoundsProperty().addListener((obs, oldB, b) -> centerMediaView(mediaView));
            screen_pane.widthProperty().addListener((obs, oldW, w) -> centerMediaView(mediaView));
            screen_pane.heightProperty().addListener((obs, oldH, h) -> centerMediaView(mediaView));
            // keep the play icon on top of the video
            screen_pane.getChildren().removeIf(MediaView.class::isInstance);
            screen_pane.getChildren().add(0, mediaView);

            // currentTime changes on every frame: refresh the UI only when the displayed second changes,
            // otherwise the CSS/layout pass on each frame makes the video stutter
            mediaPlayer.currentTimeProperty().addListener((obs, oldTime, newTime) -> {
                if (oldTime == null || (long) oldTime.toSeconds() != (long) newTime.toSeconds()) {
                    displayProgress(newTime, mediaPlayer.getTotalDuration());
                }
            });
            mediaPlayer.setOnReady(() -> displayProgress(mediaPlayer.getCurrentTime(), mediaPlayer.getTotalDuration()));
            mediaPlayer.setOnEndOfMedia(() -> {
                playing = false;
                ended = true;
                mediaPlayer.pause();   // keeps the last frame on screen
                refreshView();         // button back to "Lecture", play icon visible
            });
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
        play_button.setDisable(!playable);
        rewind_button.setDisable(!playable);
        forward_button.setDisable(!playable);
    }

    /** "⏪ 10 s": go back 10 seconds in the video. */
    @FXML
    private void rewind() {
        skip(SKIP.negate());
    }

    /** "10 s ⏩": go forward 10 seconds in the video. */
    @FXML
    private void forward() {
        skip(SKIP);
    }

    /**
     * Move the playing position, kept between the start and the end of the video
     *
     * @param offset (Duration) time to add to the current position, negative to go back
     */
    private void skip(Duration offset) {
        if (!playable || mediaPlayer == null) {
            return;
        }
        Duration total = mediaPlayer.getTotalDuration();
        Duration target = mediaPlayer.getCurrentTime().add(offset);
        if (target.lessThan(Duration.ZERO)) {
            target = Duration.ZERO;
        }
        if (total != null && !total.isUnknown() && !total.isIndefinite() && target.greaterThan(total)) {
            target = total;
        }
        if (ended && offset.lessThan(Duration.ZERO)) {
            ended = false;
        }
        mediaPlayer.seek(target);
        displayProgress(target, total);
    }

    /** "Agrandir" / "Réduire": toggle the full screen mode of the window. */
    @FXML
    private void toggleFullScreen() {
        if (!(screen_pane.getScene().getWindow() instanceof Stage stage)) {
            return;
        }
        if (!fullScreenListened) {
            // also catches the exit with the Escape key
            stage.fullScreenProperty().addListener((obs, was, isFull) ->
                    fullscreen_button.setText(Boolean.TRUE.equals(isFull) ? "Réduire" : "Agrandir"));
            fullScreenListened = true;
        }
        stage.setFullScreen(!stage.isFullScreen());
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
        // TODO: play() or pause() the MediaPlayer once javafx-media is a dependency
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
        // TODO: stop() then dispose() the MediaPlayer once javafx-media is a dependency
        if (mediaPlayer != null) {
            mediaPlayer.stop();
            mediaPlayer.dispose();
            mediaPlayer = null;
        }
        if (screen_pane.getScene().getWindow() instanceof Stage stage && stage.isFullScreen()) {
            stage.setFullScreen(false);
        }
        core.goBack();
    }

    /**
     * Center the (unmanaged) media view in the playing area
     *
     * @param mediaView (MediaView) the view of the video
     */
    private void centerMediaView(MediaView mediaView) {
        mediaView.relocate(
                (screen_pane.getWidth() - mediaView.getLayoutBounds().getWidth()) / 2,
                (screen_pane.getHeight() - mediaView.getLayoutBounds().getHeight()) / 2);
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
