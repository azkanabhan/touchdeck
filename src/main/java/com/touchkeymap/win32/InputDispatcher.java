package com.touchkeymap.win32;

import java.util.List;

/**
 * Abstraction for dispatching keyboard and mouse inputs to the OS.
 */
public interface InputDispatcher {

    enum MouseButton {
        LEFT, RIGHT, MIDDLE
    }

    record Point(int x, int y) {}

    void sendKeyCombo(List<Integer> vkCodes);

    void keyDown(int vkCode);

    void keyUp(int vkCode);

    void typeText(String text);

    void mouseClick(MouseButton button, int x, int y, boolean useCurrentCursor, int clickCount);

    Point getCursorPosition();
}
