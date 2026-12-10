package server.data;

import common.dataclasses.Index;
import common.dataclasses.UserLight;
import common.dataclasses.VideoLight;
import common.interfaces.data.InterfaceCommServerCallsDataServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link DataServerCore} and {@link CommServerCallsDataServerImpl}.
 *
 * @author Jean Van Gysel
 * @version 1.0
 */
class DataServerCoreTest {

    @Test
    @DisplayName("Reconnecting user replaces previous user entry and purges previous videos")
    void registerUserAndReconnectionPurgesOldState() {
        DataServerCore core = new DataServerCore();
        InterfaceCommServerCallsDataServer server_interface = core.getInterfaceForCS();

        UserLight alice = new UserLight("Alice");
        VideoLight video_1 = new VideoLight(alice, "First Video", "Alice", Set.of("intro"));
        VideoLight video_2 = new VideoLight(alice, "Second Video", "Alice", Set.of("update"));

        server_interface.registerUserAndGetIndexStructure(alice, Set.of(video_1));
        Index updated_index = server_interface.registerUserAndGetIndexStructure(alice, Set.of(video_2));

        assertEquals(1, updated_index.getUserList().size());
        assertEquals(alice.getUuid(), updated_index.getUserList().get(0).getUuid());
        assertEquals(1, updated_index.getVideoList().size());
        assertEquals(video_2.getVideoId(), updated_index.getVideoList().get(0).getVideoId());
    }

    @Test
    @DisplayName("Removing a user purges that user and their videos without affecting others")
    void removeUserPurgesUserAndOwnedVideosOnly() {
        DataServerCore core = new DataServerCore();
        InterfaceCommServerCallsDataServer server_interface = core.getInterfaceForCS();

        UserLight alice = new UserLight("Alice");
        UserLight bob = new UserLight("Bob");
        VideoLight alice_video = new VideoLight(alice, "Alice Clip", "Alice", Set.of("vlog"));
        VideoLight bob_video = new VideoLight(bob, "Bob Clip", "Bob", Set.of("demo"));

        server_interface.registerUserAndGetIndexStructure(alice, Set.of(alice_video));
        server_interface.registerUserAndGetIndexStructure(bob, Set.of(bob_video));

        server_interface.removeUser(alice.getUuid());

        Index index = core.getIndex();
        assertEquals(1, index.getUserList().size());
        assertEquals(bob.getUuid(), index.getUserList().get(0).getUuid());
        assertEquals(1, index.getVideoList().size());
        assertEquals(bob_video.getVideoId(), index.getVideoList().get(0).getVideoId());
    }

    @Test
    @DisplayName("Adding or updating a video avoids duplicates and removeVideo deletes it")
    void addOrUpdateAndRemoveVideoInIndex() {
        DataServerCore core = new DataServerCore();
        InterfaceCommServerCallsDataServer server_interface = core.getInterfaceForCS();

        UserLight alice = new UserLight("Alice");
        UUID video_id = UUID.randomUUID();
        VideoLight initial_video = new VideoLight(video_id, alice, "Initial Title", "Alice", Set.of("java"));
        VideoLight updated_video = new VideoLight(video_id, alice, "Updated Title", "Alice", Set.of("java"));

        server_interface.addOrUpdateVideo(initial_video);
        server_interface.addOrUpdateVideo(updated_video);

        assertEquals(1, core.getIndex().getVideoList().size());
        assertEquals("Updated Title", core.getIndex().getVideoList().get(0).getTitle());

        server_interface.removeVideo(video_id);
        assertTrue(core.getIndex().getVideoList().isEmpty());
    }

    @Test
    @DisplayName("Null inputs on server data methods are ignored safely")
    void nullInputsAreIgnoredSafely() {
        DataServerCore core = new DataServerCore();
        InterfaceCommServerCallsDataServer server_interface = core.getInterfaceForCS();

        assertDoesNotThrow(() -> {
            server_interface.removeUser(null);
            server_interface.removeVideo(null);
            server_interface.addOrUpdateVideo(null);
        });
        assertTrue(core.getIndex().getUserList().isEmpty());
        assertTrue(core.getIndex().getVideoList().isEmpty());
    }
}
