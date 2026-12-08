package common.interfaces.comm;

import java.util.List;
import java.util.UUID;

import common.dataclasses.UserLight;
import common.dataclasses.VideoLight;

/**
 * Methods of the communication module called by the Data module, on the client side
 *
 * @author Agathe Rabasse, Elias
 * @version 1.0
 */
public interface InterfaceDataCallsComm {
    /**
     * Connects the client to the server
     *
     * @param ip_address the IP address of the server
     * @param port the port of the server
     * @param video_list the videos shared by the user
     * @param pseudo the pseudo of the user
     */
    void sendProfileInfo(String ip_address, int port, List<VideoLight> video_list, String pseudo);

    /**
     * Tells the server that the user shares a new video, so that the other clients are notified
     *
     * @param video_info the shared video
     */
    void sendNewVideo(VideoLight video_info);

    /**
     * Asks the client of the owner of a video for the details of this video (comments, ratings, etc)
     *
     * @param requester_profile the user who wants to see the details
     * @param owner_profile the owner of the video
     * @param video the UUID of the video
     */
    void giveDetailsRequest(UserLight requester_profile, UserLight owner_profile, UUID video);

    /**
     * Asks the client of another user for the complete profile of that user.
     *
     * @param owner_profile the user whose profile is requested
     */
    void requestFetchRemoteProfile(UserLight owner_profile);
}
