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
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import client.communication.CommClientController;
import common.dataclasses.Comment;
import common.dataclasses.Index;
import common.dataclasses.UserFull;
import common.dataclasses.UserLight;
import common.dataclasses.VideoFormat;
import common.dataclasses.VideoFull;
import common.dataclasses.VideoLight;
import common.exceptions.AccessDeniedException;
import common.interfaces.IHMShare.InterfaceCommunicationCallsIHMShare;
import common.interfaces.data.InterfaceCommClientCallsDataClient;
import common.interfaces.data.InterfaceCommServerCallsDataServer;
import server.communication.CommServerController;

/**
 * Bob comments a video of Anna. The comment goes directly from the client of Bob to the client of Anna,
 * who owns the video, and Anna's Data stores it.
 * Anna can also comment her own video: her message does not go through the network,
 * her client gives it to her own Data.
 * When Bob asks again for the details of a video, he sees the comment of Anna as it is now.
 */
class ClientCommentTest {

    private static final String SERVER_IP = "127.0.0.1";
    private static final int TIMEOUT_MS = 5000;
    private static final int SERVER_START_MS = 200;
    private static final int NOTHING_EXPECTED_MS = 1000;

    private CommServerController server;
    private CommClientController annaClient;
    private CommClientController bobClient;

    private InterfaceCommClientCallsDataClient annaDataMock;
    private InterfaceCommunicationCallsIHMShare annaIhmShareMock;
    private InterfaceCommunicationCallsIHMShare bobIhmShareMock;

    private UserLight annaLight;
    private UserLight bobLight;
    private UUID videoId;
    private Comment comment;
    private Comment annaComment;
    private VideoFull annaVideoFull;

