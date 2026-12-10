package common.interfaces.comm;

import java.util.List;

import common.dataclasses.UserLight;

/**
 * Methods of the communication module called by the Data module, on the server side.
 *
 * @author Agathe Rabasse
 * @version 1.0
 */
public interface InterfaceDataServerCallsCommServer {
    /**
     * Sends a list of users to the clients
     *
     * @param list_user the list of users to send
     */
    void sendListVideo(List<UserLight> list_user);
}
