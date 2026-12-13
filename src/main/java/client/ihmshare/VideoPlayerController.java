package client.ihmshare;

import common.dataclasses.VideoFormat;
import common.dataclasses.VideoFull;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.media.Media;
import javafx.scene.media.MediaException;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Controller of the video player (06).
 * <p>
 * Plays the local MP4 file with a MediaPlayer displayed in screen_pane, with the usual controls:
 * play / pause, timeline to move in the video, skip backward / forward, volume and mute, playback
 * speed, loop, and full screen of the video only (the player is moved into a separate full screen
 * window, the application window stays as it is). Keyboard shortcuts are available.
 * <p>
 * The player is released as soon as the screen is left, and playback errors (unsupported codec...)
 * are shown to the user.
 *
 * @author IHM-Share
 * @author Romain Tesseyre
 * @version 2.0
 */
public class VideoPlayerController extends ShareController {

    public static final String VIEW = "/client/ihmshare/video-player-view.fxml";

    private static final String NOT_AVAILABLE = "La vidéo n'est pas disponible sur cette machine.";

    /** Jump of the buttons −10 s / +10 s and of the keys J / L. */
    static final Duration LONG_SKIP = Duration.seconds(10);
    /** Jump of the arrow keys ← / →. */
    static final Duration SHORT_SKIP = Duration.seconds(5);
    /** Volume change of the arrow keys ↑ / ↓. */
    private static final double VOLUME_STEP = 0.1;
    /** Playback speeds offered to the user. */
    static final List<Double> SPEEDS = List.of(0.25, 0.5, 0.75, 1.0, 1.25, 1.5, 1.75, 2.0);

    private static final String PLAYER_BOX_STYLE = "-fx-background-color: white;";
    private static final String PLAYER_BOX_FULL_SCREEN_STYLE = "-fx-background-color: black; -fx-padding: 12;";

    @FXML
    private VBox root;
    @FXML
    private VBox player_box;
    @FXML
    private StackPane screen_pane;
    @FXML
    private ImageView play_icon;
    @FXML
    private Label osd_label;
    @FXML
    private Label current_time_label;
    @FXML
    private Slider seek_slider;
    @FXML
    private Label total_time_label;
    @FXML
    private Button restart_button;
    @FXML
    private Button back_button;
    @FXML
    private Button play_button;
    @FXML
    private Button mute_button;
    @FXML
    private Slider volume_slider;
  
    private Button rewind_button;
    @FXML
    private Button forward_button;
    @FXML
    private Button fullscreen_button;
    @FXML
    private ProgressBar progress_bar;
    @FXML
    private ComboBox<Double> speed_box;
    @FXML
    private ToggleButton loop_button;
    @FXML
    private Button fullscreen_button;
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

    /** Sound cut by the user (kept when the volume is changed). */
    private final BooleanProperty muted = new SimpleBooleanProperty(false);
    /** True while the timeline is moved by the player, so that it does not trigger a seek. */
    private boolean updating_slider;
    /** Show the remaining time instead of the total duration. */
    private boolean show_remaining;

    /** Separate window showing the player in full screen, null when not in full screen. */
    private Stage full_screen_stage;
    /** Position of player_box in root, to put it back when leaving the full screen. */
    private int player_box_index;

    private final PauseTransition osd_timer = new PauseTransition(Duration.seconds(1.2));
    private final EventHandler<KeyEvent> shortcuts = this::onKeyPressed;

