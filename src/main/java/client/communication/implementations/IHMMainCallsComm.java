package client.communication.implementations;

import java.util.UUID;

import client.communication.CommClientController;
import common.dataclasses.UserLight;
import common.interfaces.comm.InterfaceIHMMainCallsComm;

/**
 * Implementation of the InterfaceIHMMainCallsComm interface:
 * the calls of the IHM Main module to the communication module.
 *
 * @author Eliott Thomann
 * @version 1.0
 */
public class IHMMainCallsComm implements InterfaceIHMMainCallsComm {
    private final CommClientController comm_client_controller;

    /**
     * @param comm_client_controller the client controller to which the calls are forwarded
     */
    public IHMMainCallsComm(CommClientController comm_client_controller) {
        this.comm_client_controller = comm_client_controller;
    }

    /**
     * Closes the current session by closing the server connection.
     * Called to disconnect a client from the server.
     */
    @Override
    public void closeSession() {
        comm_client_controller.closeServerConnection();
    }

    @Override
    public void requestConnection(UserLight user_profile, String ip_address, int port) {
        // TODO Auto-generated method stub
        throw new UnsupportedOperationException("Unimplemented method 'requestConnection'");
    }

    @Override
    public void askDelete(UUID video_id) {
        // TODO Auto-generated method stub
        throw new UnsupportedOperationException("Unimplemented method 'askDelete'");
    }
}
