package common.dataclasses.communication.messages;

import static java.lang.System.Logger.Level.ERROR;
import static java.lang.System.Logger.Level.INFO;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import client.communication.CommClientController;
import common.dataclasses.UserFull;
import common.dataclasses.VideoLight;
import common.dataclasses.communication.ClientMessage;

/**
 * Message sent by the client of a user (who wants to see the profile of another user) to the client of that other user
 */
public class FetchRemoteProfileMessage implements ClientMessage {

    private static final System.Logger logger = System.getLogger(FetchRemoteProfileMessage.class.getName());

    private final UUID requester_id;

    /**
     * @param requester_id the user who wants to see the profile, the answer is sent back to this user
     */
    public FetchRemoteProfileMessage(UUID requester_id) {
        this.requester_id = requester_id;
    }

    /**
     * Asks Data for the profile of the user, keeps only what the other users may see, and sends it to the requester.
     * @param controller the client controller
     */
    @Override
    public void handle(CommClientController controller) {
        logger.log(INFO, "The profile of this user is requested by the user {0}", requester_id);
        UserFull profile_to_show = getProfileToShow(controller);
        try {
            controller.clientConnectionsManager.openConnectionToClient(requester_id);
            controller.clientConnectionsManager.sendToClient(requester_id, new NotifyRemoteProfileMessage(profile_to_show));
        } catch (RuntimeException ex) {
            logger.log(ERROR, "Could not send the profile to the user " + requester_id, ex);
        }
    }

    /**
     * Gets from Data the profile of this user, reduced to what the other users may see.
     * A copy is created so that the password, the contact lists and the paths of the uploaded videos are not sent.
     *
     * @param controller the client controller
     * @return the copy to send, or null if Data could not give the profile
     */
    private UserFull getProfileToShow(CommClientController controller) {
        try {
            UserFull profile = controller.interfaceCommDataClient.getMyProfile();
            UserFull reduced = new UserFull(profile.getSharedInfo().getPseudo(), null,
                    profile.getFirstName(), profile.getLastName(), profile.getBirthDate());
            // the constructor gives a new UUID to the user: put back the real shared information
            reduced.setSharedInfo(profile.getSharedInfo());
            // copy of the set: an upload cannot change what is sent, and Data's own set is never touched
            reduced.setSharedVideos(new HashSet<>(profile.getSharedVideos()));
            return reduced;
        } catch (RuntimeException ex) {
            logger.log(ERROR, "Could not get the profile of this user from Data", ex);
            return null;
        }
    }
}