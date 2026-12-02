package common.dataclasses.communication.messages;

import static java.lang.System.Logger.Level.INFO;
import java.util.UUID;

import client.communication.CommClientController;
import common.dataclasses.communication.ClientMessage;

/** Tells a client that a user has disconnected.
 *
 * @author team communication
 * @version 1.0
 */
public class NotifyDisconnectionMessage implements ClientMessage {

    private static final System.Logger logger = System.getLogger(NotifyDisconnectionMessage.class.getName());
    private final UUID user_id;

    /**
     * @param user_id the UUID of the user who disconnected
     */
    public NotifyDisconnectionMessage(UUID user_id) {
        this.user_id = user_id;
    }

    /**
     * Removes the user from the known clients and asks Data to remove them from the local data.
     *
     * @param controller the client controller
     */
    @Override
    public void handle(CommClientController controller) {
        // this client can no longer be contacted directly
        controller.clientConnectionsManager.removeClient(user_id);
        controller.interfaceCommDataClient.removeUser(user_id);
        // data client, once the data team has provided a method taking a UUID.
        logger.log(INFO, "user disconnected: {0}", user_id);   // TEMP
    }
}