package common.interfaces.comm;

import java.util.UUID;

import common.dataclasses.Comment;
import common.dataclasses.Rating;
import common.dataclasses.UserLight;

/**
 * Methods of the communication module called by the IHM Share module.
 *
 * @author Agathe Rabasse
 * @version 1.0
 */
public interface InterfaceIHMShareCallsComm {
    /**
     * Adds a comment to a video of another user, by sending it to the client of the owner.
     *
     * @param comment the comment to add
     * @param owner   the owner of the video
     */
    void addComment(Comment comment, UserLight owner);

    /**
     * Edits a comment on a video of another user, by sending it to the client of the owner.
     *
     * @param comment the edited comment
     * @param owner   the owner of the video
     */
    void editComment(Comment comment, UserLight owner);

    /**
     * Deletes a comment on a video of another user, by sending it to the client of the owner.
     *
     * @param comment the comment to delete
     * @param owner   the owner of the video
     */
    void deleteComment(Comment comment, UserLight owner);

    /**
     * Adds a rating to a video of another user, by sending it to the client of the owner.
     *
     * @param rating the rating to add
     * @param owner  the owner of the video
     */
    void addRating(Rating rating, UserLight owner);

    /**
     * Edits a rating on a video of another user, by sending it to the client of the owner.
     *
     * @param rating the edited rating
     * @param owner  the owner of the video
     */
    void editRating(Rating rating, UserLight owner);

    /**
     * Deletes a rating on a video of another user, by sending it to the client of the owner.
     *
     * @param rating the rating to delete
     * @param owner  the owner of the video
     */
    void deleteRating(Rating rating, UserLight owner);

    /**
     * Downloads a video of another user: asks the client of the owner to send it.
     * IHM Share is told when the download is done (downloadDone).
     *
     * @param video_id the UUID of the video to download
     * @param owner_id the UUID of the owner of the video
     */
    void askVideo(UUID video_id, UUID owner_id);
}
