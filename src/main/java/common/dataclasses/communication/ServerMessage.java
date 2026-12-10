package common.dataclasses.communication;

import server.communication.ActiveClient;
import server.communication.CommServerController;

/**
 * A message sent TO the server, from a client.
 * @author Eliott Thomann
 * @version 1.0
 */
public interface ServerMessage extends java.io.Serializable {

    /**
     * Handles the message by performing the appropriate action on the server side.
     *
     * @param controller the server controller.
     * @param active_client the client that sent the message
     */
    public void handle(CommServerController controller, ActiveClient active_client);

}
