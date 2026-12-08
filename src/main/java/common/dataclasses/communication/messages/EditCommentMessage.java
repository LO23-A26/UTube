package common.dataclasses.communication.messages;

import client.communication.CommClientController;
import common.dataclasses.Comment;
import common.dataclasses.communication.ClientMessage;

/**
 * Message sent by a client to the client of the owner of a video, to edit a comment on this video
 *
 * @author Agathe Rabasse
 * @version 1.0
 */
public class EditCommentMessage implements ClientMessage {
    private final Comment comment;

    /**
     * @param comment the edited comment
     */
    public EditCommentMessage(Comment comment) {
        this.comment = comment;
    }

    /**
     * Handles the message on the owner's side
     *
     * @param controller the client controller
     */
    @Override
    public void handle(CommClientController controller) {
        try {
            controller.interface_comm_data_client.editComment(comment);
        } catch (RuntimeException ex) {
            controller.client_connections_manager.sendToClient(comment.getAuthor().getUuid(), new ErrorMessage(ex.getMessage()));
        }
    }

    
}
