package common.interfaces.IHMShare;

import java.util.UUID;

import common.dataclasses.VideoFull;

/**
 * Interface for Communication to call IHM-Share.
 *
 * @author IHM-Share
 * @version 1.1
 */
public interface InterfaceCommunicationCallsIHMShare {

    /**
     * Return the parameters of the video
     *
     * @param video_details (VideoFull) data of the video to read
     */
    public void displayVideoDetails(VideoFull video_details);

    /**
    * Information that the download is done
    *  
    * @param video_id (UUID)
    * @param video_path (str)
    */
   public void downloadDone(UUID video_id,String video_path);

    /**
     * Information that the download is done (old version, without the video id):
     * answer of the oldest download asked with askVideo that has not been answered yet
     *
     * @param video_path (String) local path of the downloaded video
     * @deprecated kept until Communication uses {@link #downloadDone(UUID, String)}
     */
    @Deprecated
    public void downloadDone(String video_path);

    /**
     * Information that the download of a video failed
     *
     * @param video_id (UUID) id of the video
     * @param error    (String) error message, may be null
     */
    public void downloadFailed(UUID video_id, String error);


    /**
     * Information that the owner refused the download (access denied, error 403):
     * answer of the oldest download asked with askVideo that has not been answered yet
     *
     * @param error (String) error sent back by the owner
     */
    public void printError(String error);
}