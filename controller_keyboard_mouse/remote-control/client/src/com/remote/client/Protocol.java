package com.remote.client;

/**
 * Shared wire protocol between the PC server and the Termux console client.
 * IMPORTANT: keep this file identical to client/src/com/remote/client/Protocol.java
 * if you ever change it.
 *
 * Discovery (UDP, broadcast):
 *   client -> server : "RC_DISCOVER_REQUEST"
 *   server -> client : "RC_DISCOVER_RESPONSE|<hostname>|<osCode>|<controlPort>"
 *      osCode: 0=windows, 1=mac, 2=linux
 *
 * Control (TCP, line-delimited UTF-8 text, one command per line):
 *   AUTH:<token>                                   -> OK | AUTH_FAIL | BUSY
 *   MOVE:<dx>:<dy>                                  (relative mouse move)
 *   CLICK:<L|R|M>                                   (click and release)
 *   DOWN:<L|R|M>  / UP:<L|R|M>                       (press / release, for drag)
 *   SCROLL:<amount>                                  (+down / -up notches)
 *   KEY:<vkCode>:<shift0|1>:<ctrl0|1>:<alt0|1>:<meta0|1>   (tap a key with modifiers)
 *   PING                                             -> PONG
 *   BYE                                              (clean disconnect)
 */
public final class Protocol {
    private Protocol() {}

    public static final int DISCOVERY_PORT = 47001;
    public static final int CONTROL_PORT = 47002;

    public static final String DISCOVER_REQUEST = "RC_DISCOVER_REQUEST";
    public static final String DISCOVER_RESPONSE_PREFIX = "RC_DISCOVER_RESPONSE";

    public static final String CMD_AUTH = "AUTH";
    public static final String CMD_MOVE = "MOVE";
    public static final String CMD_CLICK = "CLICK";
    public static final String CMD_DOWN = "DOWN";
    public static final String CMD_UP = "UP";
    public static final String CMD_SCROLL = "SCROLL";
    public static final String CMD_KEY = "KEY";
    public static final String CMD_PING = "PING";
    public static final String CMD_BYE = "BYE";

    public static final String RESP_OK = "OK";
    public static final String RESP_PONG = "PONG";
    public static final String RESP_AUTH_FAIL = "AUTH_FAIL";
    public static final String RESP_BUSY = "BUSY";

    public static final int OS_WINDOWS = 0;
    public static final int OS_MAC = 1;
    public static final int OS_LINUX = 2;

    public static int detectLocalOsCode() {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) return OS_WINDOWS;
        if (os.contains("mac") || os.contains("darwin")) return OS_MAC;
        return OS_LINUX;
    }
}
