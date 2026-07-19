package com.remote.client;

import java.io.IOException;
import java.io.InputStream;

/**
 * Puts the Termux/Linux terminal into "raw" mode so we can read every
 * keystroke the instant it's pressed (no Enter, no local echo) using the
 * `stty` utility, which is what makes this feel like a live keyboard/mouse
 * controller instead of a line-based chat.
 *
 * Falls back gracefully (with a warning) if `stty` isn't available, e.g.
 * when run from an IDE console instead of a real terminal.
 */
public class RawConsole {
    private boolean rawModeActive = false;
    private boolean sttyAvailable = true;

    public void enableRawMode() {
        try {
            runStty("raw", "-echo");
            rawModeActive = true;
        } catch (Exception e) {
            sttyAvailable = false;
            System.err.println("[console] could not enable raw mode (" + e.getMessage()
                    + ") - falling back to line input, press Enter after commands.");
        }
    }

    public void disableRawMode() {
        if (!rawModeActive) return;
        try {
            runStty("sane");
        } catch (Exception ignored) {
        } finally {
            rawModeActive = false;
        }
    }

    public boolean isRawModeActive() {
        return rawModeActive;
    }

    private void runStty(String... sttyArgs) throws IOException, InterruptedException {
        StringBuilder cmd = new StringBuilder("stty ");
        for (String a : sttyArgs) cmd.append(a).append(' ');
        cmd.append("< /dev/tty");
        ProcessBuilder pb = new ProcessBuilder("/bin/sh", "-c", cmd.toString());
        pb.redirectErrorStream(true);
        Process p = pb.start();
        int code = p.waitFor();
        if (code != 0) throw new IOException("stty exited with code " + code);
    }

    /** Reads a single raw byte from stdin, or -1 on EOF/close. */
    public int readByte(InputStream in) throws IOException {
        return in.read();
    }

    public boolean isSttyAvailable() {
        return sttyAvailable;
    }
}
