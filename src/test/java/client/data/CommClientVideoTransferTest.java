package client.data;

import common.dataclasses.Comment;
import common.dataclasses.Rating;
import common.dataclasses.UserFull;
import common.dataclasses.UserLight;
import common.dataclasses.VideoFormat;
import common.dataclasses.VideoFull;
import common.dataclasses.VideoLight;
import common.exceptions.AccessDeniedException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Unit tests for video transfer serialization, reviews lifecycle and avatar thumbnails.
 *
 * @author Jean Van Gysel
 * @version 1.0
 */
class CommClientVideoTransferTest {

    private final List<UUID> created_profile_uuids = new ArrayList<>();

    @AfterEach
    void tearDown() {
        for (UUID uuid : created_profile_uuids) {
            ProfileSaver.deleteDirectory(Path.of(ProfileSaver.profile_dir, uuid.toString()).toFile());
        }
        created_profile_uuids.clear();
    }

    @Test
    @DisplayName("askVideo and saveVideo preserve bytes, identity and keep downloaded video out of shared_videos")
    void askVideoAndSaveVideoRoundTripPreservesBytesIdentityAndDoesNotReshare(@TempDir Path temp_dir) throws IOException {
        byte[] original_bytes = new byte[256];
        for (int i = 0; i < original_bytes.length; i++) {
            original_bytes[i] = (byte) (i % 97);
        }
        // Embed 20 consecutive -128 bytes to verify findSeparatory only matches the 1000-byte separator
        for (int i = 40; i < 60; i++) {
            original_bytes[i] = -128;
        }

        Path source_mp4 = temp_dir.resolve("alice_clip.mp4");
        Files.write(source_mp4, original_bytes);

        UserFull alice = new UserFull("Alice", "pwd", "Alice", "Owner", LocalDate.of(2000, 3, 1));
        VideoLight alice_light_video = new VideoLight(alice.getSharedInfo(), "Shared Clip", "Alice", Set.of("clip"));
        UUID video_id = alice_light_video.getVideoId();
        VideoFull alice_full_video = new VideoFull(alice_light_video, source_mp4.toString(), VideoFormat.mp4,
                new HashMap<>(), new HashMap<>());
        alice.addUploadedVideo(video_id, alice_full_video);
        alice.addSharedVideo(alice_light_video);

        DataClientCore alice_core = new DataClientCore();
        alice_core.setUser(alice);
        CommClientCallsDataClientImpl alice_comm = alice_core.getImplInterfaceForComm();

        UserFull bob = new UserFull("Bob", "pwd", "Bob", "Viewer", LocalDate.of(2001, 7, 2));
        created_profile_uuids.add(bob.getSharedInfo().getUuid());
        DataClientCore bob_core = new DataClientCore();
        bob_core.setUser(bob);
        CommClientCallsDataClientImpl bob_comm = bob_core.getImplInterfaceForComm();

        byte[] payload = alice_comm.askVideo(video_id, bob.getSharedInfo().getUuid());
        assertEquals(original_bytes.length, alice_comm.findSeparatory(payload));

        VideoLight saved_video = bob_comm.saveVideo(payload);

        assertEquals(video_id, saved_video.getVideoId());
        assertEquals(alice.getSharedInfo().getUuid(), saved_video.getOwner().getUuid());

        VideoFull bob_saved_full = bob.getUploadedVideos().get(video_id);
        assertNotNull(bob_saved_full);
        Path saved_file = Path.of(bob_saved_full.getFilePath());
        assertTrue(Files.isRegularFile(saved_file));
        assertArrayEquals(original_bytes, Files.readAllBytes(saved_file));

        assertFalse(bob.getSharedVideos().contains(saved_video));
        assertTrue(bob.getSharedVideos().isEmpty());
    }

