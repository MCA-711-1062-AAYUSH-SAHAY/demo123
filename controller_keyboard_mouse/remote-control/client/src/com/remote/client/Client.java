package com.remote.client;

import java.io.*;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Scanner;

/**
 * Remote Control Client (run inside Termux).
 *
 * Flow:
 *   1. Scan the LAN for PCs running the Remote Control Server.
 *   2. Pick one, confirm its OS, connect + authenticate.
 *   3. Drop into a raw-terminal control loop with two regions:
 *        MOUSE mode    - arrow keys / wasd move the cursor, etc.
 *        KEYBOARD mode - (almost) every key you press is forwarded and typed
 *                        on the remote PC, including Shift for capitals.
 *      Ctrl+T switches region, Ctrl+Q quits, Ctrl+G shows help.
 */
public class Client {

    // Reserved local hotkeys (never forwarded to the remote PC)
    private static final int HOTKEY_QUIT = 17;   // Ctrl+Q
    private static final int HOTKEY_TOGGLE = 20; // Ctrl+T
    private static final int HOTKEY_HELP = 7;    // Ctrl+G

    private enum Mode { MOUSE, KEYBOARD }

    private Mode mode = Mode.MOUSE;
    private int mouseStep = 12;
    private boolean dragging = false;

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private final RawConsole console = new RawConsole();
    private int pendingByte = -1; // one-byte pushback buffer for ESC-sequence parsing

    public static void main(String[] args) throws Exception {
        new Client().start();
    }

    private void start() throws Exception {
        Scanner lineIn = new Scanner(System.in);

        System.out.println("Remote Control - controller_keyboard_mouse");
        System.out.println("scanning lan for hosts...");

        LanScanner scanner = new LanScanner();
        List<LanScanner.HostInfo> hosts = scanner.scan(Protocol.DISCOVERY_PORT, 2500);

        LanScanner.HostInfo selected = null;
        int chosenOsCode;

        if (hosts.isEmpty()) {
            System.out.println("No hosts found automatically.");
            System.out.print("Enter PC IP manually: ");
            String ip = lineIn.nextLine().trim();
            InetAddress addr = InetAddress.getByName(ip);
            selected = new LanScanner.HostInfo(ip, addr, -1, Protocol.CONTROL_PORT);
        } else {
            System.out.println();
            for (int i = 0; i < hosts.size(); i++) {
                LanScanner.HostInfo h = hosts.get(i);
                System.out.println("    * " + h.hostname + " @ " + h.ip.getHostAddress());
            }
            System.out.print("\nGive ip to remote into => ");
            String chosenIp = lineIn.nextLine().trim();
            for (LanScanner.HostInfo h : hosts) {
                if (h.ip.getHostAddress().equals(chosenIp)) {
                    selected = h;
                    break;
                }
            }
            if (selected == null) {
                // typed an IP not in the list - still allow it
                selected = new LanScanner.HostInfo(chosenIp, InetAddress.getByName(chosenIp), -1, Protocol.CONTROL_PORT);
            }
        }

        if (selected.osCode >= 0) {
            System.out.println("(detected OS: " + osName(selected.osCode) + ")");
            chosenOsCode = selected.osCode;
        } else {
            System.out.print("any idea (win:0,mac:1,lin:2) : ");
            chosenOsCode = Integer.parseInt(lineIn.nextLine().trim());
        }

        System.out.print("Enter auth token shown on the PC: ");
        String token = lineIn.nextLine().trim();

        connect(selected.ip.getHostAddress(), selected.controlPort, token);
        System.out.println("Connected to " + selected.hostname + " (" + osName(chosenOsCode) + "). Entering control mode.\n");

        runControlLoop();
    }

    private void connect(String ip, int port, String token) throws IOException {
        socket = new Socket(ip, port);
        in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
        out.println(Protocol.CMD_AUTH + ":" + token);
        String resp = in.readLine();
        if (!Protocol.RESP_OK.equals(resp)) {
            throw new IOException("connection rejected: " + resp);
        }
    }

    // ---------------------------------------------------------------
    // Control loop
    // ---------------------------------------------------------------

