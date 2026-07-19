package com.remote.client;

import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Broadcasts a discovery request on every local network interface and
 * collects replies from any Remote Control Server instances on the LAN.
 */
public class LanScanner {

    public static class HostInfo {
        public final String hostname;
        public final InetAddress ip;
        public final int osCode;
        public final int controlPort;

        public HostInfo(String hostname, InetAddress ip, int osCode, int controlPort) {
            this.hostname = hostname;
            this.ip = ip;
            this.osCode = osCode;
            this.controlPort = controlPort;
        }
    }

    /** Sends broadcasts and listens for ~scanMillis, returns unique hosts found. */
    public List<HostInfo> scan(int discoveryPort, int scanMillis) {
        Map<String, HostInfo> found = new LinkedHashMap<>();
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(true);
            socket.setSoTimeout(200);

            byte[] reqBytes = Protocol.DISCOVER_REQUEST.getBytes(StandardCharsets.UTF_8);
            List<InetAddress> broadcastAddrs = collectBroadcastAddresses();
            // Always also try the generic broadcast address as a fallback.
            try { broadcastAddrs.add(InetAddress.getByName("255.255.255.255")); } catch (Exception ignored) {}

            long deadline = System.currentTimeMillis() + scanMillis;
            // Send a couple of rounds in case the first broadcast gets dropped.
            sendToAll(socket, reqBytes, broadcastAddrs, discoveryPort);

            byte[] buf = new byte[256];
            while (System.currentTimeMillis() < deadline) {
                try {
                    DatagramPacket packet = new DatagramPacket(buf, buf.length);
                    socket.receive(packet);
                    parseResponse(packet, found);
                } catch (SocketTimeoutException timeout) {
                    // resend periodically in case the first packet was lost
                    sendToAll(socket, reqBytes, broadcastAddrs, discoveryPort);
                }
            }
        } catch (Exception e) {
            System.err.println("[scan] error: " + e.getMessage());
        }
        return new ArrayList<>(found.values());
    }

    private void sendToAll(DatagramSocket socket, byte[] reqBytes, List<InetAddress> addrs, int port) {
        for (InetAddress addr : addrs) {
            try {
                socket.send(new DatagramPacket(reqBytes, reqBytes.length, addr, port));
            } catch (Exception ignored) {}
        }
    }

    private void parseResponse(DatagramPacket packet, Map<String, HostInfo> found) {
        String msg = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8).trim();
        // RC_DISCOVER_RESPONSE|<hostname>|<osCode>|<controlPort>
        String[] parts = msg.split("\\|");
        if (parts.length != 4 || !Protocol.DISCOVER_RESPONSE_PREFIX.equals(parts[0])) return;
        try {
            String hostname = parts[1];
            int osCode = Integer.parseInt(parts[2]);
            int controlPort = Integer.parseInt(parts[3]);
            InetAddress ip = packet.getAddress();
            found.put(ip.getHostAddress(), new HostInfo(hostname, ip, osCode, controlPort));
        } catch (Exception ignored) {}
    }

    private List<InetAddress> collectBroadcastAddresses() {
        List<InetAddress> result = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces.hasMoreElements()) {
                NetworkInterface iface = ifaces.nextElement();
                if (iface.isLoopback() || !iface.isUp()) continue;
                for (InterfaceAddress ia : iface.getInterfaceAddresses()) {
                    InetAddress bcast = ia.getBroadcast();
                    if (bcast != null) result.add(bcast);
                }
            }
        } catch (Exception ignored) {}
        return result;
    }
}
