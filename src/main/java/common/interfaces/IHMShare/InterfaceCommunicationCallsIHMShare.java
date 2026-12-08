package common.interfaces.IHMShare;

import java.util.UUID;

import common.dataclasses.VideoFull;

/**
 * Interface for Communication to call IHM-Share.
 *
 * @author IHM-Share 
 * @version 1.0
 */
public interface InterfaceCommunicationCallsIHMShare {

    /**
     * Return the parameters of the video
     *
     * @param videoDetails (VideoFull) data of the video to read
     */
    public void displayVideoDetails(VideoFull videoDetails);

    /**
    * Information that the download is done
    * @param videoPath (str)
    * @param videoId (UUID)
    */
   public void downloadDone(String videoPath, UUID videoId);


   /**    
     * Information that the download failed
     * @param error (String) error sent back by the owner
     * @param videoId (UUID) ID of the video for which the download failed
     */

   public void downloadFailed(String error, UUID videoId);

    /**
     * Information that the owner refused the download (access denied, error 403):
     * answer of the oldest download asked with askVideo that has not been answered yet
     *
     * @param error (String) error sent back by the owner
     */
    public void printError(String error);
}