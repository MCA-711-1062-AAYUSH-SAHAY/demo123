package com.remote.server;

import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

/**
 * Thin wrapper around java.awt.Robot that turns simple commands
 * ("move by dx,dy", "click left", "tap key X with shift") into actual
 * OS-level input events. Robot works the same way on Windows/macOS/Linux,
 * which is why the server doesn't need per-OS branches here.
 */
public class InputController {
    private final Robot robot;
    private final Rectangle screenBounds;

    public InputController() throws AWTException {
        if (GraphicsEnvironment.isHeadless()) {
            throw new AWTException("No display detected - this must run on a desktop session, not headless.");
        }
        robot = new Robot();
        robot.setAutoWaitForIdle(true);
        robot.setAutoDelay(2);
        screenBounds = new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
    }

    public synchronized void moveRelative(int dx, int dy) {
        PointerInfo pi = MouseInfo.getPointerInfo();
        Point p = (pi != null) ? pi.getLocation() : new Point(screenBounds.width / 2, screenBounds.height / 2);
        int x = clamp(p.x + dx, 0, screenBounds.width - 1);
        int y = clamp(p.y + dy, 0, screenBounds.height - 1);
        robot.mouseMove(x, y);
    }

    public synchronized void click(String button) {
        int mask = buttonMask(button);
        robot.mousePress(mask);
        robot.mouseRelease(mask);
    }

    public synchronized void buttonDown(String button) {
        robot.mousePress(buttonMask(button));
    }

    public synchronized void buttonUp(String button) {
        robot.mouseRelease(buttonMask(button));
    }

    public synchronized void scroll(int amount) {
        robot.mouseWheel(amount);
    }

    /** Press modifiers, tap the key, release modifiers - in the correct order. */
    public synchronized void tapKey(int vkCode, boolean shift, boolean ctrl, boolean alt, boolean meta) {
        if (shift) robot.keyPress(KeyEvent.VK_SHIFT);
        if (ctrl) robot.keyPress(KeyEvent.VK_CONTROL);
        if (alt) robot.keyPress(KeyEvent.VK_ALT);
        if (meta) robot.keyPress(KeyEvent.VK_META);

        robot.keyPress(vkCode);
        robot.keyRelease(vkCode);

        if (meta) robot.keyRelease(KeyEvent.VK_META);
        if (alt) robot.keyRelease(KeyEvent.VK_ALT);
        if (ctrl) robot.keyRelease(KeyEvent.VK_CONTROL);
        if (shift) robot.keyRelease(KeyEvent.VK_SHIFT);
    }

    private int buttonMask(String button) {
        switch (button) {
            case "L": return InputEvent.BUTTON1_DOWN_MASK; // left
            case "M": return InputEvent.BUTTON2_DOWN_MASK; // middle
            case "R": return InputEvent.BUTTON3_DOWN_MASK; // right
            default: return InputEvent.BUTTON1_DOWN_MASK;
        }
    }

    private int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
