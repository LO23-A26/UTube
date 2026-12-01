package common.interfaces.IHMShare;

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
     * @param videoDetails (VideoFull) data of the video to read
     */
    public void displayVideoDetails(VideoFull videoDetails);

    /**
    * Information that the download is done
    * @param videoPath (str)
    */
   public void downloadDone(String videoPath);

    /**
     * Display an error sent back by the owner of a video, when adding or editing
     * a comment or a rating failed (sequences 5.2.6.1, 5.2.6.2, 5.2.6.4 and 5.2.6.5)
     *
     * @param error (String) message to display to the user
     */
    public void printError(String error);
}