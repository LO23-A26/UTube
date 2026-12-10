package common.dataclasses.communication.messages;

import client.communication.CommClientController;
import common.dataclasses.Comment;
import common.dataclasses.communication.ClientMessage;
import static java.lang.System.Logger.Level.ERROR;

/**
 * Message sent by a client to the client of the owner of a video, to delete a comment on this video
 *
 * @author Agathe Rabasse
 * @version 1.0
 */
public class DeleteCommentMessage implements ClientMessage {
    private static final System.Logger logger = System.getLogger(DeleteCommentMessage.class.getName());

    private final Comment comment;

    /**
     * @param comment the comment to delete
     */
    public DeleteCommentMessage(Comment comment) {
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
            controller.interface_comm_data_client.deleteComment(comment.getVideoId(), comment.getAuthor().getUuid());
        } catch (RuntimeException ex) {
            // nothing is sent back to the author for a deletion
            logger.log(ERROR, "Could not delete the comment", ex);
        }
    }
}
