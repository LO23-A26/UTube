package common.dataclasses.communication.messages;

import client.communication.CommClientController;
import common.dataclasses.Rating;
import common.dataclasses.communication.ClientMessage;

/**
 * Message sent by a client to the client of the owner of a video, to add a rating to this video
 *
 * @author Agathe Rabasse
 * @version 1.0
 */
public class AddRatingMessage implements ClientMessage {
    private final Rating rating;

    /**
     * @param rating the rating to add
     */
    public AddRatingMessage(Rating rating) {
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
            controller.interface_comm_data_client.addRating(rating);
        } catch (RuntimeException ex) {
            controller.client_connections_manager.sendToClient(rating.getAuthor().getUuid(), new ErrorMessage(ex.getMessage()));
        }
    }
}
