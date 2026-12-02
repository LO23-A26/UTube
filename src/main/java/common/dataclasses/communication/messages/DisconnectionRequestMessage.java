package common.dataclasses.communication.messages;

import common.dataclasses.communication.ServerMessage;
import server.communication.ActiveClient;
import server.communication.CommServerController;

/**
 * Message sent by a client that leaves on purpose
 *
 * @author Valentine Richard
 * @version 1.0
 */
public class DisconnectionRequestMessage implements ServerMessage {
    /**
     * Removes the client from the connected clients and notifies the other clients
     *
     * @param controller the server controller
     * @param sender the client that leaves
     */
    @Override
    public void handle(CommServerController controller, ActiveClient sender) {
        controller.handleClientDisconnected(sender);
    }
}