package comm_integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import client.communication.CommClientController;
import common.dataclasses.Index;
import common.dataclasses.UserFull;
import common.dataclasses.UserLight;
import common.dataclasses.Rating;
import common.dataclasses.VideoLight;
import common.interfaces.IHMShare.InterfaceCommunicationCallsIHMShare;
import common.interfaces.data.InterfaceCommClientCallsDataClient;
import common.interfaces.data.InterfaceCommServerCallsDataServer;
import server.communication.CommServerController;

/**
 * Bob rates a video of Anna. The rating goes directly from the client of Bob to the client of Anna,
 * who owns the video, and Anna's Data stores it.
 * Anna can also rate her own video, her client gives it to her own Data.
 */
class ClientRatingTest {

    private static final String SERVER_IP = "127.0.0.1";
    private static final int TIMEOUT_MS = 5000;
    private static final int SERVER_START_MS = 200;
    private static final int NOTHING_EXPECTED_MS = 1000;

    private CommServerController server;
    private CommClientController annaClient;
    private CommClientController bobClient;

    private InterfaceCommClientCallsDataClient annaDataMock;
    private InterfaceCommunicationCallsIHMShare bobIhmShareMock;

    private UserLight annaLight;
    private UserLight bobLight;
    private UUID videoId;
    private Rating rating;
    private Rating annaRating;

    @BeforeEach
    void setUp() throws IOException, InterruptedException {
        int port = findFreePort();

        UserFull annaFull = new UserFull("Anna", "pwd", "Anna", null, null);
        UserFull bobFull = new UserFull("Bob", "pwd", "Bob", null, null);
        annaLight = annaFull.getSharedInfo();
        bobLight = bobFull.getSharedInfo();

        VideoLight annaVideo = new VideoLight(annaLight, "Anna - video 1", "Anna", Set.of("test", "comm"));
        videoId = annaVideo.getVideoId();
        rating = new Rating(bobLight, videoId, LocalDate.now(), 4);
        annaRating = new Rating(annaLight, videoId, LocalDate.now(), 5);

        // --- mocks des modules externes ---
        InterfaceCommServerCallsDataServer dataServerMock = mock(InterfaceCommServerCallsDataServer.class);
        annaDataMock = mock(InterfaceCommClientCallsDataClient.class);
        InterfaceCommClientCallsDataClient bobDataMock = mock(InterfaceCommClientCallsDataClient.class);
        bobIhmShareMock = mock(InterfaceCommunicationCallsIHMShare.class);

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
        bobClient.setInterfaceCommIHMShare(bobIhmShareMock);
        bobClient.setInterfaceCommDataClient(bobDataMock);

        // Anna and Bob connect to the server, one after the other: each one learns where the other one listens
        annaClient.getDataCallsComm().sendProfileInfo(SERVER_IP, port, new ArrayList<>(List.of(annaVideo)), "Anna");
        verify(annaDataMock, timeout(TIMEOUT_MS)).saveFullIndex(any(), any());
        bobClient.getDataCallsComm().sendProfileInfo(SERVER_IP, port, new ArrayList<>(), "Bob");
        verify(bobDataMock, timeout(TIMEOUT_MS)).saveFullIndex(any(), any());
        verify(annaDataMock, timeout(TIMEOUT_MS)).saveNewUser(any(), any());

        // like in the app, Bob opens the connection to the owner when he asks for the details of the video
        bobClient.client_connections_manager.openConnectionToClient(annaLight.getUuid());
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
    void bobAjouteUneNote_annaLaRecoit() {
        bobClient.getIhmShareCallsComm().addRating(rating, annaLight);

        ArgumentCaptor<Rating> captor = ArgumentCaptor.forClass(Rating.class);
        verify(annaDataMock, timeout(TIMEOUT_MS)).addRating(captor.capture());
        assertEquals(videoId, captor.getValue().getVideoId());
        assertEquals(bobLight.getUuid(), captor.getValue().getAuthor().getUuid());
        assertEquals(4, captor.getValue().getValue());
    }

    @Test
    void bobModifieSaNote_annaLaRecoit() {
        bobClient.getIhmShareCallsComm().editRating(rating, annaLight);

        ArgumentCaptor<Rating> captor = ArgumentCaptor.forClass(Rating.class);
        verify(annaDataMock, timeout(TIMEOUT_MS)).editRating(captor.capture());
        assertEquals(videoId, captor.getValue().getVideoId());
        assertEquals(bobLight.getUuid(), captor.getValue().getAuthor().getUuid());
        assertEquals(4, captor.getValue().getValue());
    }

    @Test
    void bobSupprimeSaNote_annaLaRecoit() {
        bobClient.getIhmShareCallsComm().deleteRating(rating, annaLight);

        verify(annaDataMock, timeout(TIMEOUT_MS)).deleteRating(videoId, bobLight.getUuid());
    }

    @Test
    void annaRefuseLAjout_bobRecoitLErreur() {
        doThrow(new RuntimeException("Impossible d'ajouter la note")).when(annaDataMock).addRating(any());

        bobClient.getIhmShareCallsComm().addRating(rating, annaLight);

        verify(bobIhmShareMock, timeout(TIMEOUT_MS)).printError("Impossible d'ajouter la note");
    }

    @Test
    void annaRefuseLaModification_bobRecoitLErreur_etLaConnexionResteOuverte() {
        doThrow(new RuntimeException("Note introuvable")).when(annaDataMock).editRating(any());

        bobClient.getIhmShareCallsComm().editRating(rating, annaLight);
        verify(bobIhmShareMock, timeout(TIMEOUT_MS)).printError("Note introuvable");

        // the next rating of Bob still arrives
        bobClient.getIhmShareCallsComm().addRating(rating, annaLight);
        verify(annaDataMock, timeout(TIMEOUT_MS)).addRating(any());
    }

    @Test
    void annaRefuseLaSuppression_bobNeRecoitRien_etLaConnexionResteOuverte() {
        doThrow(new RuntimeException("Note introuvable")).when(annaDataMock).deleteRating(any(), any());

        bobClient.getIhmShareCallsComm().deleteRating(rating, annaLight);
        verify(annaDataMock, timeout(TIMEOUT_MS)).deleteRating(videoId, bobLight.getUuid());

        // nothing is sent back to the author for a deletion
        verify(bobIhmShareMock, after(NOTHING_EXPECTED_MS).never()).printError(any());

        // the next rating of Bob still arrives
        bobClient.getIhmShareCallsComm().addRating(rating, annaLight);
        verify(annaDataMock, timeout(TIMEOUT_MS)).addRating(any());
    }

    @Test
    void annaAjouteUneNoteSurSaVideo_sesDonneesLaRecoivent() {
        annaClient.getIhmShareCallsComm().addRating(annaRating, annaLight);

        ArgumentCaptor<Rating> captor = ArgumentCaptor.forClass(Rating.class);
        verify(annaDataMock, timeout(TIMEOUT_MS)).addRating(captor.capture());
        assertEquals(videoId, captor.getValue().getVideoId());
        assertEquals(annaLight.getUuid(), captor.getValue().getAuthor().getUuid());
        assertEquals(5, captor.getValue().getValue());
    }

    private static int findFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}