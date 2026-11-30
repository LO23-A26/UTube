package common.interfaces.comm;

import java.util.List;
import java.util.UUID;

import common.dataclasses.UserLight;
import common.dataclasses.VideoLight;

public interface InterfaceDataCallsComm {
    void sendProfileInfo(String ip_address, int port, List<VideoLight> video_list, String pseudo);

    void sendNewVideo(VideoLight video_info);

    void giveDetailsRequest(UserLight requester_profile, UserLight owner_profile, UUID video);

    /**
     * Asks the client of another user for the complete profile of that user.
     * @param owner_profile the user whose profile is requested
     */
    void requestFetchRemoteProfile(UserLight owner_profile);
}
