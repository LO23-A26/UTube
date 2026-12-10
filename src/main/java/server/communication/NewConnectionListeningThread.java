package server.communication;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStreamWriter;
import static java.lang.System.Logger.Level.ERROR;
import static java.lang.System.Logger.Level.INFO;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;

/**
 * Thread of the server that accepts the connections of the clients.
 * Each new connection is handled in its own virtual thread
 *
 * @author tean Communication
 * @version 1.0
 */
public class NewConnectionListeningThread extends Thread {

    public int port = 9000;
    private static final System.Logger logger = System.getLogger(NewConnectionListeningThread.class.getName());

    private final ConnectionsManager connections_manager;
    private final CommServerController server_controller;
    private final Semaphore connection_limit;

    private static final int BACKLOG = 1024;
    private static final int MAX_CONNECTIONS = 10_000;
    private static final int READ_TIMEOUT_MS = (int) Duration.ofSeconds(30).toMillis();

    /**
     * @param connections_manager the manager of the connected clients
     * @param server_controller   the server controller used to handle the messages of the clients
     */
    public NewConnectionListeningThread(ConnectionsManager connections_manager, CommServerController server_controller) {
        this.connections_manager = connections_manager;
        this.server_controller = server_controller;
        this.connection_limit = new Semaphore(MAX_CONNECTIONS);
    }

    @Override
    public void run() {

        try (ServerSocket server_socket = new ServerSocket()) {
            server_socket.setReuseAddress(true);
            server_socket.bind(new InetSocketAddress(port), BACKLOG);

            try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
                logger.log(INFO, "Listening on {0}", server_socket.getLocalSocketAddress());

                while (true) {
                    Socket socket = server_socket.accept();
                    createAndStartConnectionThread(socket, executor);
                }
            }
        } catch (IOException ex) {
            logger.log(ERROR, "Unable to start listening thread", ex);
        }
    }

    private static void configure(Socket socket) throws SocketException {
        socket.setSoTimeout(READ_TIMEOUT_MS); // read timeout
        socket.setTcpNoDelay(true);           // reduce latency for small messages
        socket.setKeepAlive(true);            // OS-level dead peer detection; not a heartbeat substitute
    }

    private void createAndStartConnectionThread(Socket socket, ExecutorService executor) {
        if (!connection_limit.tryAcquire()) {
            reject(socket);
            return;
        }

        try {
            configure(socket);
            executor.execute(() -> {
                try {
                    handleNewConnection(socket);
                } finally {
                    connection_limit.release();
                }
            });
        } catch (IOException | RejectedExecutionException startupFailure) {
            logger.log(ERROR, "Unable to start or schedule a client connection", startupFailure);
            connection_limit.release();
            closeQuietly(socket);
        }
    }

    /**
     * Receives the first message (the UUID of the client) and starts the
     * handling loop for this client
     *
     * @param socket the socket of the new connection
     */
    @SuppressWarnings("ConvertToTryWithResources")
    private void handleNewConnection(Socket socket) {
        ObjectOutputStream writer;
        ObjectInputStream reader;
        try {
            writer = new ObjectOutputStream(socket.getOutputStream());
            writer.flush();
            reader = new ObjectInputStream(socket.getInputStream());
        } catch (IOException ex) {
            logger.log(ERROR, "Could not initialize communication streams for a new connection", ex);
            closeQuietly(socket);
            return;
        }

        // Lecture du premier message := l'UUID du client
        UUID uuid;
        try {
            uuid = (UUID) reader.readObject(); // Est ce qu'on reçoit l'UUID comme ça ou dans un autre message ?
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
            logger.log(ERROR, "Could not read the UUID sent during connection initialization", ex);
            closeQuietly(socket);
            return;
        }

        // Création du ActiveClient avec son UUID
        // et les flux déjà initialisés
        var client = new ActiveClient(socket, uuid, reader, writer, server_controller);
        connections_manager.connectNewClient(client);

        try { // Ici on lance la boucle de handle
            client.readLoop(); // blocks until the client leaves 
        } finally {
            server_controller.handleClientDisconnected(client);
        }

    }

    private static void reject(Socket socket) { // Trouver mieux pour envoyer un objet message. 
        try (socket;
                BufferedWriter out = new BufferedWriter(
                        new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
            out.write("ERROR: server busy");
            out.newLine();
            out.flush();
        } catch (IOException ignored) {
            // The peer may already be gone.
        }
    }

    private static void closeQuietly(Socket socket) {
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }
}

// envoyer l'index via socket au client
