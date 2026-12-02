package client.ihmmain;

/**
 * Common base class of all the IHM Main controllers.
 * The manager is given before the FXML {@code initialize()}, so subclasses can use it there.
 */
public abstract class Controller {

    protected IHMMainManager viewManager;

    void setViewManager(IHMMainManager viewManager) {
        this.viewManager = viewManager;
    }
}
