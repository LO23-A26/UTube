package common.dataclasses.communication.messages;

import client.communication.CommClientController;
import common.dataclasses.communication.ClientMessage;

/**
 * Message sent by the client of the owner of a video to the client of the person
 * who commented or rated it, when the owner could not save the comment or the rating.
 */
public class ErrorMessage implements ClientMessage {
    private final String error;

    public ErrorMessage(String error) {
        this.error = error;
    }

    @Override
    public void handle(CommClientController controller) {
        controller.interface_comm_ihm_share.printError(error);
    }
}