    private void runControlLoop() throws IOException {
        printHelp();
        console.enableRawMode();
        InputStream rawIn = System.in;
        try {
            while (true) {
                RawEvent ev = nextEvent(rawIn);
                if (ev == null) break; // stream closed

                if (ev.isByte && handleHotkey(ev.byteValue)) {
                    if (ev.byteValue == HOTKEY_QUIT) break;
                    continue;
                }

                if (mode == Mode.MOUSE) {
                    handleMouseEvent(ev);
                } else {
                    handleKeyboardEvent(ev);
                }
            }
        } finally {
            console.disableRawMode();
            try {
                out.println(Protocol.CMD_BYE);
                socket.close();
            } catch (Exception ignored) {}
            System.out.println("\nDisconnected.");
        }
    }

    /** Returns true and performs the action if `b` is a reserved hotkey. */
    private boolean handleHotkey(int b) {
        switch (b) {
            case HOTKEY_TOGGLE:
                mode = (mode == Mode.MOUSE) ? Mode.KEYBOARD : Mode.MOUSE;
                System.out.println("\n-- switched to " + mode + " region --");
                return true;
            case HOTKEY_HELP:
                printHelp();
                return true;
            case HOTKEY_QUIT:
                return true;
            default:
                return false;
        }
    }

    private void handleMouseEvent(RawEvent ev) {
        if (!ev.isByte) {
            switch (ev.arrow) {
                case UP: send(Protocol.CMD_MOVE + ":0:-" + mouseStep); break;
                case DOWN: send(Protocol.CMD_MOVE + ":0:" + mouseStep); break;
                case LEFT: send(Protocol.CMD_MOVE + ":-" + mouseStep + ":0"); break;
                case RIGHT: send(Protocol.CMD_MOVE + ":" + mouseStep + ":0"); break;
            }
            return;
        }
        int b = ev.byteValue;
        switch (b) {
            case 'w': send(Protocol.CMD_MOVE + ":0:-" + mouseStep); break;
            case 's': send(Protocol.CMD_MOVE + ":0:" + mouseStep); break;
            case 'a': send(Protocol.CMD_MOVE + ":-" + mouseStep + ":0"); break;
            case 'd': send(Protocol.CMD_MOVE + ":" + mouseStep + ":0"); break;
            case 'W': send(Protocol.CMD_MOVE + ":0:-" + (mouseStep * 3)); break;
            case 'S': send(Protocol.CMD_MOVE + ":0:" + (mouseStep * 3)); break;
            case 'A': send(Protocol.CMD_MOVE + ":-" + (mouseStep * 3) + ":0"); break;
            case 'D': send(Protocol.CMD_MOVE + ":" + (mouseStep * 3) + ":0"); break;
            case 13: case ' ': case 'f': send(Protocol.CMD_CLICK + ":L"); break; // left click
            case 'r': send(Protocol.CMD_CLICK + ":R"); break;                    // right click
            case 'm': send(Protocol.CMD_CLICK + ":M"); break;                    // middle click
            case ',': send(Protocol.CMD_SCROLL + ":-3"); break;                  // scroll up
            case '.': send(Protocol.CMD_SCROLL + ":3"); break;                   // scroll down
            case ']': case '+': mouseStep = Math.min(mouseStep + 4, 60); break;
            case '[': case '-': mouseStep = Math.max(mouseStep - 4, 2); break;
            case 'v':
                dragging = !dragging;
                send((dragging ? Protocol.CMD_DOWN : Protocol.CMD_UP) + ":L");
                break;
            default:
                break; // ignore anything else while in mouse mode
        }
    }

    private void handleKeyboardEvent(RawEvent ev) {
        if (!ev.isByte) {
            int vk;
            switch (ev.arrow) {
                case UP: vk = java.awt.event.KeyEvent.VK_UP; break;
                case DOWN: vk = java.awt.event.KeyEvent.VK_DOWN; break;
                case LEFT: vk = java.awt.event.KeyEvent.VK_LEFT; break;
                default: vk = java.awt.event.KeyEvent.VK_RIGHT; break;
            }
            sendKey(vk, false, false, false, false);
            return;
        }

        int b = ev.byteValue;

        // Ctrl+<letter> (bytes 1-26, excluding the reserved hotkeys already handled)
        if (b >= 1 && b <= 26) {
            int vk = KeyMapper.controlByteToVk(b);
            sendKey(vk, false, true, false, false);
            return;
        }

        KeyMapper.Mapped m = KeyMapper.map((char) b);
        if (m != null) {
            sendKey(m.vk, m.shift, false, false, false);
        }
        // characters we don't recognize are silently dropped
    }

