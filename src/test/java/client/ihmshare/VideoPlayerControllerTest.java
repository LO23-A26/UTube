package client.ihmshare;

import javafx.util.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Unit tests of the logic of the video player (06) that does not need the view.
 *
 * @author Romain Tesseyre
 * @version 1.0
 */
class VideoPlayerControllerTest {

    @Test
    void formatTime() {
        assertEquals("00:00", VideoPlayerController.formatTime(Duration.ZERO));
        assertEquals("00:05", VideoPlayerController.formatTime(Duration.seconds(5)));
        assertEquals("01:23", VideoPlayerController.formatTime(Duration.seconds(83)));
        assertEquals("01:23", VideoPlayerController.formatTime(Duration.seconds(83.9)));
        assertEquals("60:00", VideoPlayerController.formatTime(Duration.minutes(60)));
        assertEquals("00:00", VideoPlayerController.formatTime(Duration.UNKNOWN));
        assertEquals("00:00", VideoPlayerController.formatTime(null));
    }

    @Test
    void checkPlayable(@TempDir Path temp_dir) throws IOException {
        Path mp4 = Files.createFile(temp_dir.resolve("clip.mp4"));
        Path upper_mp4 = Files.createFile(temp_dir.resolve("CLIP2.MP4"));
        Path avi = Files.createFile(temp_dir.resolve("clip.avi"));
        Path txt = Files.createFile(temp_dir.resolve("notes.txt"));

        assertNull(VideoPlayerController.checkPlayable(mp4.toString()));
        assertNull(VideoPlayerController.checkPlayable(upper_mp4.toString()));
        assertNotNull(VideoPlayerController.checkPlayable(avi.toString()));
        assertNotNull(VideoPlayerController.checkPlayable(txt.toString()));
        assertNotNull(VideoPlayerController.checkPlayable(temp_dir.resolve("missing.mp4").toString()));
        assertNotNull(VideoPlayerController.checkPlayable(temp_dir.toString()));
        assertNotNull(VideoPlayerController.checkPlayable(null));
        assertNotNull(VideoPlayerController.checkPlayable(""));
        assertNotNull(VideoPlayerController.checkPlayable("   "));
    }
}
