package client.ihmmain;

import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import common.dataclasses.UserFull;
import common.dataclasses.UserLight;
import common.dataclasses.VideoLight;
import common.interfaces.data.InterfaceIhmMainCallsDataClient;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.TilePane;
import javafx.stage.Stage;

/** Each screen sets its initial state when it is loaded, without the removed refreshView() calls. */
class ScreensInitializationTest {
    @BeforeAll static void toolkit() throws Exception { LoginConnectionTest.startToolkit(); }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> result = new FutureTask<>(action);
        Platform.runLater(result);
        return result.get(10, TimeUnit.SECONDS);
    }

    /** Starts the manager in a hidden window, runs the checks, then closes the window. */
    private static void onScreen(IHMMainManager manager, String content_view, ScreenCheck check) throws Exception {
        fx(() -> {
            Stage window = new Stage();
            try {
                manager.start(window);
                window.hide();
                if (content_view != null) manager.showContent(content_view);
                // Home and profile views are inside a ScrollPane: their content is looked up once the skins exist
                window.getScene().getRoot().applyCss();
                window.getScene().getRoot().layout();
                check.run(window.getScene());
            } finally {
                window.close();
            }
            return null;
        });
    }

    private interface ScreenCheck { void run(Scene scene); }

    @Test void loginScreenStartsWithoutError() throws Exception {
        onScreen(new IHMMainManager(), null, scene -> {
            assertFalse(scene.lookup("#errorLabel").isVisible());
            assertNotNull(scene.lookup("#connectButton"));
        });
    }

    @Test void createProfileScreenStartsEmptyAndWithoutError() throws Exception {
        IHMMainManager manager = new IHMMainManager();
        onScreen(manager, null, scene -> {
            manager.changeView(IHMMainManager.CREATE_PROFILE_VIEW);
            assertNotNull(manager.getController(CreateProfileController.class));
            assertFalse(scene.lookup("#error_label").isVisible());
            assertEquals("", ((TextField) scene.lookup("#pseudo_field")).getText());
        });
    }

    @Test void homeScreenDisplaysTheCatalogAsSoonAsItIsLoaded() throws Exception {
        onScreen(new IHMMainManager(), IHMMainManager.HOME_VIEW, scene -> {
            assertEquals(0, ((TilePane) scene.lookup("#videos_container")).getChildren().size());
            assertTrue(scene.lookup("#empty_label").isVisible());
            assertFalse(scene.lookup("#no_results_label").isVisible());
        });

        IHMMainManager manager = new IHMMainManager();
        manager.addVideos(List.of(new VideoLight(new UserLight("alice"), "Chat drôle", "alice", Set.of())));
        onScreen(manager, IHMMainManager.HOME_VIEW, scene -> {
            assertEquals(1, ((TilePane) scene.lookup("#videos_container")).getChildren().size());
            assertFalse(scene.lookup("#empty_label").isVisible());
        });
    }

    @Test void profileScreenIsFilledFromDataWhenLoaded() throws Exception {
        IHMMainManager manager = new IHMMainManager();
        manager.setIData(dataWithUser(new UserFull("alice", "secret", "Alice", "Test", LocalDate.of(2003, 5, 12))));
        onScreen(manager, IHMMainManager.PROFILE_VIEW, scene -> {
            assertEquals("alice", ((TextField) scene.lookup("#pseudo_field")).getText());
            assertEquals("Alice", ((TextField) scene.lookup("#first_name_field")).getText());
            assertEquals("Test", ((TextField) scene.lookup("#last_name_field")).getText());
            assertEquals(LocalDate.of(2003, 5, 12), ((DatePicker) scene.lookup("#birth_date_picker")).getValue());
            assertEquals("", ((TextField) scene.lookup("#password_field")).getText());
            assertFalse(scene.lookup("#error_label").isVisible());
        });
    }

    @Test void profileScreenShowsAnErrorWhenDataHasNoProfile() throws Exception {
        IHMMainManager manager = new IHMMainManager();
        manager.setIData(dataWithUser(null));
        onScreen(manager, IHMMainManager.PROFILE_VIEW, scene -> {
            Label error = (Label) scene.lookup("#error_label");
            assertTrue(error.isVisible());
            assertEquals("Profil indisponible.", error.getText());
        });
    }

    private static InterfaceIhmMainCallsDataClient dataWithUser(UserFull user) {
        return (InterfaceIhmMainCallsDataClient) Proxy.newProxyInstance(
                InterfaceIhmMainCallsDataClient.class.getClassLoader(),
                new Class<?>[]{InterfaceIhmMainCallsDataClient.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getUser")) return user;
                    return method.getReturnType() == boolean.class ? false : null;
                });
    }
}
