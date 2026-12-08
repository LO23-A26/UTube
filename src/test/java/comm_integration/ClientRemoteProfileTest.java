package comm_integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import client.communication.CommClientController;
import common.dataclasses.AccessRight;
import common.dataclasses.ContactList;
import common.dataclasses.Index;
import common.dataclasses.UserFull;
import common.dataclasses.UserLight;
import common.dataclasses.VideoFormat;
import common.dataclasses.VideoFull;
import common.dataclasses.VideoLight;
import common.interfaces.IHMMain.InterfaceCommCallsIHMMain;
import common.interfaces.IHMShare.InterfaceCommunicationCallsIHMShare;
import common.interfaces.data.InterfaceCommClientCallsDataClient;
import common.interfaces.data.InterfaceCommServerCallsDataServer;
import server.communication.CommServerController;

/**
 * Bob wants to see the profile of Anna. The request goes directly from the client of Bob to the client of Anna.
 * Anna's Data gives her profile, and Bob's IHM Main displays what comes back.
 * Anna's profile holds private data (password, contact lists, uploaded videos).
 */
class ClientRemoteProfileTest {

    private static final String SERVER_IP = "127.0.0.1";
    private static final int TIMEOUT_MS = 5000;
    private static final int SERVER_START_MS = 200;

    private CommServerController server;
    private CommClientController annaClient;
    private CommClientController bobClient;

    private InterfaceCommCallsIHMMain bobIhmMainMock;

    private UserLight annaLight;
    private VideoLight annaVideo;

    @BeforeEach
    void setUp() throws IOException, InterruptedException {
        int port = findFreePort();

        UserFull annaFull = new UserFull("Anna", "secret-pwd", "Anne", "Martin", LocalDate.of(2000, 1, 2));
        UserFull bobFull = new UserFull("Bob", "pwd", "Bob", null, null);
        annaLight = annaFull.getSharedInfo();
        UserLight bobLight = bobFull.getSharedInfo();

        // Anna shares one video, and has private data that must stay on her computer
        annaVideo = new VideoLight(annaLight, "Anna - video 1", "Anna", Set.of("test", "comm"));
        annaFull.addSharedVideo(annaVideo);
        annaFull.addUploadedVideo(annaVideo.getVideoId(),
                new VideoFull(annaVideo, "/home/anna/private/video1.mp4", VideoFormat.mp4, new HashMap<>(), new HashMap<>()));
        annaFull.addContactList(AccessRight.all, new ContactList("friends", new HashSet<>(Set.of(bobLight))));

        // --- mocks des modules externes ---
        InterfaceCommServerCallsDataServer dataServerMock = mock(InterfaceCommServerCallsDataServer.class);
        InterfaceCommClientCallsDataClient annaDataMock = mock(InterfaceCommClientCallsDataClient.class);
        InterfaceCommClientCallsDataClient bobDataMock = mock(InterfaceCommClientCallsDataClient.class);
        bobIhmMainMock = mock(InterfaceCommCallsIHMMain.class);

        Index index = new Index(new ArrayList<>(List.of(annaLight, bobLight)), new ArrayList<>(List.of(annaVideo)));
        when(dataServerMock.registerUserAndGetIndexStructure(any(), any())).thenReturn(index);

        when(annaDataMock.getMyProfile()).thenReturn(annaFull);
        when(annaDataMock.askRequesterId()).thenReturn(annaLight.getUuid());
        when(bobDataMock.getMyProfile()).thenReturn(bobFull);
        when(bobDataMock.askRequesterId()).thenReturn(bobLight.getUuid());

        // --- serveur ---
        server = new CommServerController();
        server.setInterfaceCommServerCallsDataServer(dataServerMock);
        server.start(port);
        Thread.sleep(SERVER_START_MS); // the server opens its port in its own thread

        // --- clients ---
        annaClient = new CommClientController();
        annaClient.setInterfaceCommIHMShare(mock(InterfaceCommunicationCallsIHMShare.class));
        annaClient.setInterfaceCommDataClient(annaDataMock);

        bobClient = new CommClientController();
        bobClient.setInterfaceCommIHMShare(mock(InterfaceCommunicationCallsIHMShare.class));
        bobClient.setInterfaceCommIHMMain(bobIhmMainMock);
        bobClient.setInterfaceCommDataClient(bobDataMock);

        // Anna and Bob connect to the server, one after the other: each one learns where the other one listens
        annaClient.getDataCallsComm().sendProfileInfo(SERVER_IP, port, new ArrayList<>(List.of(annaVideo)), "Anna");
        verify(annaDataMock, timeout(TIMEOUT_MS)).saveFullIndex(any(), any());
        bobClient.getDataCallsComm().sendProfileInfo(SERVER_IP, port, new ArrayList<>(), "Bob");
        verify(bobDataMock, timeout(TIMEOUT_MS)).saveFullIndex(any(), any());
        verify(annaDataMock, timeout(TIMEOUT_MS)).saveNewUser(any(), any());
    }

    @AfterEach
    void tearDown() {
        if (annaClient != null && annaClient.server_connection != null) {
            annaClient.server_connection.disconnect();
        }
        if (bobClient != null && bobClient.server_connection != null) {
            bobClient.server_connection.disconnect();
        }
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void bobDemandeLeProfilDAnna_ilRecoitSesInfosPartagees_etPasSesDonneesPrivees() {
        bobClient.getDataCallsComm().requestFetchRemoteProfile(annaLight);

        ArgumentCaptor<UserFull> captor = ArgumentCaptor.forClass(UserFull.class);
        verify(bobIhmMainMock, timeout(TIMEOUT_MS)).displayRemoteProfile(captor.capture());
        UserFull received = captor.getValue();
        assertNotNull(received, "Bob should receive a profile");

        // what the other users may see (IHM Main uses the UUID to know whose profile it is)
        assertEquals(annaLight.getUuid(), received.getSharedInfo().getUuid());
        assertEquals("Anna", received.getSharedInfo().getPseudo());
        assertEquals("Anne", received.getFirstName());
        assertEquals("Martin", received.getLastName());
        assertEquals(LocalDate.of(2000, 1, 2), received.getBirthDate());
        assertEquals(1, received.getSharedVideos().size());
        assertEquals(annaVideo.getVideoId(), received.getSharedVideos().iterator().next().getVideoId());

        // what must stay private
        assertNull(received.getPassword());
        assertTrue(received.getUploadedVideos().isEmpty());
        assertTrue(received.getContactLists().isEmpty());
    }

    @Test
    void bobDemandeLeProfilDUnUtilisateurInconnu_ilRecoitUnProfilVide() {
        // Charlie has just left, but he can still be clicked in the list of IHM Main: Bob has no way to reach him
        bobClient.getDataCallsComm().requestFetchRemoteProfile(new UserLight("Charlie"));

        verify(bobIhmMainMock, timeout(TIMEOUT_MS)).displayRemoteProfile(null);
    }

    /** Asks the OS for a free port (port 0), then releases it so the server can use it. */
    private static int findFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}