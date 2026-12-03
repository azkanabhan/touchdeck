package com.touchkeymap.win32;

import com.sun.jna.platform.win32.BaseTSD;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.DWORD;
import com.sun.jna.platform.win32.WinDef.LONG;
import com.sun.jna.platform.win32.WinDef.POINT;
import com.sun.jna.platform.win32.WinDef.WORD;
import com.sun.jna.platform.win32.WinUser;

import java.util.ArrayList;
import java.util.List;

/**
 * Win32 SendInput-based keyboard and mouse dispatcher.
 */
public final class Win32InputDispatcher implements InputDispatcher {

    private static final int KEYEVENTF_EXTENDEDKEY = 0x0001;
    private static final int KEYEVENTF_KEYUP = 0x0002;
    private static final int KEYEVENTF_UNICODE = 0x0004;

    private static final int MOUSEEVENTF_MOVE = 0x0001;
    private static final int MOUSEEVENTF_LEFTDOWN = 0x0002;
    private static final int MOUSEEVENTF_LEFTUP = 0x0004;
    private static final int MOUSEEVENTF_RIGHTDOWN = 0x0008;
    private static final int MOUSEEVENTF_RIGHTUP = 0x0010;
    private static final int MOUSEEVENTF_MIDDLEDOWN = 0x0020;
    private static final int MOUSEEVENTF_MIDDLEUP = 0x0040;
    private static final int MOUSEEVENTF_VIRTUALDESK = 0x4000;
    private static final int MOUSEEVENTF_ABSOLUTE = 0x8000;

    private static final int SM_XVIRTUALSCREEN = 76;
    private static final int SM_YVIRTUALSCREEN = 77;
    private static final int SM_CXVIRTUALSCREEN = 78;
    private static final int SM_CYVIRTUALSCREEN = 79;

    @Override
    public void sendKeyCombo(List<Integer> vkCodes) {
        if (vkCodes == null || vkCodes.isEmpty()) {
            return;
        }
        List<WinUser.INPUT> events = new ArrayList<>();
        // Press all keys in order
        for (int vk : vkCodes) {
            events.add(buildKeyInput(vk, false));
        }
        // Release in reverse order
        for (int i = vkCodes.size() - 1; i >= 0; i--) {
            events.add(buildKeyInput(vkCodes.get(i), true));
        }
        dispatchInputs(events);
    }

    @Override
    public void keyDown(int vkCode) {
        dispatchInputs(List.of(buildKeyInput(vkCode, false)));
    }

    @Override
    public void keyUp(int vkCode) {
        dispatchInputs(List.of(buildKeyInput(vkCode, true)));
    }