    private void sendKey(int vk, boolean shift, boolean ctrl, boolean alt, boolean meta) {
        send(Protocol.CMD_KEY + ":" + vk + ":" + (shift ? 1 : 0) + ":" + (ctrl ? 1 : 0)
                + ":" + (alt ? 1 : 0) + ":" + (meta ? 1 : 0));
    }

    private void send(String line) {
        out.println(line);
    }

    // ---------------------------------------------------------------
    // Raw byte / escape-sequence reading
    // ---------------------------------------------------------------

    private enum Arrow { UP, DOWN, LEFT, RIGHT }

    private static class RawEvent {
        boolean isByte;
        int byteValue;
        Arrow arrow;
        static RawEvent ofByte(int b) { RawEvent e = new RawEvent(); e.isByte = true; e.byteValue = b; return e; }
        static RawEvent ofArrow(Arrow a) { RawEvent e = new RawEvent(); e.isByte = false; e.arrow = a; return e; }
    }

    private int readRaw(InputStream in) throws IOException {
        if (pendingByte != -1) {
            int b = pendingByte;
            pendingByte = -1;
            return b;
        }
        return in.read();
    }

    /** Reads one logical input event, transparently decoding arrow-key escape sequences. */
    private RawEvent nextEvent(InputStream in) throws IOException {
        int b = readRaw(in);
        if (b == -1) return null;
        if (b != 27) return RawEvent.ofByte(b);

        // Possible escape sequence - peek for "[" then direction byte, with short timeouts.
        sleepQuiet(15);
        if (!hasMore(in)) return RawEvent.ofByte(27); // lone ESC
        int b2 = readRaw(in);
        if (b2 != '[') {
            pendingByte = b2; // not an arrow sequence, replay this byte next time
            return RawEvent.ofByte(27);
        }
        sleepQuiet(10);
        if (!hasMore(in)) return RawEvent.ofByte(27);
        int b3 = readRaw(in);
        switch (b3) {
            case 'A': return RawEvent.ofArrow(Arrow.UP);
            case 'B': return RawEvent.ofArrow(Arrow.DOWN);
            case 'C': return RawEvent.ofArrow(Arrow.RIGHT);
            case 'D': return RawEvent.ofArrow(Arrow.LEFT);
            default: return RawEvent.ofByte(27); // unrecognized escape sequence, drop it
        }
    }

    private boolean hasMore(InputStream in) throws IOException {
        return pendingByte != -1 || in.available() > 0;
    }

    private void sleepQuiet(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }

    // ---------------------------------------------------------------

    private void printHelp() {
        System.out.println("=================================================");
        System.out.println(" Current region: " + mode);
        System.out.println(" Ctrl+T = switch MOUSE <-> KEYBOARD region");
        System.out.println(" Ctrl+G = show this help     Ctrl+Q = quit");
        System.out.println();
        System.out.println(" MOUSE region:");
        System.out.println("   arrows / wasd   = move cursor   (Shift = move faster)");
        System.out.println("   Enter/space/f   = left click      r = right click   m = middle click");
        System.out.println("   , / .           = scroll up/down  [ / ] = mouse speed -/+");
        System.out.println("   v               = toggle left-button drag (move while held)");
        System.out.println(" KEYBOARD region:");
        System.out.println("   type normally - every character is sent to the PC,");
        System.out.println("   including Enter/Backspace/Tab/Esc/arrows and Ctrl+<letter>.");
        System.out.println("=================================================");
    }

    private String osName(int code) {
        switch (code) {
            case Protocol.OS_WINDOWS: return "Windows";
            case Protocol.OS_MAC: return "macOS";
            case Protocol.OS_LINUX: return "Linux";
            default: return "Unknown";
        }
    }
}
