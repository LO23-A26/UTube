package common.interfaces.comm;

import java.util.UUID;

import common.dataclasses.UserLight;

/**
 * Methods of the communication module called by the IHM Main module
 *
 * @author Agathe Rabasse
 * @version 1.0
 */
public interface InterfaceIHMMainCallsComm {
    /**
     * Closes the session of the user: disconnects the client from the server
     */
    void closeSession();

    /*  
        DEPRECATED
        Should not exist according to sequence diagrams
    */
    void requestConnection(UserLight user_profile , String ip_address, int port);

    /**
     * Closes the session of the user: disconnects the client from the server
     */
    void askDelete(UUID video_id);
}
