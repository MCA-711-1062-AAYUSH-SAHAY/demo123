package com.remote.server;

import java.net.*;
import java.nio.charset.StandardCharsets;

/**
 * Listens on a UDP port for "RC_DISCOVER_REQUEST" broadcasts from the
 * Termux client and replies with this machine's hostname / OS / control port,
 * so the phone can build the "Host @ IP" list.
 */
public class DiscoveryResponder implements Runnable {
    private final int discoveryPort;
    private final int controlPort;
    private volatile boolean running = true;

    public DiscoveryResponder(int discoveryPort, int controlPort) {
        this.discoveryPort = discoveryPort;
        this.controlPort = controlPort;
    }

    public void stop() {
        running = false;
    }

    @Override
    public void run() {
        try (DatagramSocket socket = new DatagramSocket(discoveryPort)) {
            socket.setBroadcast(true);
            byte[] buf = new byte[256];
            String hostname = safeHostname();
            int osCode = Protocol.detectLocalOsCode();
            String reply = Protocol.DISCOVER_RESPONSE_PREFIX + "|" + hostname + "|" + osCode + "|" + controlPort;
            byte[] replyBytes = reply.getBytes(StandardCharsets.UTF_8);

            System.out.println("[discovery] listening on UDP " + discoveryPort + " as '" + hostname + "'");

            while (running) {
                DatagramPacket packet = new DatagramPacket(buf, buf.length);
                socket.receive(packet); // blocks
                String msg = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8).trim();
                if (Protocol.DISCOVER_REQUEST.equals(msg)) {
                    DatagramPacket resp = new DatagramPacket(
                            replyBytes, replyBytes.length, packet.getAddress(), packet.getPort());
                    socket.send(resp);
                }
            }
        } catch (Exception e) {
            System.err.println("[discovery] stopped: " + e.getMessage());
        }
    }

    private String safeHostname() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "PC";
        }
    }
}
