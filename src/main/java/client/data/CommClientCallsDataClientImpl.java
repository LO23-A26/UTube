package client.data;

import common.dataclasses.UserLight;
import common.dataclasses.UserFull;
import common.dataclasses.VideoLight;
import common.dataclasses.VideoFull;
import common.dataclasses.Comment;
import common.dataclasses.Rating;
import common.exceptions.AccessDeniedException;
import common.interfaces.data.InterfaceCommClientCallsDataClient;
import common.dataclasses.VideoFormat;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static java.lang.System.Logger.Level.ERROR;

/**
 * Implementation of the Comm Client calls Dataclient interface
 *
 * @author Eloïse Bonnet
 * @version 1.0
 */
public class CommClientCallsDataClientImpl implements InterfaceCommClientCallsDataClient {

    private final DataClientCore data_client_core;

    public CommClientCallsDataClientImpl(DataClientCore data_client_core) { this.data_client_core = data_client_core; }

    /**
     * Gives details access for a specific video to a requester.
     *
     * @param requester_profile The profile of the user requesting access.
     * @param video_id The UUID of the video.
     * @return The full video with its metadata, ratings and comments.
     * @throws AccessDeniedException If the requester is not allowed or the video is unknown.
     */
    public VideoFull giveDetailsAccess(UserLight requester_profile, UUID video_id) throws AccessDeniedException {
        if (!checkAccess(requester_profile)) {
            throw new AccessDeniedException("Access denied to video " + video_id);
        }
        Map<UUID, VideoFull> uploaded_videos = data_client_core.getUser().getUploadedVideos();
        if (uploaded_videos == null || !uploaded_videos.containsKey(video_id)  || !data_client_core.getUser().isShared(video_id)) {
            throw new AccessDeniedException("Unknown or not shared video " + video_id);
        }
        return uploaded_videos.get(video_id);
    }

    /**
     * Checks whether a user may access a video. Everybody is allowed in V2.
     *
     * @param requester_profile The profile of the user requesting access.
     * @return true if the access is authorized.
     */
    private boolean checkAccess(UserLight requester_profile) {
        return true;
    }

    /**
     * Adds a comment to a video.
     *
     * @param comment The comment object to be added.
     */
    public void addComment(Comment comment){
        VideoFull video_full = data_client_core.getSharedVideoById(comment.getVideoId());
        if(video_full != null){
            video_full.addComment(comment);
            data_client_core.getProfileSaver().saveProfile(data_client_core.getUser());
        }else{
            throw new AddCommentFailed("Can't find the video");
        }
    }

    /**
     * Edits an existing comment.
     *
     * @param comment The comment object containing updated data.
     */
    public void editComment(Comment comment){
        VideoFull video_full = data_client_core.getSharedVideoById(comment.getVideoId());
        if(video_full != null){
            Comment old_comment = video_full.editComment(comment);
            if(old_comment == null){
                throw new EditCommentFailed("Can't find the comment");
            }
            data_client_core.getProfileSaver().saveProfile(data_client_core.getUser());
        }else{
            throw new EditCommentFailed("Can't find the video");
        }
    }

    /**
     * Adds a rating to a video.
     *
     * @param rating The rating object to be added.
     */
    public void addRating(Rating rating){
        VideoFull video_full = data_client_core.getSharedVideoById(rating.getVideoId());
        if(video_full != null){
            video_full.addRating(rating);
            data_client_core.getProfileSaver().saveProfile(data_client_core.getUser());
        }else{
            throw new AddRatingFailed("Can't find the video");
        }
    }

    /**
     * Edits an existing rating.
     *
     * @param rating The rating object containing updated data.
     */
    public void editRating(Rating rating){
        VideoFull video_full = data_client_core.getSharedVideoById(rating.getVideoId());
        if(video_full != null){
            Rating old_rating = video_full.editRating(rating);
            if(old_rating == null){
                throw new EditRatingFailed("Can't find the comment");
            }
            data_client_core.getProfileSaver().saveProfile(data_client_core.getUser());
        }else{
            throw new EditRatingFailed("Can't find the video");
        }
    }

    /**
     * Deletes a comment from a video based on video ID and author ID.
     *
     * @param video_id The UUID of the video.
     * @param author_uid The UUID of the comment's author.
     */
    public void deleteComment(UUID video_id, UUID author_uid){
        VideoFull video_full = data_client_core.getSharedVideoById(video_id);
        if(video_full != null){
            Comment comment = video_full.deleteComment(author_uid);
            if(comment == null){
                throw new DelCommentFailed("Can't find the comment");
            }
            data_client_core.getProfileSaver().saveProfile(data_client_core.getUser());
        }else{
            throw new DelCommentFailed("Can't find the video");
        }
    }

