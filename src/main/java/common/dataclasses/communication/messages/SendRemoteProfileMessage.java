package common.dataclasses.communication.messages;

import static java.lang.System.Logger.Level.ERROR;

import client.communication.CommClientController;
import common.dataclasses.UserFull;
import common.dataclasses.communication.ClientMessage;

/**
 * Message sent by the client of the owner of a profile to the client of the user who asked for it
 *
 * @author Agathe
 * @version 1.0
 * */
public class SendRemoteProfileMessage implements ClientMessage {

    private static final System.Logger logger = System.getLogger(SendRemoteProfileMessage.class.getName());

    private final UserFull profile;

    /**
     * @param profile the profile of the owner, or null if the owner could not give it
     */
    public SendRemoteProfileMessage(UserFull profile) {
        this.profile = profile;
    }

    /**
     * Handles the answer on the requester's side: gives the profile to IHM Main, which displays it.
     * @param controller the client controller
     */
    @Override
    public void handle(CommClientController controller) {
        try {
            controller.interface_comm_ihm_main.displayRemoteProfile(profile);
        } catch (RuntimeException ex) {
            logger.log(ERROR, "IHM Main could not display the remote profile", ex);
        }
    }
}
