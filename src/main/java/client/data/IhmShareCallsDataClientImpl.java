package client.data;

import common.dataclasses.UserFull;
import common.dataclasses.UserLight;
import common.dataclasses.VideoFull;
import common.dataclasses.VideoLight;
import common.interfaces.data.InterfaceIhmShareCallsDataClient;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.List;
import java.util.UUID;

import static java.lang.System.Logger.Level.INFO;

/**
 * Implementation of the IHM Share calls Dataclient interface.
 *
 * @author Florian Goutard
 * @version 1.0
 */
public class IhmShareCallsDataClientImpl implements InterfaceIhmShareCallsDataClient {

    private final DataClientCore data_client_core;

    public IhmShareCallsDataClientImpl(DataClientCore data_client_core) {
        this.data_client_core = data_client_core;
    }

    /**
     * Sends a request for the details of a video to its owner.
     *
     * @param video_id The UUID of the video.
     */
    @Override
    public void sendDetailsRequest(UUID video_id) {
        if (data_client_core.getUser() == null || data_client_core.getInterfaceFromComm() == null) {
            return;
        }
        UserLight owner_profile = findOwner(video_id);
        if (owner_profile == null) {
            DataClientCore.getLogger().log(INFO,"sendDetailsRequest - Unknown video.");
            return;
        }
        UserLight requester_profile = data_client_core.getUser().getSharedInfo();
        data_client_core.getInterfaceFromComm().giveDetailsRequest(requester_profile, owner_profile, video_id);
    }

    /**
     * Finds the owner of a video in the local catalog.
     *
     * @param video_id The UUID of the video.
     * @return The owner of the video, or null if the video is unknown.
     */
    private UserLight findOwner(UUID video_id) {
        List <VideoLight> videos = data_client_core.getListVideo();
        if (videos == null) {
            return null;
        }
        for (VideoLight video : videos) {
            if (video.getVideoId().equals(video_id)) {
                return video.getOwner();
            }
        }
        return null;
    }

    /**
     * Retrieves the current user's light profile.
     *
     * @return UserLight object.
     */
    @Override
    public UserLight getUser() {
        if (data_client_core.getUser() == null) {
            return null;
        }
        return data_client_core.getUser().getSharedInfo();
    }

    /**
     * Adds a new shared video with metadata from nothing
     *
     * @param file The file path of the video.
     * @param title The title of the video.
     * @param creator The name of the video's creator.
     * @param tags A set of tags for the video.
     */
    @Override
    public void addVideo(Path file, String title, String creator, Set<String> tags) {
        UUID video_id = data_client_core.addingNewVideo(file, title, creator, tags);
        data_client_core.shareVideo(video_id);
        if (data_client_core.getInterfaceFromICM() != null) {
            data_client_core.getInterfaceFromICM().refreshSharedVideos(data_client_core.getListVideo());
        }
    }

    /**
     * Shares a pre-existing video
     *
     * @param video_id UUID of the video
     */
    @Override
    public void shareVideo(UUID video_id){
        data_client_core.shareVideo(video_id);
        if (data_client_core.getInterfaceFromICM() != null) {
            data_client_core.getInterfaceFromICM().refreshSharedVideos(data_client_core.getListVideo());
        }
    }


    /**
     * Gets the full version of a video stored on this computer.
     * For now, only the videos uploaded by the user are stored locally.
     *
     * @param video The lightweight video object.
     * @return The local VideoFull, or null if the video is not stored on this computer.
     */
    @Override
    public VideoFull getVideo(VideoLight video) {
        if (video == null || data_client_core.getUser() == null) {
            return null;
        }
        Map<UUID, VideoFull> uploaded_videos = data_client_core.getUser().getUploadedVideos();
        if (uploaded_videos == null) {
            return null;
        }
        return uploaded_videos.get(video.getVideoId());
    }

    /**
     * Lists the videos downloaded from other users: the videos stored in uploaded_videos
     * whose owner is not the current user.
     *
     * @return the downloaded videos (empty list if there is none).
     */
    @Override
    public List<VideoLight> getDownloadedVideos() {
        List<VideoLight> downloaded = new ArrayList<>();
        UserFull user = data_client_core.getUser();
        if (user == null || user.getUploadedVideos() == null) {
            return downloaded;
        }
        for (VideoFull video : user.getUploadedVideos().values()) {
            if (isDownloaded(video, user)) {
                downloaded.add(video.getSharedInfo());
            }
        }
        return downloaded;
    }

    /**
     * A stored video is a downloaded one if its owner is not the current user.
     */
    private static boolean isDownloaded(VideoFull video, UserFull user) {
        if (video == null || video.getSharedInfo() == null || video.getSharedInfo().getOwner() == null
                || user.getSharedInfo() == null) {
            return false;
        }
        UUID owner_id = video.getSharedInfo().getOwner().getUuid();
        return owner_id != null && !owner_id.equals(user.getSharedInfo().getUuid());
    }

    /**
     * Deletes a comment from a video. Not implemented yet.
     *
     * @param video_id The UUID of the video.
     * @param author_uid The UUID of the author.
     */
    @Override
    public void deleteComment(UUID video_id, UUID author_uid) {
    }

    /**
     * Deletes a rating from a video. Not implemented yet.
     *
     * @param video_id The UUID of the video.
     * @param author_uid The UUID of the author.
     */
    @Override
    public void deleteRating(UUID video_id, UUID author_uid) {
    }

    /**
     * Gets the Data client core used by this implementation.
     *
     * @return The Data client core.
     */
    public DataClientCore getDataClientCore() {
        return data_client_core;
    }

}
