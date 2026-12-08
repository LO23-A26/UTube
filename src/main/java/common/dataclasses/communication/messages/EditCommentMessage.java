package common.dataclasses.communication.messages;

import client.communication.CommClientController;
import common.dataclasses.Comment;
import common.dataclasses.communication.ClientMessage;

public class EditCommentMessage implements  ClientMessage {
    Comment comment;

    public EditCommentMessage(Comment comment) {
        this.comment = comment;
    }

    @Override
    public void handle(CommClientController controller) {
        try {
            controller.interface_comm_data_client.editComment(comment);
        } catch (RuntimeException ex) {
            controller.client_connections_manager.sendToClient(comment.getAuthor().getUuid(), new ErrorMessage(ex.getMessage()));
        }
    }

    
}