    @Override
    public void typeText(String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        List<WinUser.INPUT> events = new ArrayList<>(text.length() * 2);
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            events.add(buildUnicodeInput(ch, false));
            events.add(buildUnicodeInput(ch, true));
        }
        dispatchInputs(events);
    }

    @Override
    public void mouseClick(MouseButton button, int x, int y, boolean useCurrentCursor, int clickCount) {
        int count = Math.max(1, clickCount);

        if (!useCurrentCursor) {
            User32.INSTANCE.SetCursorPos(x, y);
            sleepQuietly(15);
        }

        int downFlag;
        int upFlag;
        switch (button) {
            case RIGHT -> {
                downFlag = MOUSEEVENTF_RIGHTDOWN;
                upFlag = MOUSEEVENTF_RIGHTUP;
            }
            case MIDDLE -> {
                downFlag = MOUSEEVENTF_MIDDLEDOWN;
                upFlag = MOUSEEVENTF_MIDDLEUP;
            }
            default -> {
                downFlag = MOUSEEVENTF_LEFTDOWN;
                upFlag = MOUSEEVENTF_LEFTUP;
            }
        }

        for (int i = 0; i < count; i++) {
            dispatchInputs(List.of(buildMouseButton(downFlag)));
            sleepQuietly(25);
            dispatchInputs(List.of(buildMouseButton(upFlag)));
            if (i + 1 < count) {
                sleepQuietly(35);
            }
        }
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public Point getCursorPosition() {
        POINT pt = new POINT();
        User32.INSTANCE.GetCursorPos(pt);
        return new Point(pt.x, pt.y);
    }

    private WinUser.INPUT buildKeyInput(int vkCode, boolean keyUp) {
        WinUser.INPUT input = new WinUser.INPUT();
        input.type = new DWORD(WinUser.INPUT.INPUT_KEYBOARD);
        input.input.setType("ki");
        input.input.ki.wVk = new WORD(vkCode);
        input.input.ki.wScan = new WORD(0);
        int flags = keyUp ? KEYEVENTF_KEYUP : 0;
        if (KeyCodeMapper.isExtendedKey(vkCode)) {
            flags |= KEYEVENTF_EXTENDEDKEY;
        }
        input.input.ki.dwFlags = new DWORD(flags);
        input.input.ki.time = new DWORD(0);
        input.input.ki.dwExtraInfo = new BaseTSD.ULONG_PTR(0);
        return input;
    }

    private WinUser.INPUT buildUnicodeInput(char ch, boolean keyUp) {
        WinUser.INPUT input = new WinUser.INPUT();
        input.type = new DWORD(WinUser.INPUT.INPUT_KEYBOARD);
        input.input.setType("ki");
        input.input.ki.wVk = new WORD(0);
        input.input.ki.wScan = new WORD(ch);
        int flags = KEYEVENTF_UNICODE | (keyUp ? KEYEVENTF_KEYUP : 0);
        input.input.ki.dwFlags = new DWORD(flags);
        input.input.ki.time = new DWORD(0);
        input.input.ki.dwExtraInfo = new BaseTSD.ULONG_PTR(0);
        return input;
    }

    private WinUser.INPUT buildMouseMoveAbsolute(int x, int y) {
        int vx = User32.INSTANCE.GetSystemMetrics(SM_XVIRTUALSCREEN);
        int vy = User32.INSTANCE.GetSystemMetrics(SM_YVIRTUALSCREEN);
        int vw = Math.max(1, User32.INSTANCE.GetSystemMetrics(SM_CXVIRTUALSCREEN));
        int vh = Math.max(1, User32.INSTANCE.GetSystemMetrics(SM_CYVIRTUALSCREEN));

        int normX = (int) Math.round(((x - vx) * 65535.0) / Math.max(1, vw - 1));
        int normY = (int) Math.round(((y - vy) * 65535.0) / Math.max(1, vh - 1));

        WinUser.INPUT input = new WinUser.INPUT();
        input.type = new DWORD(WinUser.INPUT.INPUT_MOUSE);
        input.input.setType("mi");
        input.input.mi.dx = new LONG(normX);
        input.input.mi.dy = new LONG(normY);
        input.input.mi.mouseData = new DWORD(0);
        input.input.mi.dwFlags = new DWORD(MOUSEEVENTF_MOVE | MOUSEEVENTF_ABSOLUTE | MOUSEEVENTF_VIRTUALDESK);
        input.input.mi.time = new DWORD(0);
        input.input.mi.dwExtraInfo = new BaseTSD.ULONG_PTR(0);
        return input;
    }

    private WinUser.INPUT buildMouseButton(int flag) {
        WinUser.INPUT input = new WinUser.INPUT();
        input.type = new DWORD(WinUser.INPUT.INPUT_MOUSE);
        input.input.setType("mi");
        input.input.mi.dx = new LONG(0);
        input.input.mi.dy = new LONG(0);
        input.input.mi.mouseData = new DWORD(0);
        input.input.mi.dwFlags = new DWORD(flag);
        input.input.mi.time = new DWORD(0);
        input.input.mi.dwExtraInfo = new BaseTSD.ULONG_PTR(0);
        return input;
    }

    private void dispatchInputs(List<WinUser.INPUT> events) {
        if (events.isEmpty()) {
            return;
        }
        WinUser.INPUT[] array = (WinUser.INPUT[]) new WinUser.INPUT().toArray(events.size());
        for (int i = 0; i < events.size(); i++) {
            WinUser.INPUT src = events.get(i);
            WinUser.INPUT dst = array[i];
            dst.type = src.type;
            if (src.type.intValue() == WinUser.INPUT.INPUT_KEYBOARD) {
                dst.input.setType("ki");
                dst.input.ki.wVk = src.input.ki.wVk;
                dst.input.ki.wScan = src.input.ki.wScan;
                dst.input.ki.dwFlags = src.input.ki.dwFlags;
                dst.input.ki.time = src.input.ki.time;
                dst.input.ki.dwExtraInfo = src.input.ki.dwExtraInfo;
            } else {
                dst.input.setType("mi");
                dst.input.mi.dx = src.input.mi.dx;
                dst.input.mi.dy = src.input.mi.dy;
                dst.input.mi.mouseData = src.input.mi.mouseData;
                dst.input.mi.dwFlags = src.input.mi.dwFlags;
                dst.input.mi.time = src.input.mi.time;
                dst.input.mi.dwExtraInfo = src.input.mi.dwExtraInfo;
            }
        }
        User32.INSTANCE.SendInput(new DWORD(array.length), array, array[0].size());
    }
}
