package client.communication;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import static java.lang.System.Logger.Level.ERROR;
import static java.lang.System.Logger.Level.INFO;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Service that listens for peer-to-peer connections from the other clients
 * Gives the client its own listening port on which the other clients can connect directly
 *
 * @author team Communication
 * @version 1.0
 */
public class ClientListeningService extends Thread {
    
    private static final System.Logger logger = System.getLogger(ClientListeningService.class.getName());

    private final CommClientController client_controller;
    private ServerSocket listening_socket;

    /**
     * @param client_controller the client controller, which handles the connections received
     */
    public ClientListeningService(CommClientController client_controller) {
        this.client_controller = client_controller;
        this.setName("client-listening-service");
        this.setDaemon(true);
    }

    /**
     * Opens the listening socket, then starts accepting the connections of the other clients
     *
     * @return the port on which the client listens for the other clients
     * @throws IOException if the listening socket cannot be opened
     */
    public int startListening() throws IOException {
        listening_socket = new ServerSocket(0);
        start();
        logger.log(INFO, "Listening for the other clients on port {0}", getPort());
        return getPort();
    }

    /**
     * @return the port on which the client listens, or -1 if the service has not started
     */
    public int getPort() {
        return listening_socket == null ? -1 : listening_socket.getLocalPort();
    }


    /**
     * Main loop of the thread: accepts the connections of the other clients
     */
    @Override
    public void run(){
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            while (!listening_socket.isClosed()) {
                Socket peer_socket = listening_socket.accept(); // blocks until another client connects
                executor.submit(() -> handleConnection(peer_socket));
            }
        } catch (SocketException ex) {
            logger.log(ERROR, "Stopped listening for the other clients", ex);
        } catch (IOException ex) {
            logger.log(ERROR, "Listening stopped unexpectedly: ", ex);
        }
    }

    @SuppressWarnings("ConvertToTryWithResources")
    private void handleConnection(Socket socket) {
        ObjectOutputStream writer;
        ObjectInputStream reader;
        try {
            writer = new ObjectOutputStream(socket.getOutputStream());
            writer.flush();
            reader = new ObjectInputStream(socket.getInputStream());
        } catch (IOException ex) {
            logger.log(ERROR, "Could not initialize communication streams for an incoming peer connection", ex);
            return;
        }

        // Lecture du premier message := l'UUID du client
        UUID uuid;
        try {
            uuid = (UUID) reader.readObject(); 
            if (uuid == null) {
                logger.log(ERROR, "UUID sent is null. Closing connection");
                socket.close();
                return;
            }
        } catch (ClassNotFoundException ex) {
            logger.log(ERROR, "Object sent at initialization was not a UUID", ex);
            closeQuietly(socket);
            return;
        } catch (IOException ex) {
            logger.log(ERROR, "Could not read the UUID sent during peer connection initialization", ex);
            closeQuietly(socket);
            return;
        }

        // Adding streams and socket to the RemoteClient object in the manager
        // And starts the listening thread for the remoteClient
        client_controller.client_connections_manager.receiveConnectionFromClient(uuid, socket, reader, writer);
    }

    /**
     * Stops listening for the other clients by closing the listening socket
     */
    public void stopListening() {
        if (listening_socket == null) {
            return; // the service was never started
        }
        try {
            listening_socket.close();
        } catch (IOException ex) {
            logger.log(ERROR, "Error while closing the listening socket:", ex);
        }
    }

    private static void closeQuietly(Socket socket) {
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }
}
