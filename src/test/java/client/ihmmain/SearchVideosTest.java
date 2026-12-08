package client.ihmmain;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import common.dataclasses.UserLight;
import common.dataclasses.VideoLight;
import common.interfaces.data.InterfaceIhmMainCallsDataClient;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.TilePane;
import javafx.stage.Stage;

class SearchVideosTest {
    @BeforeAll static void toolkit() throws Exception { LoginConnectionTest.startToolkit(); }

    private static <T> T fx(Callable<T> action) throws Exception {
        FutureTask<T> result = new FutureTask<>(action);
        Platform.runLater(result);
        return result.get(10, TimeUnit.SECONDS);
    }

    private final UserLight alice = new UserLight("alice");
    private final VideoLight cat = new VideoLight(alice, "Chat drôle", "alice", Set.of("animaux"));
    private final VideoLight recipe = new VideoLight(new UserLight("bob"), "Recette de crêpes", "bob", Set.of("cuisine"));
    /** Arguments (title, creator, tags) of each searchSharedVideos call received by the fake Data. */
    private final List<List<Object>> searches = new CopyOnWriteArrayList<>();
    private volatile List<VideoLight> data_results = List.of();
    private IHMMainManager manager;
    private Stage stage;

    @BeforeEach void showHomeWithCatalog() throws Exception {
        manager = new IHMMainManager();
        manager.setIData(fakeData());
        stage = fx(() -> {
            manager.addVideos(List.of(cat, recipe));
            Stage window = new Stage();
            manager.start(window);
            manager.showContent(IHMMainManager.HOME_VIEW);
            window.hide();
            return window;
        });
    }

    @AfterEach void close() throws Exception {
        fx(() -> { stage.close(); return null; });
    }

    @Test void searchShowsTheResultsOfDataThenEmptyingTheFieldRestoresTheCatalog() throws Exception {
        data_results = List.of(cat);
        fx(() -> {
            search("chat #Animaux author:alice");
            assertEquals(List.of(List.of("chat", "alice", Set.of("animaux"))), searches);
            assertEquals(List.of("Chat drôle"), displayedTitles());
            assertFalse(label("no_results_label").isVisible());
            assertFalse(label("empty_label").isVisible());
            assertTrue(homeTab().isSelected());

            searchField().setText("");
            assertEquals(List.of("Chat drôle", "Recette de crêpes"), displayedTitles());
            assertEquals(1, searches.size()); // the full catalog comes from IHM Main, not from a new search
            return null;
        });
    }

    @Test void searchWithoutResultShowsTheNoResultMessageAndHomeTabReturnsToTheCatalog() throws Exception {
        data_results = List.of();
        fx(() -> {
            search("introuvable");
            assertTrue(displayedTitles().isEmpty());
            assertTrue(label("no_results_label").isVisible());
            assertFalse(label("empty_label").isVisible());

            homeTab().fire();
            assertEquals("", searchField().getText());
            assertEquals(List.of("Chat drôle", "Recette de crêpes"), displayedTitles());
            assertFalse(label("no_results_label").isVisible());
            assertTrue(homeTab().isSelected());
            return null;
        });
    }

    @Test void blankSearchDisplaysTheCatalogWithoutCallingData() throws Exception {
        fx(() -> {
            search("   ");
            assertTrue(searches.isEmpty());
            assertEquals(List.of("Chat drôle", "Recette de crêpes"), displayedTitles());
            assertFalse(label("no_results_label").isVisible());
            return null;
        });
    }

    @Test void videoNotificationDuringASearchKeepsTheResultsFiltered() throws Exception {
        data_results = List.of(cat);
        fx(() -> { search("chat"); return null; });
        manager.getInterfaceForData().displayNewVideo(new VideoLight(alice, "Chat noir", "alice", Set.of()));
        fx(() -> {
            assertEquals(2, searches.size()); // the new video runs the active search again
            assertEquals(List.of("Chat drôle"), displayedTitles());
            return null;
        });
    }

    private void search(String text) {
        searchField().setText(text);
        searchField().fireEvent(new ActionEvent());
    }

    /** The home view is inside a ScrollPane: its content can only be looked up once the skins are created. */
    private Scene scene() {
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        return stage.getScene();
    }

    private TextField searchField() { return (TextField) scene().lookup("#search_field"); }
    private ToggleButton homeTab() { return (ToggleButton) scene().lookup("#home_tab"); }
    private Label label(String id) { return (Label) scene().lookup("#" + id); }

    private List<String> displayedTitles() {
        TilePane cards = (TilePane) scene().lookup("#videos_container");
        return cards.getChildren().stream().map(card -> ((Label) card.lookup(".label-strong")).getText()).toList();
    }

    private InterfaceIhmMainCallsDataClient fakeData() {
        return (InterfaceIhmMainCallsDataClient) Proxy.newProxyInstance(
                InterfaceIhmMainCallsDataClient.class.getClassLoader(),
                new Class<?>[]{InterfaceIhmMainCallsDataClient.class}, (proxy, method, args) -> {
                    if (method.getName().equals("searchSharedVideos")) {
                        searches.add(Arrays.asList(args));
                        return data_results;
                    }
                    return method.getReturnType() == boolean.class ? false : null;
                });
    }
}
