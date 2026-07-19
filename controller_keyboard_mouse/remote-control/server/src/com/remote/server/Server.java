package com.remote.server;

import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Remote Control Server
 * Run this on the PC (Windows/Mac/Linux). It:
 *   1. Answers LAN discovery broadcasts (so the phone can find it).
 *   2. Accepts one authenticated TCP control connection at a time.
 *   3. Translates incoming commands into real mouse/keyboard input via Robot.
 *
 * Designed to be launched automatically at system login - see autostart/.
 */
public class Server {
    public static void main(String[] args) {
        try {
            ConfigManager config = new ConfigManager();
            InputController input = new InputController();

            System.out.println("=================================================");
            System.out.println(" Remote Control Server");
            System.out.println(" OS detected   : " + osName(Protocol.detectLocalOsCode()));
            System.out.println(" Control port  : " + config.getControlPort());
            System.out.println(" Discovery port: " + config.getDiscoveryPort());
            System.out.println(" Auth token    : " + config.getToken());
            System.out.println(" (token is also saved in " + config.getConfigFile() + ")");
            System.out.println(" Enter this token on the phone the first time you connect.");
            System.out.println("=================================================");

            Thread discoveryThread = new Thread(
                    new DiscoveryResponder(config.getDiscoveryPort(), config.getControlPort()),
                    "discovery-responder");
            discoveryThread.setDaemon(true);
            discoveryThread.start();

            AtomicBoolean controllerOccupied = new AtomicBoolean(false);
            ExecutorService pool = Executors.newCachedThreadPool();

            try (ServerSocket serverSocket = new ServerSocket(config.getControlPort())) {
                Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                    System.out.println("\n[server] shutting down");
                }));
                while (true) {
                    Socket client = serverSocket.accept();
                    pool.submit(new ClientHandler(client, input, config.getToken(), controllerOccupied));
                }
            }
        } catch (Exception e) {
            System.err.println("[server] fatal error: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static String osName(int code) {
        switch (code) {
            case Protocol.OS_WINDOWS: return "Windows";
            case Protocol.OS_MAC: return "macOS";
            default: return "Linux";
        }
    }
}
