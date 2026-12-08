package client.communication.implementations;

import java.util.UUID;

import client.communication.CommClientController;
import common.dataclasses.Comment;
import common.dataclasses.Rating;
import common.dataclasses.UserLight;
import common.dataclasses.communication.ClientMessage;
import common.dataclasses.communication.messages.AddCommentMessage;
import common.dataclasses.communication.messages.AddRatingMessage;
import common.dataclasses.communication.messages.DeleteCommentMessage;
import common.dataclasses.communication.messages.DeleteRatingMessage;
import common.dataclasses.communication.messages.EditCommentMessage;
import common.dataclasses.communication.messages.EditRatingMessage;
import common.interfaces.comm.InterfaceIHMShareCallsComm;
import static java.lang.System.Logger.Level.ERROR;

/**
 * Implementation of the InterfaceCommunicationCallsIHMShare interface.
 * This class is responsible for handling communication calls related to the IHMShare interface.
 */
public class IHMShareCallsComm implements InterfaceIHMShareCallsComm {

    private static final System.Logger logger = System.getLogger(IHMShareCallsComm.class.getName());

    private final CommClientController commClientController;

    // Constructor, takes in the comm client controller
    public IHMShareCallsComm(CommClientController commClientController) {
        this.commClientController = commClientController;
    }

    @Override
    public void addComment(Comment comment, UserLight owner) {
        ClientMessage message = new AddCommentMessage(comment);
        commClientController.client_connections_manager.sendToClient(owner.getUuid(), message);
    }

    @Override
    public void editComment(Comment comment, UserLight owner) {
        ClientMessage message = new EditCommentMessage(comment);
        commClientController.client_connections_manager.sendToClient(owner.getUuid(), message);
    }

    @Override
    public void deleteComment(Comment comment, UserLight owner) {
        ClientMessage message = new DeleteCommentMessage(comment);
        commClientController.client_connections_manager.sendToClient(owner.getUuid(), message);
    }

    @Override
    public void addRating(Rating rating, UserLight owner) {
        ClientMessage message = new AddRatingMessage(rating);
        commClientController.client_connections_manager.sendToClient(owner.getUuid(), message);
    }

    @Override
    public void editRating(Rating rating, UserLight owner) {
        ClientMessage message = new EditRatingMessage(rating);
        commClientController.client_connections_manager.sendToClient(owner.getUuid(), message);
    }

    @Override
    public void deleteRating(Rating rating, UserLight owner) {
        ClientMessage message = new DeleteRatingMessage(rating);
        commClientController.client_connections_manager.sendToClient(owner.getUuid(), message);
    }

    @Override
    public void askVideo(UUID videoId, UUID ownerId) {
        if (videoId == null || ownerId == null) {
            logger.log(ERROR, "Cannot download a video without its id or its owner");
            return;
        }
        commClientController.requestVideoDownloadFromClient(videoId, ownerId);
    }

    
}
