package client.communication;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import static java.lang.System.Logger.Level.ERROR;
import static java.lang.System.Logger.Level.INFO;
import java.net.Socket;
import java.net.SocketTimeoutException;

import common.dataclasses.communication.ClientMessage;
import common.dataclasses.communication.ServerMessage;
import common.dataclasses.communication.messages.DisconnectionRequestMessage;

/**
 * Connection between the client and the server
 * Sends the messages of the client to the server, and handles in its own thread the messages received from it.
 *
 * @author team Communication
 * @version 1.0
 */
public class ServerConnection extends Thread {

    private static final System.Logger logger = System.getLogger(ServerConnection.class.getName());

    @SuppressWarnings("unused")
    private final ServerConfig server_config;
    private Socket server_socket; // connection socket between client and server
    private ObjectOutputStream out_to_server;
    private final CommClientController comm_client_controller; // handles the messages received from the server
    private ObjectInputStream in_from_server;

    /**
     * Creates the socket with the server and sends it the UUID of the local user
     *
     * @param config the address of the server
     * @param controller the client controller
     */
    public ServerConnection(ServerConfig config, CommClientController controller) {
        this.server_config = config;
        this.comm_client_controller = controller;

        try {
            this.server_socket = new Socket(config.getIP(), config.getPort());
            this.out_to_server = new ObjectOutputStream(this.server_socket.getOutputStream());
            this.out_to_server.flush();
            this.in_from_server = new ObjectInputStream(this.server_socket.getInputStream());
            this.out_to_server.writeObject(controller.interface_comm_data_client.askRequesterId());
        } catch (IOException ex) {
            logger.log(ERROR, "Connection with server failed", ex);
        }
    }

    /**
     * Sends a message to the server
     *
     * @param message the message to send
     */
    public void sendMessage(ServerMessage message) {
        try {
            this.out_to_server.writeObject(message);
            logger.log(INFO, "Message sent to server: " + message.getClass().getSimpleName());
        } catch (IOException ex) {
            logger.log(ERROR, "Message could not be sent", ex);
        }
    }


    // independent thread execution
    @Override
    public void run() {
        try {
            while (!server_socket.isClosed()) {
                try {
                    ClientMessage message = (ClientMessage) in_from_server.readObject();
                    message.handle(comm_client_controller);
                    logger.log(INFO, "Message received from server: " + message.getClass().getSimpleName());
                } catch (SocketTimeoutException ignored) {
                    // pas de timeout configuré côté client, par sécurité
                }
            }
        } catch (EOFException ex) {
            logger.log(INFO, "Server closed the connection", ex);
        } catch (IOException | ClassNotFoundException ex) {
            if (!server_socket.isClosed()) {
                logger.log(ERROR, "IO Error in server : ", ex);
            }
        } finally {
            try { server_socket.close(); } catch (IOException ignored) { }
        }
    }

    /**
     * tells the server that the user leaves, then closes the connection
     */
    public void disconnect() {
        sendMessage(new DisconnectionRequestMessage());
        try { server_socket.close(); } catch (IOException ignored) { }
    }
}
