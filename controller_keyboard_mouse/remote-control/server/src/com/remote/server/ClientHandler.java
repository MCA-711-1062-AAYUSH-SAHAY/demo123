package com.remote.server;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Runs on its own thread per incoming TCP connection. Only one connection
 * is allowed to be "active" (in control) at a time - everyone else gets
 * BUSY - so two phones can't fight over the mouse.
 */
public class ClientHandler implements Runnable {
    private final Socket socket;
    private final InputController input;
    private final String expectedToken;
    private final AtomicBoolean controllerOccupied; // shared flag across all handlers

    public ClientHandler(Socket socket, InputController input, String expectedToken, AtomicBoolean controllerOccupied) {
        this.socket = socket;
        this.input = input;
        this.expectedToken = expectedToken;
        this.controllerOccupied = controllerOccupied;
    }

    @Override
    public void run() {
        String remote = socket.getRemoteSocketAddress().toString();
        boolean tookSlot = false;
        try (
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)
        ) {
            String first = in.readLine();
            if (first == null) return;

            if (!first.startsWith(Protocol.CMD_AUTH + ":")) {
                out.println(Protocol.RESP_AUTH_FAIL);
                return;
            }
            String token = first.substring((Protocol.CMD_AUTH + ":").length()).trim();
            if (!token.equals(expectedToken)) {
                System.out.println("[control] rejected bad token from " + remote);
                out.println(Protocol.RESP_AUTH_FAIL);
                return;
            }

            if (!controllerOccupied.compareAndSet(false, true)) {
                out.println(Protocol.RESP_BUSY);
                return;
            }
            tookSlot = true;

            out.println(Protocol.RESP_OK);
            System.out.println("[control] " + remote + " connected and authenticated");

            String line;
            while ((line = in.readLine()) != null) {
                if (!handle(line, out)) break;
            }
        } catch (IOException e) {
            // connection dropped - normal when phone disconnects
        } finally {
            if (tookSlot) controllerOccupied.set(false);
            try { socket.close(); } catch (IOException ignored) {}
            System.out.println("[control] " + remote + " disconnected");
        }
    }

    /** Returns false to end the loop (BYE / fatal parse error). */
    private boolean handle(String line, PrintWriter out) {
        if (line.isEmpty()) return true;
        String[] parts = line.split(":");
        String cmd = parts[0];
        try {
            switch (cmd) {
                case Protocol.CMD_PING:
                    out.println(Protocol.RESP_PONG);
                    break;
                case Protocol.CMD_MOVE:
                    input.moveRelative(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
                    break;
                case Protocol.CMD_CLICK:
                    input.click(parts[1]);
                    break;
                case Protocol.CMD_DOWN:
                    input.buttonDown(parts[1]);
                    break;
                case Protocol.CMD_UP:
                    input.buttonUp(parts[1]);
                    break;
                case Protocol.CMD_SCROLL:
                    input.scroll(Integer.parseInt(parts[1]));
                    break;
                case Protocol.CMD_KEY:
                    int vk = Integer.parseInt(parts[1]);
                    boolean shift = "1".equals(parts[2]);
                    boolean ctrl = "1".equals(parts[3]);
                    boolean alt = "1".equals(parts[4]);
                    boolean meta = "1".equals(parts[5]);
                    input.tapKey(vk, shift, ctrl, alt, meta);
                    break;
                case Protocol.CMD_BYE:
                    return false;
                default:
                    // unknown command - ignore, keep connection alive
                    break;
            }
        } catch (Exception e) {
            System.err.println("[control] bad command '" + line + "': " + e.getMessage());
        }
        return true;
    }
}
