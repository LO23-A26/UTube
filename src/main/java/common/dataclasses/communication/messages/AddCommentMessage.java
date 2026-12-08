package common.dataclasses.communication.messages;

import client.communication.CommClientController;
import common.dataclasses.Comment;
import common.dataclasses.communication.ClientMessage;

public class AddCommentMessage implements ClientMessage{
    Comment commentaire;

    public AddCommentMessage(Comment commentaire) {
        this.commentaire = commentaire;
    }

    @Override 
    public void handle(CommClientController controller) {
        try {
            controller.interface_comm_data_client.addComment(commentaire);
        } catch (RuntimeException ex) {
            controller.client_connections_manager.sendToClient(commentaire.getAuthor().getUuid(), new ErrorMessage(ex.getMessage()));
        }
    }
}
