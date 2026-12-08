package client.data;

import common.dataclasses.Comment;
import common.dataclasses.Rating;
import common.dataclasses.UserFull;
import common.dataclasses.VideoFormat;
import common.dataclasses.VideoFull;
import common.dataclasses.VideoLight;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link ProfileSaver} persistence, archive export/import and Zip Slip protection.
 *
 * @author Jean Van Gysel
 * @version 1.0
 */
class ProfileSaverTest {

    private final List<UUID> created_profile_uuids = new ArrayList<>();

    @AfterEach
    void tearDown() {
        for (UUID uuid : created_profile_uuids) {
            ProfileSaver.deleteDirectory(Path.of(ProfileSaver.profile_dir, uuid.toString()).toFile());
        }
        created_profile_uuids.clear();
    }

    private Path createTempPng(Path dir, String name, int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.BLUE);
        graphics.fillRect(0, 0, width, height);
        graphics.dispose();

        Path png_path = dir.resolve(name);
        ImageIO.write(image, "png", png_path.toFile());
        return png_path;
    }

    @Test
    @DisplayName("Saving and restoring a profile preserves fields and compact avatar thumbnail")
    void saveAndRestoreUniqueProfilePreservesUserAndAvatar(@TempDir Path temp_dir) throws IOException {
        ProfileSaver saver = new ProfileSaver();
        Path avatar_path = createTempPng(temp_dir, "avatar.png", 200, 100);

        UserFull user = new UserFull("alice_test", avatar_path.toString(), "secret",
                "Alice", "Test", LocalDate.of(2000, 1, 15));
        UUID user_uuid = user.getSharedInfo().getUuid();
        created_profile_uuids.add(user_uuid);

        saver.saveProfile(user);

        String saved_dir = Path.of(ProfileSaver.profile_dir, user_uuid.toString()).toString();
        UserFull restored = saver.restoreUniqueProfile(saved_dir);

        assertEquals(user_uuid, restored.getSharedInfo().getUuid());
        assertEquals("alice_test", restored.getSharedInfo().getPseudo());
        assertEquals("secret", restored.getPassword());
        assertNotNull(restored.getSharedInfo().getAvatar());
        assertNotNull(restored.getSharedInfo().getAvatarBytes());

        BufferedImage decoded_thumbnail = ImageIO.read(new ByteArrayInputStream(restored.getSharedInfo().getAvatarBytes()));
        assertNotNull(decoded_thumbnail);
        assertEquals(100, decoded_thumbnail.getWidth());
        assertEquals(100, decoded_thumbnail.getHeight());
    }

    @Test
    @DisplayName("Exporting and importing a profile bundles videos and remaps local file paths")
    void exportAndImportProfileBundlesVideoAndRemapsPaths(@TempDir Path temp_dir) throws IOException {
        ProfileSaver saver = new ProfileSaver();
        UserFull user = new UserFull("export_user", "pwd", "Jean", "Test", LocalDate.of(1999, 5, 10));
        UUID user_uuid = user.getSharedInfo().getUuid();
        created_profile_uuids.add(user_uuid);

        Path source_video = temp_dir.resolve("sample.mp4");
        byte[] video_content = "fake-mp4-binary-payload-123456".getBytes(StandardCharsets.UTF_8);
        Files.write(source_video, video_content);

        VideoLight video_light = new VideoLight(user.getSharedInfo(), "Sample Video", "Jean", Set.of("demo"));
        UUID video_id = video_light.getVideoId();
        VideoFull video_full = new VideoFull(video_light, source_video.toString(), VideoFormat.mp4,
                new HashMap<UUID, Rating>(), new HashMap<UUID, Comment>());
        user.addUploadedVideo(video_id, video_full);
        user.addSharedVideo(video_light);

        Path export_dir = temp_dir.resolve("exports");
        Files.createDirectories(export_dir);
        saver.exportProfile(export_dir.toString(), user);

        Path zip_path = export_dir.resolve("exported_profile_" + user_uuid + ".zip");
        assertTrue(Files.isRegularFile(zip_path));

        // Simulate importing on another machine where original paths no longer exist
        ProfileSaver.deleteDirectory(Path.of(ProfileSaver.profile_dir, user_uuid.toString()).toFile());
        Files.deleteIfExists(source_video);

        UserFull imported = saver.importProfile(zip_path.toString());

        VideoFull imported_video = imported.getUploadedVideos().get(video_id);
        assertNotNull(imported_video);
        Path expected_remapped_path = Path.of(ProfileSaver.profile_dir, user_uuid.toString(), "videos", video_id + ".mp4");
        assertEquals(expected_remapped_path.toString(), imported_video.getFilePath());
        assertTrue(Files.isRegularFile(expected_remapped_path));
        assertArrayEquals(video_content, Files.readAllBytes(expected_remapped_path));
    }

    @Test
    @DisplayName("Unzip rejects Zip Slip entries escaping target directory")
    void unzipRejectsZipSlipEntry(@TempDir Path temp_dir) throws IOException {
        Path malicious_zip = temp_dir.resolve("malicious.zip");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(malicious_zip.toFile()))) {
            zos.putNextEntry(new ZipEntry("../../evil.txt"));
            zos.write("pwned".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        Path extract_dir = temp_dir.resolve("extract").resolve("nested");
        Files.createDirectories(extract_dir);

        IOException exception = assertThrows(IOException.class,
                () -> ProfileSaver.unzip(malicious_zip.toString(), extract_dir.toString()));
        assertTrue(exception.getMessage().contains("Invalid zip entry path"));
        assertFalse(Files.exists(temp_dir.resolve("evil.txt")));
    }

    @Test
    @DisplayName("Importing an archive without user.ser fails")
    void importProfileRejectsArchiveWithoutUserSer(@TempDir Path temp_dir) throws IOException {
        ProfileSaver saver = new ProfileSaver();
        Path invalid_zip = temp_dir.resolve("invalid.zip");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(invalid_zip.toFile()))) {
            zos.putNextEntry(new ZipEntry("foo/bar.txt"));
            zos.write("hello".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        assertThrows(RuntimeException.class, () -> saver.importProfile(invalid_zip.toString()));
    }
}
