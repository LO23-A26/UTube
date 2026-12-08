package common.dataclasses.communication.messages;

import client.communication.CommClientController;
import common.dataclasses.communication.ClientMessage;

/**
 * Message sent by the client of the owner of a video to the client of the person
 * who commented or rated it, when the owner could not save the comment or the rating
 *
 * @author Agathe Rabasse
 * @version 1.0
 */
public class ErrorMessage implements ClientMessage {
    private final String error;

    /**
     * @param error the description of the error, shown to the user
     */
    public ErrorMessage(String error) {
        this.error = error;
    }

    /**
     * Handles the message on the author's side
     *
     * @param controller the client controller
     */
    @Override
    public void handle(CommClientController controller) {
        controller.interface_comm_ihm_share.printError(error);
    }
}