    /**
     * Deletes a rating from a video.
     *
     * @param video_id The UUID of the video.
     * @param author_uid The UUID of the rating's author.
     */
    public void deleteRating(UUID video_id, UUID author_uid){
        VideoFull video_full = data_client_core.getSharedVideoById(video_id);
        if(video_full != null){
            Rating rating = video_full.deleteRating(author_uid);
            if(rating == null){
                throw new DelRatingFailed("Can't find the rating");
            }
            data_client_core.getProfileSaver().saveProfile(data_client_core.getUser());
        }else{
            throw new DelRatingFailed("Can't find the video");
        }
    }

    /**
     * Marks a video as shared.
     *
     * @param video_info The lightweight video information object.
     */
    public void markAsShared(VideoLight video_info){}

    /**
     * Adds a remote video to the system.
     *
     * @param video_info The lightweight video information object.
     */
    public void addRemoteVideo(VideoLight video_info){
        if (data_client_core != null) {
            data_client_core.addRemoteVideoToLocalIndex(video_info);
        }
    }

    /**
     * Removes a video from a user's collection.
     *
     * @param video_id The UUID of the video to remove.
     */
    public void removeVideoFromUser(UUID video_id){
        if (video_id != null && this.data_client_core != null){
            this.data_client_core.removeRemoteVideoFromLocalIndex(video_id);
        }
    }

    /**
     * Asks for the requester's ID.
     *
     * @return UUID representing the requester.
     */
    public UUID askRequesterId(){
        if (data_client_core == null) {
            DataClientCore.getLogger().log(ERROR,"askRequesterId : DataClientCore non branché");
            return null;
        }
        return data_client_core.getCurrentUserId();
    }

    /**
     * Requests a video's data.
     *
     * @param video_id The UUID of the video.
     * @param requester_id The UUID of the user requesting the video.
     * @return Byte array containing serialized video object and mp4
     * Byte array look like : mp4 bytes + arbitrary separator of 1000 bytes of value -128 + video object bytes
     */
    public byte[] askVideo(UUID video_id, UUID requester_id){

        // Recover the video object thanks to video_id
        VideoFull v;
        try {
            v = data_client_core.getSharedVideoById(video_id);
        }
        catch (Exception e){
            throw new RuntimeException(e);
        }
        if (v == null) {
            throw new IllegalArgumentException("askVideo : unknown or not shared video " + video_id);
        }

        // Check is path format is supported
        if (!VideoFormat.isSupported(Path.of(v.getFilePath()))){
            throw new RuntimeException("Error : the path of the video is not supported.");
        }

        // Serialization of mp4 and video object
        // 1) Serialization of mp4
        File file = new File(v.getFilePath());
        byte[] mp4_bytes;
        try {
            mp4_bytes = Files.readAllBytes(file.toPath());
        }
        catch (IOException e){
            throw new RuntimeException(e);
        }

        // 2) Serialization of video object
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] video_object_bytes;
        ObjectOutputStream out;
        try {
            out = new ObjectOutputStream(bos);
            out.writeObject(v);
            out.flush();
            video_object_bytes = bos.toByteArray();
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }

        // Recover length of 2 bytes array
        int length_mp4_bytes = mp4_bytes.length;
        int length_object_bytes = video_object_bytes.length;

        // Final tab with both mp4 and VideoFull object
        byte[] video_object_and_mp4_bytes = new byte[length_mp4_bytes + length_object_bytes + 1000];
        for (int i = 0 ; i < length_mp4_bytes ; i++){
            video_object_and_mp4_bytes[i] = mp4_bytes[i];
        }
        // Arbitrary separator : 1000 bytes of value -128
        for (int i = length_mp4_bytes ; i < length_mp4_bytes + 1000 ; i++){
            video_object_and_mp4_bytes[i] = -128;
        }
        for (int i = 0 ; i < length_object_bytes ; i++){
            video_object_and_mp4_bytes[length_mp4_bytes + 1000 + i] = video_object_bytes[i];
        }

