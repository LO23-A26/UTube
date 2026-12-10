package server.main;

import server.communication.CommServerController;
import server.data.DataServerCore;

public class UTubeServerLauncher {

    public static void main(String[] args) {
        if (args.length > 1) {
            throw new IllegalArgumentException("Usage: UTubeServerLauncher [port]");
        }
        int port = 9000;
        if (args.length == 1) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Le port doit être un entier entre 1 et 65535.", e);
            }
            if (port < 1 || port > 65535) {
                throw new IllegalArgumentException("Le port doit être un entier entre 1 et 65535.");
            }
        }

        CommServerController comm_controller = new CommServerController();
        DataServerCore data_controller = new DataServerCore();
        comm_controller.setInterfaceCommServerCallsDataServer(data_controller.getInterfaceForCS());
        comm_controller.start(port);
    }
}
