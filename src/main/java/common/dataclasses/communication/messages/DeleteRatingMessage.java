package common.dataclasses.communication.messages;

import client.communication.CommClientController;
import common.dataclasses.Rating;
import common.dataclasses.communication.ClientMessage;
import static java.lang.System.Logger.Level.ERROR;

/**
 * Message sent by a client to the client of the owner of a video, to delete a rating on this video
 *
 * @author Agathe Rabasse
 * @version 1.0
 */
public class DeleteRatingMessage implements ClientMessage {
    private static final System.Logger logger = System.getLogger(DeleteRatingMessage.class.getName());

    private final Rating rating;

    /**
     * @param rating the rating to delete
     */
    public DeleteRatingMessage(Rating rating) {
        this.rating = rating;
    }

    /**
     * Handles the message on the owner's side
     *
     * @param controller the client controller
     */
    @Override
    public void handle(CommClientController controller) {
        try {
            controller.interface_comm_data_client.deleteRating(rating.getVideoId(), rating.getAuthor().getUuid());
        } catch (RuntimeException ex) {
            // nothing is sent back to the author for a deletion
            logger.log(ERROR, "Could not delete the rating", ex);
        }
    }
}
