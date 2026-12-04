package client.ihmmain;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

import static java.lang.System.Logger.Level.ERROR;

import common.dataclasses.UserFull;
import common.dataclasses.UserLight;
import common.dataclasses.VideoLight;
import common.interfaces.IHMShare.InterfaceIHMMainCallsIHMShare;
import common.interfaces.data.InterfaceIhmMainCallsDataClient;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Cursor;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.Image;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Circle;

/**
 * Controller of the main view of the logged-in screens: header, connected users
 * panel on the right, and content area in which the {@link IHMMainManager}
 * displays the current screen (Home, Profile, IHM-Share screens...).
 */
public class MainController extends Controller {

    private static final System.Logger logger = System.getLogger(MainController.class.getName());

    @FXML
    private ToggleButton home_tab;
    @FXML
    private StackPane content_pane;
    @FXML
    private VBox users_panel;
    @FXML
    private VBox users_container;
    @FXML 
    private TextField search_field;
    @FXML
    private Label my_avatar_label;

    /** Redraws the users panel from the users kept by the manager (filled by the Data notifications). */
    void refreshUserList() {
        List<UserLight> users = new ArrayList<>();
        for (UserLight user : viewManager.getDisplayedUsers()) {
            if (user.getPseudo() != null) users.add(user);
        }
        displayConnectedUsers(users);
    }

    /** Replaces the screen displayed in the content area. */
    void setContent(Parent content) {
        content_pane.getChildren().setAll(content);
    }

    /**
     * Checks whether the given screen is the one shown in the content area.
     *
     * @param content root of a screen
     * @return true if it is displayed in the content area
     */
    boolean isContent(Parent content) {
        return content_pane.getChildren().contains(content);
    }

    /** Called by the FXMLLoader once the view is loaded (the manager is already set by the controller factory). */
    @FXML
    private void initialize() {
        refreshUserList();
        //Emptying the search input reload the complete catalogue
        search_field.textProperty().addListener((obs, old_text, new_text) -> {
            if (new_text.isBlank() && !old_text.isBlank()) viewManager.clearSearch();
        });
    }
    /** Lauch the research based on the text in the search input */
    @FXML 
    private void search() {
        viewManager.searchVideos(search_field.getText());
        home_tab.setSelected(true);
    }
    /** "Accueil" (home) tab of the header. */
    @FXML
    private void showHome() {
        // Back to the full catalog: clearing the field triggers the listener, which ends the search
        search_field.clear();
        viewManager.showContent(IHMMainManager.HOME_VIEW);
        // A ToggleButton is deselected when it is clicked again
        home_tab.setSelected(true);
    }

    /** Avatar of the header: opens the "Mon profil" screen (mockup 12) in the content area. */
    @FXML
    private void showProfile() {
        viewManager.showContent(IHMMainManager.PROFILE_VIEW);
        // No tab of the header matches the profile screen
        home_tab.setSelected(false);
    }

    /** Back to the home screen from a screen without a tab (Mon profil...): also reselects the "Accueil" tab. */
    void backToHome() {
        refreshMyAvatar();
        search_field.clear();
        viewManager.showContent(IHMMainManager.HOME_VIEW);
        home_tab.setSelected(true);
    }

    @FXML
    private void openDownloads(){
        InterfaceIHMMainCallsIHMShare share_calls = viewManager.getIShare();
        if (share_calls!=null){
            share_calls.openDownloads(content_pane);
        }
    }

    @FXML 
    private void openMyShares(){
        InterfaceIHMMainCallsIHMShare share_calls = viewManager.getIShare();
        if (share_calls!=null){
            share_calls.openMyShares(content_pane);
        }
    }

    /**
     * Opens the details screen of a video (screen 05, handled by IHM-Share) in the content area.
     * Does nothing if IHM-Share is not available.
     */
    void openVideoDetails(VideoLight video) {
        InterfaceIHMMainCallsIHMShare share_calls = viewManager.getIShare();
        if (share_calls != null && video != null) {
            share_calls.launchVideo(content_pane, video);
        }
    }

