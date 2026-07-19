package com.remote.server;

import java.io.*;
import java.nio.file.*;
import java.security.SecureRandom;
import java.util.Properties;

/**
 * Loads (or creates on first run) a small config file at:
 *   ~/.remote-control-server/config.properties
 *
 * Holds a random auth token so random devices on the LAN can't just
 * connect and take over your mouse/keyboard - only a client that knows
 * the token (you type it once on your phone) is accepted.
 */
public class ConfigManager {
    private final Path configDir;
    private final Path configFile;
    private final Properties props = new Properties();

    public ConfigManager() throws IOException {
        String home = System.getProperty("user.home");
        configDir = Paths.get(home, ".remote-control-server");
        configFile = configDir.resolve("config.properties");
        load();
    }

    private void load() throws IOException {
        if (!Files.exists(configDir)) {
            Files.createDirectories(configDir);
        }
        if (Files.exists(configFile)) {
            try (InputStream in = Files.newInputStream(configFile)) {
                props.load(in);
            }
        }
        boolean changed = false;
        if (props.getProperty("token") == null) {
            props.setProperty("token", generateToken());
            changed = true;
        }
        if (props.getProperty("controlPort") == null) {
            props.setProperty("controlPort", String.valueOf(Protocol.CONTROL_PORT));
            changed = true;
        }
        if (props.getProperty("discoveryPort") == null) {
            props.setProperty("discoveryPort", String.valueOf(Protocol.DISCOVERY_PORT));
            changed = true;
        }
        if (props.getProperty("mouseStep") == null) {
            props.setProperty("mouseStep", "12");
            changed = true;
        }
        if (changed) save();
    }

    private void save() throws IOException {
        try (OutputStream out = Files.newOutputStream(configFile)) {
            props.store(out, "Remote Control Server config - keep 'token' secret");
        }
    }

    private String generateToken() {
        SecureRandom rnd = new SecureRandom();
        byte[] bytes = new byte[6];
        rnd.nextBytes(bytes);
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format("%02X", b));
        return sb.toString();
    }

    public String getToken() {
        return props.getProperty("token");
    }

    public int getControlPort() {
        return Integer.parseInt(props.getProperty("controlPort"));
    }

    public int getDiscoveryPort() {
        return Integer.parseInt(props.getProperty("discoveryPort"));
    }

    public Path getConfigFile() {
        return configFile;
    }
}
