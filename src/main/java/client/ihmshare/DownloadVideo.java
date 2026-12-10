package client.ihmshare;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import common.dataclasses.VideoFull;
import common.dataclasses.VideoLight;
import common.interfaces.comm.InterfaceIHMShareCallsComm;
import javafx.scene.control.Alert;

/**
 * Manager of the downloads of IHM-Share (sequence "Télécharger vidéo").
 * <p>
 * Keeps the downloads asked to Communication and not answered yet, and the videos
 * already downloaded during the session (displayed in "Mes téléchargements", screen 07).
 * Must only be used from the JavaFX thread.
 * <p>
 * {@code InterfaceCommunicationCallsIHMShare.downloadDone} only gives the local path of the
 * file, and {@code errorAccess} only the error, not the video: the answers are matched with
 * the requests in the order of the requests.
 *
 * @author IHM-Share
 * @version 1.0
 */
public class DownloadVideo {

    /** Result of a download request. */
    public enum Request {
        /** Request sent to Communication, the answer will arrive in {@link #downloadDone}. */
        SENT,
        /** A download of this video is already in progress. */
        ALREADY_PENDING,
        /** Communication is not plugged or the owner of the video is unknown. */
        UNAVAILABLE
    }

    private final IHMShareCore core;
    /** Videos asked to Communication, by video id. */
    private final Map<UUID, VideoLight> pending = new LinkedHashMap<>();
    /** Videos downloaded during the session, by video id, in the order of the downloads. */
    private final Map<UUID, VideoFull> downloaded = new LinkedHashMap<>();

    /**
     * Class constructor. Keep a pointer to IHMShareCore object
     *
     * @param core (IHMShareCore) pointer to the parent object
     */
    public DownloadVideo(IHMShareCore core) {
        this.core = core;
    }

    /**
     * Ask Communication to download a video from its owner
     *
     * @param video (VideoLight) video to download
     * @return (Request) result of the request
     */
    public Request download(VideoLight video) {
        InterfaceIHMShareCallsComm comm = core.getInterfaceFromCommunication();
        if (video == null || comm == null || video.getOwner() == null) {
            return Request.UNAVAILABLE;
        }
        if (isPending(video.getVideoId())) {
            return Request.ALREADY_PENDING;
        }
        pending.put(video.getVideoId(), video);
        try {
            comm.askVideo(video.getVideoId(), video.getOwner().getUuid());
        } catch (RuntimeException e) {
            pending.remove(video.getVideoId());
            return Request.UNAVAILABLE;
        }
        return Request.SENT;
    }

    /**
     * @deprecated no video id given: matches the oldest pending download.
     *             Use {@link #downloadDone(UUID, String)}.
     */
    @Deprecated
    public void downloadDone(String video_path) {
        Iterator<UUID> oldest = pending.keySet().iterator(); // LinkedHashMap: insertion order
        if (oldest.hasNext()) {
            downloadDone(oldest.next(), video_path);
        }
    }

    /**
     * Answer of Communication: the oldest pending download is done. The video is added to
     * "Mes téléchargements" and the opened screens are refreshed
     *
     * @param video_path (String) local path of the downloaded video
     * @param video_id (UUID) local path of the downloaded video
     */
    public void downloadDone(UUID video_id, String video_path) {
        VideoLight video = pending.remove(video_id);
        if (video == null) {
            return; // no request in progress: unexpected answer
        }
        VideoFull video_full = downloaded.get(video_id);
        if (video_full == null) {
            video_full = new VideoFull(video, video_path, null, new HashMap<>(), new HashMap<>());
            downloaded.put(video_id, video_full);
        } else {
            video_full.setFilePath(video_path);
        }

        DisplayVideoController display = core.getControllerDisplayVideo();
        if (display != null) {
            display.downloadDone(video_id, video_path);
        }
        DownloadsController downloads = core.getControllerDownloads();
        if (downloads != null) {
            downloads.refreshView();
        }
    }

    /**
     * Answer of Communication: the owner refused the pending download (error 403).
     * The request is dropped and the user is informed
     *
     * @param video_id (UUID) id of the refused video
     * @param error (String) error message sent back by the owner
     */
    public void downloadFailed(UUID video_id, String error) {
        VideoLight video = pending.remove(video_id);
        if (video == null) {
            return; // no request in progress: unexpected answer
        }
        DisplayVideoController display = core.getControllerDisplayVideo();
        if (display != null) {
            display.refreshView(); // the "Télécharger" button is enabled again
        }
        Alert alert = new Alert(Alert.AlertType.ERROR,
                    "Le téléchargement de « " + video.getTitle() + " » a échoué : " + error);
        alert.setHeaderText("Téléchargement refusé");
        alert.show();
    }

    /**
     * @param video_id (UUID) id of the video
     * @return (boolean) true if a download of this video is in progress
     */
    public boolean isPending(UUID video_id) {
        return pending.containsKey(video_id);
    }

    /**
     * @param video_id (UUID) id of the video
     * @return (VideoFull) the downloaded video, null if it was not downloaded during the session
     */
    public VideoFull getDownloaded(UUID video_id) {
        return downloaded.get(video_id);
    }

    /**
     * @return (List of VideoLight) videos downloaded during the session, in the order of the downloads
     */
    public List<VideoLight> getDownloadedVideos() {
        List<VideoLight> videos = new ArrayList<>();
        for (VideoFull video : downloaded.values()) {
            videos.add(video.getSharedInfo());
        }
        return videos;
    }

    /**
     * Remove a video from "Mes téléchargements"
     *
     * @param video_id (UUID) id of the video
     * @return (VideoFull) the removed video, null if it was not downloaded
     */
    public VideoFull removeDownloaded(UUID video_id) {
        return downloaded.remove(video_id);
    }
}
