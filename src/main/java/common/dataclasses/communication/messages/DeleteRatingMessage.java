package common.dataclasses.communication.messages;

import client.communication.CommClientController;
import common.dataclasses.Rating;
import common.dataclasses.communication.ClientMessage;

public class DeleteRatingMessage implements ClientMessage {
    Rating rating;

    public DeleteRatingMessage(Rating raiting) {
        this.rating = raiting;
    }

    @Override
    public void handle(CommClientController controller) {
        try {
            controller.interface_comm_data_client.deleteRating(rating.getVideoId(), rating.getAuthor().getUuid());
        } catch (RuntimeException ex) {
            // nothing is sent back to the author for a deletion
            System.getLogger(DeleteRatingMessage.class.getName()).log(System.Logger.Level.ERROR, "Could not delete the rating", ex);
        }
    }
}