    @BeforeEach
    void setUp() throws IOException, InterruptedException, AccessDeniedException {
        int port = findFreePort();

        UserFull annaFull = new UserFull("Anna", "pwd", "Anna", null, null);
        UserFull bobFull = new UserFull("Bob", "pwd", "Bob", null, null);
        annaLight = annaFull.getSharedInfo();
        bobLight = bobFull.getSharedInfo();

        VideoLight annaVideo = new VideoLight(annaLight, "Anna - video 1", "Anna", Set.of("test", "comm"));
        videoId = annaVideo.getVideoId();
        annaVideoFull = new VideoFull(annaVideo, "anna.mp4", VideoFormat.mp4, new HashMap<>(), new HashMap<>());
        comment = new Comment(bobLight, videoId, LocalDate.now(), "Super video");
        annaComment = new Comment(annaLight, videoId, LocalDate.now(), "Merci pour vos retours");

        // --- mocks des modules externes ---
        InterfaceCommServerCallsDataServer dataServerMock = mock(InterfaceCommServerCallsDataServer.class);
        annaDataMock = mock(InterfaceCommClientCallsDataClient.class);
        annaIhmShareMock = mock(InterfaceCommunicationCallsIHMShare.class);
        InterfaceCommClientCallsDataClient bobDataMock = mock(InterfaceCommClientCallsDataClient.class);
        bobIhmShareMock = mock(InterfaceCommunicationCallsIHMShare.class);

        Index index = new Index(new ArrayList<>(List.of(annaLight, bobLight)), new ArrayList<>(List.of(annaVideo)));
        when(dataServerMock.registerUserAndGetIndexStructure(any(), any())).thenReturn(index);

        when(annaDataMock.getMyProfile()).thenReturn(annaFull);
        when(annaDataMock.askRequesterId()).thenReturn(annaLight.getUuid());
        when(annaDataMock.giveDetailsAccess(any(), any())).thenReturn(annaVideoFull);
        when(bobDataMock.getMyProfile()).thenReturn(bobFull);
        when(bobDataMock.askRequesterId()).thenReturn(bobLight.getUuid());

        // --- serveur ---
        server = new CommServerController();
        server.setInterfaceCommServerCallsDataServer(dataServerMock);
        server.start(port);
        Thread.sleep(SERVER_START_MS); // the server opens its port in its own thread

        // --- clients ---
        annaClient = new CommClientController();
        annaClient.setInterfaceCommIHMShare(annaIhmShareMock);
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
    void bobAjouteUnCommentaire_annaLeRecoit() {
        bobClient.getIhmShareCallsComm().addComment(comment, annaLight);

        ArgumentCaptor<Comment> captor = ArgumentCaptor.forClass(Comment.class);
        verify(annaDataMock, timeout(TIMEOUT_MS)).addComment(captor.capture());
        assertEquals(videoId, captor.getValue().getVideoId());
        assertEquals(bobLight.getUuid(), captor.getValue().getAuthor().getUuid());
        assertEquals("Super video", captor.getValue().getText());
    }

    @Test
    void bobModifieSonCommentaire_annaLeRecoit() {
        bobClient.getIhmShareCallsComm().editComment(comment, annaLight);

        ArgumentCaptor<Comment> captor = ArgumentCaptor.forClass(Comment.class);
        verify(annaDataMock, timeout(TIMEOUT_MS)).editComment(captor.capture());
        assertEquals(videoId, captor.getValue().getVideoId());
        assertEquals(bobLight.getUuid(), captor.getValue().getAuthor().getUuid());
        assertEquals("Super video", captor.getValue().getText());
    }

    @Test
    void bobSupprimeSonCommentaire_annaLeRecoit() {
        bobClient.getIhmShareCallsComm().deleteComment(comment, annaLight);

        verify(annaDataMock, timeout(TIMEOUT_MS)).deleteComment(videoId, bobLight.getUuid());
    }

    @Test
    void annaRefuseLAjout_bobRecoitLErreur() {
        doThrow(new RuntimeException("Impossible d'ajouter le commentaire")).when(annaDataMock).addComment(any());

        bobClient.getIhmShareCallsComm().addComment(comment, annaLight);

        verify(bobIhmShareMock, timeout(TIMEOUT_MS)).printError("Impossible d'ajouter le commentaire");
    }

    @Test
    void annaRefuseLaModification_bobRecoitLErreur_etLaConnexionResteOuverte() {
        doThrow(new RuntimeException("Commentaire introuvable")).when(annaDataMock).editComment(any());

        bobClient.getIhmShareCallsComm().editComment(comment, annaLight);
        verify(bobIhmShareMock, timeout(TIMEOUT_MS)).printError("Commentaire introuvable");

        // the next comment of Bob still arrives
        bobClient.getIhmShareCallsComm().addComment(comment, annaLight);
        verify(annaDataMock, timeout(TIMEOUT_MS)).addComment(any());
    }

    @Test
    void annaRefuseLaSuppression_bobNeRecoitRien_etLaConnexionResteOuverte() {
        doThrow(new RuntimeException("Commentaire introuvable")).when(annaDataMock).deleteComment(any(), any());

        bobClient.getIhmShareCallsComm().deleteComment(comment, annaLight);
        verify(annaDataMock, timeout(TIMEOUT_MS)).deleteComment(videoId, bobLight.getUuid());

        // nothing is sent back to the author for a deletion
        verify(bobIhmShareMock, after(NOTHING_EXPECTED_MS).never()).printError(any());

        // the next comment of Bob still arrives
        bobClient.getIhmShareCallsComm().addComment(comment, annaLight);
        verify(annaDataMock, timeout(TIMEOUT_MS)).addComment(any());
    }

    // --- Anna comments her own video: the owner and the author are the same person ---

    @Test
    void annaAjouteUnCommentaireSurSaVideo_sesDonneesLeRecoivent() {
        annaClient.getIhmShareCallsComm().addComment(annaComment, annaLight);

        ArgumentCaptor<Comment> captor = ArgumentCaptor.forClass(Comment.class);
        verify(annaDataMock, timeout(TIMEOUT_MS)).addComment(captor.capture());
        assertEquals(videoId, captor.getValue().getVideoId());
        assertEquals(annaLight.getUuid(), captor.getValue().getAuthor().getUuid());
        assertEquals("Merci pour vos retours", captor.getValue().getText());
    }

    @Test
    void annaModifieSonCommentaireSurSaVideo_sesDonneesLeRecoivent() {
        annaClient.getIhmShareCallsComm().editComment(annaComment, annaLight);

        ArgumentCaptor<Comment> captor = ArgumentCaptor.forClass(Comment.class);
        verify(annaDataMock, timeout(TIMEOUT_MS)).editComment(captor.capture());
        assertEquals(videoId, captor.getValue().getVideoId());
        assertEquals(annaLight.getUuid(), captor.getValue().getAuthor().getUuid());
        assertEquals("Merci pour vos retours", captor.getValue().getText());
    }

    @Test
    void annaSupprimeSonCommentaireSurSaVideo_sesDonneesLeRecoivent() {
        annaClient.getIhmShareCallsComm().deleteComment(annaComment, annaLight);

        verify(annaDataMock, timeout(TIMEOUT_MS)).deleteComment(videoId, annaLight.getUuid());
    }

    @Test
    void annaAjouteUnCommentaireSurSaVideo_sesDonneesRefusent_elleRecoitLErreur() {
        doThrow(new RuntimeException("Impossible d'ajouter le commentaire")).when(annaDataMock).addComment(any());

        annaClient.getIhmShareCallsComm().addComment(annaComment, annaLight);

        verify(annaIhmShareMock, timeout(TIMEOUT_MS)).printError("Impossible d'ajouter le commentaire");
    }

    @Test
    void annaModifieSonCommentaireSurSaVideo_bobLeVoitEnRedemandantLesDetails() {
        annaVideoFull.addComment(annaComment);
        bobClient.getDataCallsComm().giveDetailsRequest(bobLight, annaLight, videoId);
        verify(bobIhmShareMock, timeout(TIMEOUT_MS)).displayVideoDetails(any());

        // Anna edits her comment after Bob has already seen it
        Comment editedComment = new Comment(annaLight, videoId, LocalDate.now(), "Merci a tous");
        annaVideoFull.editComment(editedComment);
        bobClient.getDataCallsComm().giveDetailsRequest(bobLight, annaLight, videoId);

        ArgumentCaptor<VideoFull> captor = ArgumentCaptor.forClass(VideoFull.class);
        verify(bobIhmShareMock, timeout(TIMEOUT_MS).times(2)).displayVideoDetails(captor.capture());
        assertEquals(editedComment.getText(), captor.getValue().getComments().get(annaLight.getUuid()).getText());
    }

    @Test
    void annaAjouteUnCommentaireSurSaVideo_bobLeVoitEnRedemandantLesDetails() {
        bobClient.getDataCallsComm().giveDetailsRequest(bobLight, annaLight, videoId);
        verify(bobIhmShareMock, timeout(TIMEOUT_MS)).displayVideoDetails(any());

        // Anna comments her video after Bob has already seen it
        annaVideoFull.addComment(annaComment);
        bobClient.getDataCallsComm().giveDetailsRequest(bobLight, annaLight, videoId);

        ArgumentCaptor<VideoFull> captor = ArgumentCaptor.forClass(VideoFull.class);
        verify(bobIhmShareMock, timeout(TIMEOUT_MS).times(2)).displayVideoDetails(captor.capture());
        assertEquals(1, captor.getValue().getComments().size());
    }

    private static int findFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}