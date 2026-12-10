package common.dataclasses.communication.messages;

import client.communication.CommClientController;
import common.dataclasses.Rating;
import common.dataclasses.communication.ClientMessage;

/**
 * Message sent by a client to the client of the owner of a video, to edit a rating on this video
 *
 * @author Agathe Rabasse
 * @version 1.0
 */
public class EditRatingMessage implements ClientMessage {
    private final Rating rating;

    /**
     * @param rating the edited rating
     */
    public EditRatingMessage(Rating rating) {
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
            controller.interface_comm_data_client.editRating(rating);
        } catch (RuntimeException ex) {
            controller.client_connections_manager.sendToClient(rating.getAuthor().getUuid(), new ErrorMessage(ex.getMessage()));
        }
    } 
}
