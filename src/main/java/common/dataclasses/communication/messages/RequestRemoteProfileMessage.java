package common.dataclasses.communication.messages;

import static java.lang.System.Logger.Level.ERROR;
import static java.lang.System.Logger.Level.INFO;
import java.util.HashSet;
import java.util.UUID;

import client.communication.CommClientController;
import common.dataclasses.UserFull;
import common.dataclasses.communication.ClientMessage;

/**
 * Message sent by the client of a user (who wants to see the profile of another user) to the client of that other user
 *
 * @author Agathe
 * @version 1.0
 */
public class RequestRemoteProfileMessage implements ClientMessage {

    private static final System.Logger logger = System.getLogger(RequestRemoteProfileMessage.class.getName());

    private final UUID requester_id;

    /**
     * @param requester_id the user who wants to see the profile, the answer is sent back to this user
     */
    public RequestRemoteProfileMessage(UUID requester_id) {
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
            controller.client_connections_manager.openConnectionToClient(requester_id);
            controller.client_connections_manager.sendToClient(requester_id, new SendRemoteProfileMessage(profile_to_show));
        } catch (RuntimeException ex) {
            logger.log(ERROR, "Could not send the profile to the requester", ex);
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
            UserFull profile = controller.interface_comm_data_client.getMyProfile();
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