    @Test
    @DisplayName("giveDetailsAccess returns owned video details and rejects unknown video IDs")
    void giveDetailsAccessReturnsUploadedVideoAndRejectsUnknown() throws AccessDeniedException {
        UserFull owner = new UserFull("Owner", "pwd", "Owner", "User", LocalDate.of(1998, 2, 2));
        VideoLight video_light = new VideoLight(owner.getSharedInfo(), "Detail Video", "Owner", Set.of("info"));
        VideoFull video_full = new VideoFull(video_light, "/tmp/nonexistent.mp4", VideoFormat.mp4,
                new HashMap<>(), new HashMap<>());
        owner.addUploadedVideo(video_light.getVideoId(), video_full);

        DataClientCore core = new DataClientCore();
        core.setUser(owner);
        CommClientCallsDataClientImpl comm_impl = core.getImplInterfaceForComm();

        UserLight requester = new UserLight("Requester");
        VideoFull result = comm_impl.giveDetailsAccess(requester, video_light.getVideoId());
        assertSame(video_full, result);

        assertThrows(AccessDeniedException.class,
                () -> comm_impl.giveDetailsAccess(requester, UUID.randomUUID()));
    }

    @Test
    @DisplayName("Comments and ratings can be added, edited and deleted on an owned video")
    void commentAndRatingLifecycleOnOwnedVideo() {
        UserFull owner = new UserFull("Owner", "pwd", "Owner", "User", LocalDate.of(1998, 2, 2));
        VideoLight video_light = new VideoLight(owner.getSharedInfo(), "Reviewable", "Owner", Set.of("review"));
        UUID video_id = video_light.getVideoId();
        VideoFull video_full = new VideoFull(video_light, "/tmp/video.mp4", VideoFormat.mp4,
                new HashMap<>(), new HashMap<>());
        owner.addUploadedVideo(video_id, video_full);

        ProfileSaver saver_mock = mock(ProfileSaver.class);
        DataClientCore core = new DataClientCore();
        core.setUser(owner);
        core.setProfileSaver(saver_mock);
        CommClientCallsDataClientImpl comm_impl = core.getImplInterfaceForComm();

        UserLight author = new UserLight("Critic");
        UUID author_id = author.getUuid();

        Comment initial_comment = new Comment(author, video_id, LocalDate.now(), "Nice video");
        Comment updated_comment = new Comment(author, video_id, LocalDate.now(), "Very nice video");
        comm_impl.addComment(initial_comment);
        assertEquals("Nice video", video_full.getComments().get(author_id).getText());
        comm_impl.editComment(updated_comment);
        assertEquals("Very nice video", video_full.getComments().get(author_id).getText());
        comm_impl.deleteComment(video_id, author_id);
        assertNull(video_full.getComments().get(author_id));

        Rating initial_rating = new Rating(author, video_id, LocalDate.now(), 4);
        Rating updated_rating = new Rating(author, video_id, LocalDate.now(), 5);
        comm_impl.addRating(initial_rating);
        assertEquals(4, video_full.getRatings().get(author_id).getValue());
        comm_impl.editRating(updated_rating);
        assertEquals(5, video_full.getRatings().get(author_id).getValue());
        comm_impl.deleteRating(video_id, author_id);
        assertNull(video_full.getRatings().get(author_id));

        verify(saver_mock, atLeastOnce()).saveProfile(owner);

        UUID unknown_video_id = UUID.randomUUID();
        assertThrows(AddCommentFailed.class,
                () -> comm_impl.addComment(new Comment(author, unknown_video_id, LocalDate.now(), "Missing")));
        assertThrows(AddRatingFailed.class,
                () -> comm_impl.addRating(new Rating(author, unknown_video_id, LocalDate.now(), 3)));
    }

    @Test
    @DisplayName("UserLight crops and resizes avatar to a compact 128x128 PNG thumbnail")
    void userLightAvatarGeneratesCompact128PngThumbnail(@TempDir Path temp_dir) throws IOException {
        BufferedImage source = new BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = source.createGraphics();
        graphics.setColor(Color.GREEN);
        graphics.fillRect(0, 0, 300, 200);
        graphics.dispose();

        Path png_path = temp_dir.resolve("wide_avatar.png");
        ImageIO.write(source, "png", png_path.toFile());

        UserLight user = new UserLight("avatar_user", png_path.toString());

        assertNotNull(user.getAvatarBytes());
        BufferedImage thumbnail = ImageIO.read(new ByteArrayInputStream(user.getAvatarBytes()));
        assertNotNull(thumbnail);
        assertEquals(128, thumbnail.getWidth());
        assertEquals(128, thumbnail.getHeight());
    }
}