    /**
     * Initialize the controls, called by the FXMLLoader
     */
    @FXML
    private void initialize() {
        // Playback speed
        speed_box.getItems().setAll(SPEEDS);
        speed_box.setConverter(new StringConverter<>() {
            @Override
            public String toString(Double speed) {
                return speed == null ? "" : formatSpeed(speed);
            }

            @Override
            public Double fromString(String text) {
                return 1.0;
            }
        });
        speed_box.setValue(1.0);
        speed_box.valueProperty().addListener((obs, old_speed, new_speed) -> {
            if (new_speed != null) {
                showOsd("Vitesse " + formatSpeed(new_speed));
            }
            focusPlayer();
        });

        // Volume and mute
        volume_slider.valueProperty().addListener((obs, old_volume, new_volume) -> {
            if (new_volume.doubleValue() > 0 && muted.get()) {
                muted.set(false);
            }
            refreshSoundButton();
        });
        muted.addListener((obs, was_muted, is_muted) -> refreshSoundButton());

        // Timeline: a click on the bar or the end of a drag moves the video
        seek_slider.valueProperty().addListener((obs, old_value, new_value) -> {
            if (updating_slider) {
                return;
            }
            if (seek_slider.isValueChanging()) {
                current_time_label.setText(formatTime(fractionToTime(new_value.doubleValue())));
            } else {
                seekToFraction(new_value.doubleValue());
            }
        });
        seek_slider.valueChangingProperty().addListener((obs, was_changing, is_changing) -> {
            if (!is_changing) {
                seekToFraction(seek_slider.getValue());
            }
        });

        loop_button.selectedProperty().addListener((obs, was_looping, is_looping) -> {
            if (mediaPlayer != null) {
                mediaPlayer.setCycleCount(is_looping ? MediaPlayer.INDEFINITE : 1);
            }
            showOsd(is_looping ? "Lecture en boucle" : "Boucle désactivée");
            focusPlayer();
        });

        osd_timer.setOnFinished(event -> osd_label.setVisible(false));

        // Keyboard shortcuts on the whole screen (the full screen window has its own filter)
        root.addEventFilter(KeyEvent.KEY_PRESSED, shortcuts);

        // Release the player as soon as the screen is left, whatever the way (Retour, side menu...)
        root.sceneProperty().addListener((obs, old_scene, new_scene) -> {
            if (new_scene == null) {
                playing = false;
                exitFullScreen();
                disposePlayer();
            }
        });
        refreshSoundButton();
    }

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
        focusPlayer();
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

        // Settings chosen by the user are kept from one video to the next
        player.volumeProperty().bind(volume_slider.valueProperty());
        player.muteProperty().bind(muted);
        player.rateProperty().bind(Bindings.createDoubleBinding(
                () -> speed_box.getValue() == null ? 1.0 : speed_box.getValue(), speed_box.valueProperty()));
        player.setCycleCount(loop_button.isSelected() ? MediaPlayer.INDEFINITE : 1);

        MediaView mediaView = new MediaView(player);
        mediaView.setPreserveRatio(true);
        mediaView.setMouseTransparent(true);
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
        screen_pane.getChildren().setAll(mediaView, play_icon, osd_label);

