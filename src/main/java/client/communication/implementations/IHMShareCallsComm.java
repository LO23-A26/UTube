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
 * This class is responsible for handling communication calls related to the IHMShare interface
 *
 * @author Myriam, Eliott
 * @version 1.0
 */
public class IHMShareCallsComm implements InterfaceIHMShareCallsComm {

    private static final System.Logger logger = System.getLogger(IHMShareCallsComm.class.getName());

    private final CommClientController comm_client_controller;

    /**
     * @param comm_client_controller the client controller
     */
    public IHMShareCallsComm(CommClientController comm_client_controller) {
        this.comm_client_controller = comm_client_controller;
    }

    @Override
    public void addComment(Comment comment, UserLight owner) {
        ClientMessage message = new AddCommentMessage(comment);
        comm_client_controller.client_connections_manager.sendToClient(owner.getUuid(), message);
    }

    @Override
    public void editComment(Comment comment, UserLight owner) {
        ClientMessage message = new EditCommentMessage(comment);
        comm_client_controller.client_connections_manager.sendToClient(owner.getUuid(), message);
    }

    @Override
    public void deleteComment(Comment comment, UserLight owner) {
        ClientMessage message = new DeleteCommentMessage(comment);
        comm_client_controller.client_connections_manager.sendToClient(owner.getUuid(), message);
    }

    @Override
    public void addRating(Rating rating, UserLight owner) {
        ClientMessage message = new AddRatingMessage(rating);
        comm_client_controller.client_connections_manager.sendToClient(owner.getUuid(), message);
    }

    @Override
    public void editRating(Rating rating, UserLight owner) {
        ClientMessage message = new EditRatingMessage(rating);
        comm_client_controller.client_connections_manager.sendToClient(owner.getUuid(), message);
    }

    @Override
    public void deleteRating(Rating rating, UserLight owner) {
        ClientMessage message = new DeleteRatingMessage(rating);
        comm_client_controller.client_connections_manager.sendToClient(owner.getUuid(), message);
    }

    @Override
    public void askVideo(UUID video_id, UUID owner_id) {
        if (video_id == null || owner_id == null) {
            logger.log(ERROR, "Cannot download a video without its id or its owner");
            return;
        }
        comm_client_controller.requestVideoDownloadFromClient(video_id, owner_id);
    }
}
