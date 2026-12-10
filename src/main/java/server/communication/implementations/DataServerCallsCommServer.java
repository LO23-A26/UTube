package server.communication.implementations;

import java.util.List;

import common.dataclasses.UserLight;
import common.interfaces.comm.InterfaceDataServerCallsCommServer;
import server.communication.CommServerController;

/**
 * Implementation of the InterfaceDataServerCallsCommServer interface.
 * This class holds the methods that the Data server can call on the communication server.
 *
 * @author Elliot
 * @version 1.0
 */
public class DataServerCallsCommServer implements InterfaceDataServerCallsCommServer {

    @SuppressWarnings("unused")
    private final CommServerController comm_server_controller;

    /**
     * @param comm_server_controller the server controller, to which the calls are forwarded
     */
    public DataServerCallsCommServer(CommServerController comm_server_controller) {
        this.comm_server_controller = comm_server_controller;
    }

    @Override
    public void sendListVideo(List<UserLight> list_user) {
        throw new UnsupportedOperationException("Unimplemented method 'sendListVideo'");
    }
}