        player.currentTimeProperty().addListener((obs, old_time, new_time) ->
                displayProgress(new_time, player.getTotalDuration())
        );
        player.setOnReady(() -> displayProgress(player.getCurrentTime(), player.getTotalDuration()));
        player.setOnEndOfMedia(() -> {
            playing = false;
            ended = true;
            player.pause();   // keeps the last frame on screen
            refreshView();    // button back to "Lecture", play icon visible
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
        exitFullScreen();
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
            player.volumeProperty().unbind();
            player.muteProperty().unbind();
            player.rateProperty().unbind();
            player.stop();
            player.dispose();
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
        boolean disabled = !playable || mediaPlayer == null;
        for (Node control : List.of(play_button, seek_slider, back_button, forward_button,
                restart_button, fullscreen_button)) {
            control.setDisable(disabled);
        }
        fullscreen_button.setText(full_screen_stage != null ? "Quitter" : "Plein écran");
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

    // ---------- Play, pause and moves in the video ----------

    /**
     * Toggle the video playing
     */
    @FXML
    private void togglePlay() {
        if (!playable || mediaPlayer == null) {
            return;
        }
        playing = !playing;
        if (playing) {
            if (ended) {
                mediaPlayer.seek(Duration.ZERO);
                ended = false;
            }
            mediaPlayer.play();
        } else {
            mediaPlayer.pause();
        }
        refreshView();
        focusPlayer();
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

    /** "−10 s": move 10 seconds backward. */
    @FXML
    private void skipBackward() {
        skip(LONG_SKIP.negate());
    }

    /** "+10 s": move 10 seconds forward. */
    @FXML
    private void skipForward() {
        skip(LONG_SKIP);
    }

    /** "Début": back to the beginning of the video. */
    @FXML
    private void restart() {
        seek(Duration.ZERO);
        showOsd("Début");
    }

    /**
     * Move in the video relatively to the current time
     *
     * @param offset (Duration) negative to go backward
     */
    private void skip(Duration offset) {
        if (mediaPlayer == null) {
            return;
        }
        seek(mediaPlayer.getCurrentTime().add(offset));
        long seconds = Math.round(offset.toSeconds());
        showOsd((seconds > 0 ? "+" : "−") + Math.abs(seconds) + " s");
    }

    /**
     * Move the video to a time, kept between the beginning and the end
     *
     * @param time (Duration) wanted time
     */
    private void seek(Duration time) {
        if (mediaPlayer == null || !playable) {
            return;
        }
        Duration target = clamp(time, mediaPlayer.getTotalDuration());
        Duration total = mediaPlayer.getTotalDuration();
        if (ended && (!isKnown(total) || target.lessThan(total))) {
            ended = false;
        }
        mediaPlayer.seek(target);
        displayProgress(target, total);
        focusPlayer();
    }

    /**
     * Move the video to a position of the timeline
     *
     * @param fraction (double) position between 0 (beginning) and 1 (end)
     */
    private void seekToFraction(double fraction) {
        if (mediaPlayer == null) {
            return;
        }
        seek(fractionToTime(fraction));
    }

    /**
     * Time of the video at a position of the timeline
     *
     * @param fraction (double) position between 0 and 1
     * @return (Duration) corresponding time, ZERO if the duration is not known yet
     */
    private Duration fractionToTime(double fraction) {
        Duration total = mediaPlayer == null ? Duration.UNKNOWN : mediaPlayer.getTotalDuration();
        if (!isKnown(total)) {
            return Duration.ZERO;
        }
        return total.multiply(Math.min(1, Math.max(0, fraction)));
    }

    // ---------- Sound and speed ----------

    /** "Son" / "Muet": cut or put back the sound. */
    @FXML
    private void toggleMute() {
        if (!muted.get() && volume_slider.getValue() == 0) {
            volume_slider.setValue(0.5);
        } else {
            muted.set(!muted.get());
        }
        showOsd(muted.get() ? "Son coupé" : "Volume " + Math.round(volume_slider.getValue() * 100) + " %");
        focusPlayer();
    }

    /**
     * Change the volume
     *
     * @param delta (double) change of volume, between -1 and 1
     */
    private void changeVolume(double delta) {
        double volume = Math.min(1, Math.max(0, volume_slider.getValue() + delta));
        volume_slider.setValue(Math.round(volume * 100) / 100.0);
        if (delta > 0) {
            muted.set(false);
        }
        showOsd("Volume " + Math.round(volume_slider.getValue() * 100) + " %");
    }

    /** Text of the sound button, depending on the mute and the volume. */
    private void refreshSoundButton() {
        mute_button.setText(muted.get() || volume_slider.getValue() == 0 ? "Muet" : "Son");
    }

    /**
     * Choose the previous or next playback speed
     *
     * @param step (int) -1 for slower, +1 for faster
     */
    private void changeSpeed(int step) {
        Double current = speed_box.getValue();
        int index = SPEEDS.indexOf(current == null ? 1.0 : current);
        if (index < 0) {
            index = SPEEDS.indexOf(1.0);
        }
        int next = Math.min(SPEEDS.size() - 1, Math.max(0, index + step));
        speed_box.setValue(SPEEDS.get(next));
    }

    // ---------- Full screen ----------

    /** "Plein écran" / "Quitter": shows only the video in full screen, not the application. */
    @FXML
    private void toggleFullScreen() {
        if (full_screen_stage != null) {
            exitFullScreen();
        } else {
            enterFullScreen();
        }
    }

    /**
     * Move the player (video and controls) into a separate window in full screen.
     * The application window stays as it is behind.
     */
    private void enterFullScreen() {
        if (full_screen_stage != null || !playable || root.getScene() == null) {
            return;
        }
        player_box_index = root.getChildren().indexOf(player_box);
        root.getChildren().remove(player_box);
        player_box.setStyle(PLAYER_BOX_FULL_SCREEN_STYLE);

        StackPane container = new StackPane(player_box);
        container.setStyle("-fx-background-color: black;");
        Scene scene = new Scene(container, Color.BLACK);
        scene.getStylesheets().setAll(root.getScene().getStylesheets());
        scene.addEventFilter(KeyEvent.KEY_PRESSED, shortcuts);

        Stage stage = new Stage();
        stage.initOwner(root.getScene().getWindow());
        stage.setTitle(title_label.getText());
        stage.setScene(scene);
        stage.setFullScreenExitHint("Appuyez sur Échap ou F pour quitter le plein écran");
        stage.setFullScreenExitKeyCombination(KeyCombination.NO_MATCH); // Escape is handled by the shortcuts
        stage.fullScreenProperty().addListener((obs, was_full, is_full) -> {
            if (!is_full) {
                exitFullScreen();
            }
        });
        stage.setOnHidden(event -> exitFullScreen());
        full_screen_stage = stage;
        stage.setFullScreen(true);
        stage.show();
        refreshView();
        focusPlayer();
    }

    /**
     * Close the full screen window and put the player back in the screen 06
     */
    private void exitFullScreen() {
        if (full_screen_stage == null) {
            return;
        }
        Stage stage = full_screen_stage;
        full_screen_stage = null;
        ((Pane) player_box.getParent()).getChildren().remove(player_box);
        player_box.setStyle(PLAYER_BOX_STYLE);
        root.getChildren().add(Math.min(player_box_index, root.getChildren().size()), player_box);
        stage.hide();
        refreshView();
        focusPlayer();
    }

    // ---------- Mouse and keyboard ----------

    /**
     * Click on the video: play / pause; double click: full screen
     *
     * @param event (MouseEvent) the click
     */
    @FXML
    private void onScreenClicked(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        if (event.getClickCount() == 2) {
            togglePlay(); // cancels the play / pause of the first click
            toggleFullScreen();
        } else if (event.getClickCount() == 1) {
            togglePlay();
        }
        focusPlayer();
    }

    /** Click on the total duration: switch between total and remaining time. */
    @FXML
    private void toggleRemainingTime() {
        show_remaining = !show_remaining;
        if (mediaPlayer != null) {
            displayProgress(mediaPlayer.getCurrentTime(), mediaPlayer.getTotalDuration());
        }
    }

    /**
     * Keyboard shortcuts of the player
     *
     * @param event (KeyEvent) the key pressed
     */
    private void onKeyPressed(KeyEvent event) {
        if (event.isControlDown() || event.isAltDown() || event.isMetaDown()) {
            return;
        }
        String text = event.getText();
        KeyCode code = event.getCode();
        boolean handled = true;
        if (code == KeyCode.SPACE || code == KeyCode.K) {
            togglePlay();
        } else if (code == KeyCode.LEFT) {
            skip(SHORT_SKIP.negate());
        } else if (code == KeyCode.RIGHT) {
            skip(SHORT_SKIP);
        } else if (code == KeyCode.J) {
            skip(LONG_SKIP.negate());
        } else if (code == KeyCode.L) {
            skip(LONG_SKIP);
        } else if (code == KeyCode.UP) {
            changeVolume(VOLUME_STEP);
        } else if (code == KeyCode.DOWN) {
            changeVolume(-VOLUME_STEP);
        } else if (code == KeyCode.M) {
            toggleMute();
        } else if (code == KeyCode.F) {
            toggleFullScreen();
        } else if (code == KeyCode.ESCAPE && full_screen_stage != null) {
            exitFullScreen();
        } else if (code == KeyCode.HOME) {
            restart();
        } else if (code == KeyCode.END && mediaPlayer != null) {
            seek(mediaPlayer.getTotalDuration());
        } else if ("<".equals(text)) {
            changeSpeed(-1);
        } else if (">".equals(text)) {
            changeSpeed(1);
        } else if (code.isDigitKey()) {
            // 0 to 9: jump to 0 %, 10 %... 90 % of the video (also the digits of the AZERTY top row)
            int digit = digitOf(code);
            if (digit >= 0) {
                seekToFraction(digit / 10.0);
                showOsd(digit * 10 + " %");
            }
        } else {
            handled = false;
        }
        if (handled) {
            event.consume();
        }
    }

    /**
     * Digit of a digit key (top row or numeric keypad)
     *
     * @param code (KeyCode) the key
     * @return (int) its digit, or -1
     */
    static int digitOf(KeyCode code) {
        String name = code.getName(); // "0" or "Numpad 0"
        char last = name.isEmpty() ? ' ' : name.charAt(name.length() - 1);
        return Character.isDigit(last) ? last - '0' : -1;
    }

    /** Give the keyboard focus to the player, so that the shortcuts work. */
    private void focusPlayer() {
        Platform.runLater(() -> {
            Parent target = player_box.getScene() != null ? player_box : root;
            target.requestFocus();
        });
    }

    /**
     * Show for a short time an indication on the video (+10 s, volume...)
     *
     * @param message (String) text to show
     */
    private void showOsd(String message) {
        osd_label.setText(message);
        osd_label.setVisible(true);
        osd_timer.playFromStart();
    }

    // ---------- Display of the time ----------

    /**
     * Update the timeline and the "elapsed" and "total" (or "remaining") time labels
     *
     * @param current (Duration) elapsed time
     * @param total   (Duration) total duration of the video, unknown before the video is loaded
     */
    private void displayProgress(Duration current, Duration total) {
        double progress = 0;
        if (current != null && isKnown(total) && total.toMillis() > 0) {
            progress = Math.min(1, Math.max(0, current.toMillis() / total.toMillis()));
        }
        if (!seek_slider.isValueChanging()) {
            updating_slider = true;
            seek_slider.setValue(progress);
            updating_slider = false;
            current_time_label.setText(formatTime(current));
        }
        if (show_remaining && isKnown(total) && current != null) {
            total_time_label.setText("−" + formatTime(total.subtract(current)));
        } else {
            total_time_label.setText(formatTime(total));
        }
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
     * @param time (Duration) a duration
     * @return (boolean) true if the duration is a real value (not null, unknown nor indefinite)
     */
    private static boolean isKnown(Duration time) {
        return time != null && !time.isUnknown() && !time.isIndefinite();
    }

    /**
     * Keep a time between the beginning and the end of the video
     *
     * @param time  (Duration) wanted time
     * @param total (Duration) total duration, may be unknown
     * @return (Duration) the time, at least ZERO and at most the total duration if it is known
     */
    static Duration clamp(Duration time, Duration total) {
        if (!isKnown(time) || time.lessThan(Duration.ZERO)) {
            return Duration.ZERO;
        }
        if (isKnown(total) && time.greaterThan(total)) {
            return total;
        }
        return time;
    }

    /**
     * Format a playback speed
     *
     * @param speed (double) the speed
     * @return (String) e.g. "x1", "x1,5", "x0,25"
     */
    static String formatSpeed(double speed) {
        String number = speed == Math.rint(speed)
                ? String.valueOf((long) speed)
                : String.valueOf(speed).replace('.', ',');
        return "x" + number;
    }

    /**
     * Format a duration as "mm:ss", or "h:mm:ss" from one hour
     *
     * @param time (Duration) the duration to format
     * @return (String) e.g. "01:23" for 83 seconds, "1:02:03" for 3723 seconds, "00:00" if the duration is unknown
     */
    static String formatTime(Duration time) {
        if (!isKnown(time) || time.lessThan(Duration.ZERO)) {
            return "00:00";
        }
        long seconds = (long) Math.floor(time.toSeconds());
        if (seconds >= 3600) {
            return String.format("%d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60);
        }
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }
}
