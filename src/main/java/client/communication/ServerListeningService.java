package client.communication;


import java.net.ServerSocket;

/**
 * Not used
 *
 * @author Eliott Thomann
 * @version 1.0
 */
public class ServerListeningService extends Thread {
    private CommClientController clientController;
    private ServerSocket listeningSocket;

    // Constructor
    public ServerListeningService(CommClientController client_controller) {
        this.clientController = client_controller;
    }

    public ServerSocket getListeningSocket() {
        return listeningSocket;
    }

    public void setListeningSocket(ServerSocket listening_socket) {
        this.listeningSocket = listening_socket;
    }

    // thread execution
    @Override
    public void run(){}
}
