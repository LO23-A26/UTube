package client.data;

import common.dataclasses.UserLight;
import common.dataclasses.VideoLight;
import common.interfaces.IHMMain.InterfaceDataCallsIHMMain;
import common.interfaces.data.InterfaceIhmMainCallsDataClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Unit tests for search and local index updates in {@link DataClientCore}.
 *
 * @author Jean Van Gysel
 * @version 1.0
 */
class DataClientSearchTest {

    private DataClientCore buildPopulatedCore() {
        DataClientCore core = new DataClientCore();
        UserLight alice = new UserLight("Alice");
        UserLight bob = new UserLight("Bob_Éditeur");

        VideoLight summer_video = new VideoLight(alice, "Vidéo d'Été", "Jean Créateur", Set.of("Musique", "Vacances"));
        VideoLight course_video = new VideoLight(bob, "Tutoriel Java", "Professeur", Set.of("Éducation", "Code"));
        VideoLight untagged_video = new VideoLight(alice, "Archive Brute", "Caméra", null);

        core.getListVideo().addAll(List.of(summer_video, course_video, untagged_video));
        return core;
    }

    @Test
    @DisplayName("Search without filters returns all videos in local catalog")
    void searchWithNoFiltersReturnsAllVideos() {
        DataClientCore core = buildPopulatedCore();
        InterfaceIhmMainCallsDataClient ihm_interface = core.getImplInterfaceForICM();

        List<VideoLight> results = ihm_interface.searchSharedVideos(null, "  ", Set.of());

        assertEquals(3, results.size());
    }

    @Test
    @DisplayName("Title search ignores accents and letter case")
    void searchTitleIsAccentAndCaseInsensitive() {
        DataClientCore core = buildPopulatedCore();
        InterfaceIhmMainCallsDataClient ihm_interface = core.getImplInterfaceForICM();

        List<VideoLight> results = ihm_interface.searchSharedVideos("video d'ete", null, null);

        assertEquals(1, results.size());
        assertEquals("Vidéo d'Été", results.get(0).getTitle());
    }

    @Test
    @DisplayName("Creator search matches either creator metadata or owner pseudo")
    void searchCreatorMatchesCreatorFieldOrOwnerPseudo() {
        DataClientCore core = buildPopulatedCore();
        InterfaceIhmMainCallsDataClient ihm_interface = core.getImplInterfaceForICM();

        List<VideoLight> by_creator = ihm_interface.searchSharedVideos(null, "jean createur", null);
        List<VideoLight> by_owner_pseudo = ihm_interface.searchSharedVideos(null, "bob_editeur", null);

        assertEquals(1, by_creator.size());
        assertEquals("Vidéo d'Été", by_creator.get(0).getTitle());
        assertEquals(1, by_owner_pseudo.size());
        assertEquals("Tutoriel Java", by_owner_pseudo.get(0).getTitle());
    }

    @Test
    @DisplayName("Tag search uses OR within tags and AND across title, creator and tags")
    void searchTagsAndCombinedFilters() {
        DataClientCore core = buildPopulatedCore();
        InterfaceIhmMainCallsDataClient ihm_interface = core.getImplInterfaceForICM();

        List<VideoLight> tag_or_results = ihm_interface.searchSharedVideos(null, null, Set.of("education", "vacances"));
        assertEquals(2, tag_or_results.size());

        List<VideoLight> combined_results = ihm_interface.searchSharedVideos("tutoriel", "bob", Set.of("education"));
        assertEquals(1, combined_results.size());
        assertEquals("Tutoriel Java", combined_results.get(0).getTitle());

        List<VideoLight> unmatched_results = ihm_interface.searchSharedVideos("archive", null, Set.of("code"));
        assertTrue(unmatched_results.isEmpty());
    }

    @Test
    @DisplayName("Removing a remote user purges user and owned videos and refreshes IHM")
    void removeRemoteUserPurgesUserAndVideosAndNotifiesIhm() {
        DataClientCore core = new DataClientCore();
        InterfaceDataCallsIHMMain ihm_mock = mock(InterfaceDataCallsIHMMain.class);
        core.setInterfaceFromICM(ihm_mock);

        UserLight alice = new UserLight("Alice");
        UserLight bob = new UserLight("Bob");
        VideoLight alice_video = new VideoLight(alice, "Alice Video", "Alice", Set.of("a"));
        VideoLight bob_video = new VideoLight(bob, "Bob Video", "Bob", Set.of("b"));

        core.getConnectedUser().addAll(List.of(alice, bob));
        core.getListVideo().addAll(List.of(alice_video, bob_video));

        core.removeRemoteUserFromLocalIndex(bob.getUuid());

        assertEquals(1, core.getConnectedUser().size());
        assertEquals(alice.getUuid(), core.getConnectedUser().get(0).getUuid());
        assertEquals(1, core.getListVideo().size());
        assertEquals(alice_video.getVideoId(), core.getListVideo().get(0).getVideoId());
        verify(ihm_mock).refreshUserList(bob.getUuid());
    }
}