        return video_object_and_mp4_bytes;
    }

    /**
     * Find the beginning of the separatory in a byte array.
     *
     * @param byte_array The byte array in which we search the separatory.
     * @return int representing the location of the separatory in the array
     */
    public int findSeparatory(byte[] byte_array){
        int start;
        int start_separatory = 0;
        boolean check;
        for (int i = 0 ; i <= byte_array.length - 1000 ; i++){
            if (byte_array[i] == -128){
                start = i;
                check = true;
                for (int j = start ; j < start + 1000 ; j++){
                    if (byte_array[j] != -128){
                        check = false;
                    }
                }
                if (check){
                    start_separatory = start;
                    break;
                }
            }
        }
        return start_separatory;
    }

    /**
     * Saves a video file to the system.
     *
     * @param video_file The byte array of the video file data.
     * @return VideoLight object representing the saved video.
     */
    public VideoLight saveVideo(byte[] video_file){

        // Recovery of mp4 bytes and video object bytes in 2 tables
        byte[] mp4_bytes;
        byte[] video_object_bytes;

        // Finding of the separator location in the array video_file
        int start_separatory = findSeparatory(video_file);

        // Filling of the 2 tables
        mp4_bytes = new byte[start_separatory];
        video_object_bytes = new byte[video_file.length - 1000 - start_separatory];

        for (int i = 0 ; i < start_separatory ; i++){
            mp4_bytes[i] = video_file[i];
        }

        for (int i = 0 ; i < video_file.length - 1000 - start_separatory ; i++){
            video_object_bytes[i] = video_file[i + start_separatory + 1000];
        }

        // Deserialization and saving of the video object
        ByteArrayInputStream bis = new ByteArrayInputStream(video_object_bytes);
        ObjectInput in;
        try {
            in = new ObjectInputStream(bis);
        }
        catch (Exception ex) {
            throw new RuntimeException(ex);
        }
        VideoFull deserialized_video;
        try {
            deserialized_video = (VideoFull) in.readObject();
        }
        catch (Exception e){
            throw new RuntimeException(e);
        }

        UserFull current_user = data_client_core.getUser();
        Path videos_dir = data_client_core.getProfileSaver().getUserVideosDirectory(current_user);

        // Keep original video UUID and owner so downloaded videos remain identifiable across sessions
        VideoLight original_info = deserialized_video.getSharedInfo();
        UUID saved_video_id = original_info != null && original_info.getVideoId() != null
                ? original_info.getVideoId()
                : UUID.randomUUID();
        Path output_path = videos_dir.resolve(saved_video_id + "." + deserialized_video.getVideoFormat());
        String output_file_path = output_path.toString();

        try {
            Files.createDirectories(videos_dir);
            Files.write(output_path, mp4_bytes);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        UserLight video_owner = original_info != null && original_info.getOwner() != null
                ? original_info.getOwner()
                : current_user.getSharedInfo();
        VideoLight saved_video = new VideoLight(
                saved_video_id,
                video_owner,
                original_info != null ? original_info.getTitle() : null,
                original_info != null ? original_info.getCreator() : null,
                original_info != null ? original_info.getTags() : null
        );

        // Creation of new VideoFull object from deserialized one and VideoLight new object
        VideoFull saved_video_full = new VideoFull(
                saved_video,
                output_file_path,
                deserialized_video.getVideoFormat(),
                deserialized_video.getRatings(),
                deserialized_video.getComments()
        );

        // Keep downloaded video out of shared_videos so it is not re-shared on next login
        current_user.addUploadedVideo(saved_video_id, saved_video_full);
        data_client_core.shareVideo(saved_video_id);
        data_client_core.getProfileSaver().saveProfile(current_user);

        return saved_video;
    }

    /**
     * Saves a new user and their associated new video.
     *
     * @param new_user The lightweight user profile.
     * @param new_video The lightweight video information.
     */
    public void saveNewUser(UserLight new_user, List<VideoLight> new_video){
        data_client_core.saveNewUserLocalIndex(new_user, new_video);
    }

    /**
     * Saves a full index of users and videos.
     *
     * @param user_list The list of user profiles.
     * @param video_list The list of videos.
     */
    public void saveFullIndex(List<UserLight> user_list, List<VideoLight> video_list){
        data_client_core.saveFullLocalIndex(user_list, video_list);
    }

    /**
     * Retrieves the current user's full profile.
     *
     * @return UserFull object representing the current user.
     */
    public UserFull getMyProfile(){
        return data_client_core.getUser();
    }

    /**
     * Saves an updated user profile.
     *
     * @param user_profile The updated full user profile.
     */
    public void saveProfileUpdated(UserFull user_profile){}

    /**
     * Removes a user from the system.
     *
     * @param user_id The UUID of the user to remove.
     */
    @Override
    public void removeUser(UUID user_id){
        if (this.data_client_core != null) {
            this.data_client_core.removeRemoteUserFromLocalIndex(user_id);
        }
    }


    /**
     * Removes a shared video.
     *
     * @param video_id The UUID of the video to remove.
     */

    public void removeSharedVideo(UUID video_id){
        if (this.data_client_core != null) {
            this.data_client_core.removeRemoteVideoFromLocalIndex(video_id);
        }
    }

    /**
     * Gets the Data client core used by this implementation.
     *
     * @return The Data client core.
     */
    public DataClientCore getDataClientCore() {
        return data_client_core;
    }


}
