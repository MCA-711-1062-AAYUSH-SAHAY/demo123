package com.remote.client;

import java.awt.event.KeyEvent;
import java.util.HashMap;
import java.util.Map;

/**
 * Converts a typed character into (vkCode, needsShift).
 *
 * Note on caps lock: the terminal/IME already applies caps lock and shift
 * before the byte reaches this program - e.g. with caps lock on, pressing
 * the "a" key delivers the character 'A', not 'a'. So we don't need any
 * special caps-lock logic here: we just look at whether the character we
 * received is upper/lower case (or a shifted symbol) and press Shift on
 * the remote PC accordingly. That's what makes capital letters show up
 * correctly on the controlled machine.
 *
 * Assumes a standard US QWERTY layout for symbol characters.
 */
public class KeyMapper {

    public static class Mapped {
        public final int vk;
        public final boolean shift;
        Mapped(int vk, boolean shift) { this.vk = vk; this.shift = shift; }
    }

    private static final Map<Character, Mapped> SYMBOLS = new HashMap<>();
    static {
        // unshifted symbols
        put('`', KeyEvent.VK_BACK_QUOTE, false);
        put('-', KeyEvent.VK_MINUS, false);
        put('=', KeyEvent.VK_EQUALS, false);
        put('[', KeyEvent.VK_OPEN_BRACKET, false);
        put(']', KeyEvent.VK_CLOSE_BRACKET, false);
        put('\\', KeyEvent.VK_BACK_SLASH, false);
        put(';', KeyEvent.VK_SEMICOLON, false);
        put('\'', KeyEvent.VK_QUOTE, false);
        put(',', KeyEvent.VK_COMMA, false);
        put('.', KeyEvent.VK_PERIOD, false);
        put('/', KeyEvent.VK_SLASH, false);
        // shifted symbols
        put('~', KeyEvent.VK_BACK_QUOTE, true);
        put('!', KeyEvent.VK_1, true);
        put('@', KeyEvent.VK_2, true);
        put('#', KeyEvent.VK_3, true);
        put('$', KeyEvent.VK_4, true);
        put('%', KeyEvent.VK_5, true);
        put('^', KeyEvent.VK_6, true);
        put('&', KeyEvent.VK_7, true);
        put('*', KeyEvent.VK_8, true);
        put('(', KeyEvent.VK_9, true);
        put(')', KeyEvent.VK_0, true);
        put('_', KeyEvent.VK_MINUS, true);
        put('+', KeyEvent.VK_EQUALS, true);
        put('{', KeyEvent.VK_OPEN_BRACKET, true);
        put('}', KeyEvent.VK_CLOSE_BRACKET, true);
        put('|', KeyEvent.VK_BACK_SLASH, true);
        put(':', KeyEvent.VK_SEMICOLON, true);
        put('"', KeyEvent.VK_QUOTE, true);
        put('<', KeyEvent.VK_COMMA, true);
        put('>', KeyEvent.VK_PERIOD, true);
        put('?', KeyEvent.VK_SLASH, true);
    }

    private static void put(char c, int vk, boolean shift) {
        SYMBOLS.put(c, new Mapped(vk, shift));
    }

    /** Returns null if the character has no known mapping. */
    public static Mapped map(char c) {
        if (c >= 'a' && c <= 'z') return new Mapped(KeyEvent.VK_A + (c - 'a'), false);
        if (c >= 'A' && c <= 'Z') return new Mapped(KeyEvent.VK_A + (c - 'A'), true);
        if (c >= '0' && c <= '9') return new Mapped(KeyEvent.VK_0 + (c - '0'), false);
        if (c == ' ') return new Mapped(KeyEvent.VK_SPACE, false);
        if (c == '\n' || c == '\r') return new Mapped(KeyEvent.VK_ENTER, false);
        if (c == '\t') return new Mapped(KeyEvent.VK_TAB, false);
        if (c == 127 || c == 8) return new Mapped(KeyEvent.VK_BACK_SPACE, false);
        if (c == 27) return new Mapped(KeyEvent.VK_ESCAPE, false);
        return SYMBOLS.get(c);
    }

    /** Maps a Ctrl+letter control byte (1-26) to the underlying VK_A.. code. */
    public static int controlByteToVk(int b) {
        return KeyEvent.VK_A + (b - 1);
    }
}