    /** Users icon of the header and close button of the panel: shows or hides the panel. */
    @FXML
    private void toggleUsersPanel() {
        users_panel.setVisible(!users_panel.isVisible());
    }

    /** "Se déconnecter" (log out) button of the header: back to the login screen (mockup 01). */
    @FXML
    private void logout() {
        if (viewManager.getIComm() != null) {
            viewManager.getIComm().closeSession();
        }
        viewManager.changeView(IHMMainManager.LOGIN_VIEW);
    }

    private void displayConnectedUsers(List<UserLight> users) {
        Label group_title = new Label("Connecté·e·s");
        group_title.getStyleClass().add("list-title");
        users_container.getChildren().setAll(group_title);
        for (UserLight user : users) {
            users_container.getChildren().add(createUserRow(user));
        }
    }

    void refreshMyAvatar() {
        if (my_avatar_label == null || viewManager == null) {
            return;
        }
        InterfaceIhmMainCallsDataClient data = viewManager.getIData();
        UserFull local_user = data == null ? null : data.getUser();
        UserLight user_light = local_user == null ? null : local_user.getSharedInfo();
        applyAvatar(my_avatar_label, user_light, 38, "Me");
    }

    static void applyAvatar(Label label, UserLight user, double size, String fallback_text) {
        if (user != null && user.getAvatarBytes() != null && user.getAvatarBytes().length > 0) {
            Image image = new Image(new ByteArrayInputStream(user.getAvatarBytes()));
            if (!image.isError()) {
                Circle circle = new Circle((size - 2) / 2.0);
                circle.setFill(new ImagePattern(image));
                label.setText("");
                label.setGraphic(circle);
                return;
            }
        }
        label.setGraphic(null);
        String pseudo = user == null ? null : user.getPseudo();
        if (pseudo != null && !pseudo.isBlank()) {
            label.setText(pseudo.substring(0, Math.min(2, pseudo.length())).toUpperCase());
        } else {
            label.setText(fallback_text);
        }
    }

    private HBox createUserRow(UserLight user) {
        String pseudo = user.getPseudo();
        Label avatar = new Label();
        avatar.getStyleClass().add("avatar");
        avatar.setMinSize(32, 32);
        avatar.setPrefSize(32, 32);
        applyAvatar(avatar, user, 32, "?");
        Label online = new Label("(en ligne)");
        online.getStyleClass().add("text-secondary");
        online.setStyle("-fx-font-style: italic;");
        HBox row = new HBox(avatar, new Label(pseudo), online);
        row.getStyleClass().add("user-row");
        row.setOnMouseClicked(event -> openUserDetail(user));
        row.setCursor(Cursor.HAND);
        return row;
    }

    /**
     * Opens the user detail screen for the selected user.
     *
     * @param user the selected user
     */
    private void openUserDetail(UserLight user) {
        viewManager.showUserDetail(user);
        // No tab of the header matches the user detail screen
        home_tab.setSelected(false);
        InterfaceIhmMainCallsDataClient data = viewManager.getIData();
        UserFull local_user = data == null ? null : data.getUser();
        if (local_user == null || local_user.getSharedInfo() == null) {
            // Nobody can request the profile: show it as unavailable instead of waiting for the timeout
            viewManager.getController(UserDetailController.class).displayProfile(null);
            return;
        }
        UserLight requester = local_user.getSharedInfo();
        if (user != null && requester.getUuid() != null && requester.getUuid().equals(user.getUuid())) {
            viewManager.getController(UserDetailController.class).displayProfile(local_user);
            return;
        }
        // The request goes through the network: run it off the JavaFX thread so the window does not freeze
        Task<Void> request = new Task<>() {
            @Override protected Void call() {
                data.requestRemoteProfile(user, requester);
                return null;
            }
        };
        // On failure the user detail view shows "Profil indisponible" when its timeout ends
        request.setOnFailed(event -> logger.log(ERROR, "Remote profile request failed", request.getException()));
        Thread worker = new Thread(request, "ihm-main-remote-profile");
        worker.setDaemon(true);
        worker.start();
    }
}
