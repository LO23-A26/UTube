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
            controller.interfaceCommDataClient.editComment(comment);
        } catch (RuntimeException ex) {
            controller.clientConnectionsManager.sendToClient(comment.getAuthor().getUuid(), new ErrorMessage(ex.getMessage()));
        }
    }

    
}
