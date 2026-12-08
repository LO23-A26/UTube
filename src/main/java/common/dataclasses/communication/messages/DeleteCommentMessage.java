package common.dataclasses.communication.messages;

import client.communication.CommClientController;
import common.dataclasses.Comment;
import common.dataclasses.communication.ClientMessage;

public class DeleteCommentMessage implements ClientMessage {
   Comment comment;

   public DeleteCommentMessage(Comment comment) {
    this.comment = comment;
   } 

    @Override
    public void handle(CommClientController controller) {
        try {
            controller.interface_comm_data_client.deleteComment(comment.getVideoId(), comment.getAuthor().getUuid());
        } catch (RuntimeException ex) {
            // nothing is sent back to the author for a deletion
            System.getLogger(DeleteCommentMessage.class.getName()).log(System.Logger.Level.ERROR, "Could not delete the comment", ex);
        }
    }
}
