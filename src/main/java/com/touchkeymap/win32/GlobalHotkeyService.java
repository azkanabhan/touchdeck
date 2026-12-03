package com.touchkeymap.win32;

import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinUser;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Registers global Win32 hotkeys for system controls (F12 Stop, Ctrl+Alt+P Pause)
 * as well as user-defined per-button trigger hotkeys (e.g. "M", "I", "F1", "Ctrl+1").
 */
public final class GlobalHotkeyService implements AutoCloseable {

    public static final int HOTKEY_STOP_ALL = 1;
    public static final int HOTKEY_PAUSE_RESUME = 2;
    private static final int BUTTON_HOTKEY_BASE_ID = 100;

    private static final int WM_APP_RELOAD_HOTKEYS = WinUser.WM_USER + 42;

    private static final int MOD_ALT = 0x0001;
    private static final int MOD_CONTROL = 0x0002;
    private static final int MOD_SHIFT = 0x0004;
    private static final int MOD_WIN = 0x0008;
    private static final int MOD_NOREPEAT = 0x4000;

    private static final int VK_F12 = 0x7B;
    private static final int VK_P = 0x50;

    private final Runnable onStopAll;
    private final Runnable onPauseResume;
    private final Consumer<String> onButtonHotkey;

    private volatile int nativeThreadId = -1;
    private Thread thread;

    private final Map<String, String> desiredButtonHotkeys = new ConcurrentHashMap<>();
    private final Map<Integer, String> registeredIdToButtonId = new HashMap<>();
    private volatile boolean buttonHotkeysEnabled = true;

    public GlobalHotkeyService(
            Runnable onStopAll,
            Runnable onPauseResume,
            Consumer<String> onButtonHotkey
    ) {
        this.onStopAll = onStopAll;
        this.onPauseResume = onPauseResume;
        this.onButtonHotkey = onButtonHotkey;
    }

    public void start() {
        if (thread != null && thread.isAlive()) {
            return;
        }
        thread = new Thread(this::runMessageLoop, "GlobalHotkeyThread");
        thread.setDaemon(true);
        thread.start();
    }

    public void setButtonHotkeys(Map<String, String> buttonIdToHotkey) {
        desiredButtonHotkeys.clear();
        if (buttonIdToHotkey != null) {
            buttonIdToHotkey.forEach((id, hk) -> {
                if (hk != null && !hk.isBlank()) {
                    desiredButtonHotkeys.put(id, hk.trim());
                }
            });
        }
        requestReload();
    }

    public void setButtonHotkeysEnabled(boolean enabled) {
        this.buttonHotkeysEnabled = enabled;
        requestReload();
    }

    private void requestReload() {
        if (nativeThreadId > 0) {
            User32.INSTANCE.PostThreadMessage(nativeThreadId, WM_APP_RELOAD_HOTKEYS, null, null);
        }
    }

    private void runMessageLoop() {
        nativeThreadId = Kernel32.INSTANCE.GetCurrentThreadId();
        User32.INSTANCE.RegisterHotKey(null, HOTKEY_STOP_ALL, MOD_NOREPEAT, VK_F12);
        User32.INSTANCE.RegisterHotKey(null, HOTKEY_PAUSE_RESUME, MOD_CONTROL | MOD_ALT | MOD_NOREPEAT, VK_P);
        reloadButtonHotkeys();

        WinUser.MSG msg = new WinUser.MSG();
        while (User32.INSTANCE.GetMessage(msg, null, 0, 0) > 0) {
            if (msg.message == WM_APP_RELOAD_HOTKEYS) {
                reloadButtonHotkeys();
            } else if (msg.message == WinUser.WM_HOTKEY) {
                int id = msg.wParam.intValue();
                if (id == HOTKEY_STOP_ALL && onStopAll != null) {
                    onStopAll.run();
                } else if (id == HOTKEY_PAUSE_RESUME && onPauseResume != null) {
                    onPauseResume.run();
                } else {
                    String buttonId = registeredIdToButtonId.get(id);
                    if (buttonId != null && onButtonHotkey != null) {
                        onButtonHotkey.accept(buttonId);
                    }
                }
            }
        }

        unregisterButtonHotkeys();
        User32.INSTANCE.UnregisterHotKey(null, HOTKEY_STOP_ALL);
        User32.INSTANCE.UnregisterHotKey(null, HOTKEY_PAUSE_RESUME);
    }

    private void unregisterButtonHotkeys() {
        for (int id : registeredIdToButtonId.keySet()) {
            User32.INSTANCE.UnregisterHotKey(null, id);
        }
        registeredIdToButtonId.clear();
    }

    private void reloadButtonHotkeys() {
        unregisterButtonHotkeys();
        if (!buttonHotkeysEnabled) {
            return;
        }
        int nextId = BUTTON_HOTKEY_BASE_ID;
        for (Map.Entry<String, String> entry : desiredButtonHotkeys.entrySet()) {
            try {
                List<Integer> codes = KeyCodeMapper.parseCombo(entry.getValue());
                if (codes.isEmpty()) {
                    continue;
                }
                int mods = MOD_NOREPEAT;
                int mainVk = -1;
                for (int vk : codes) {
                    if (vk == 0x11 || vk == 0xA2 || vk == 0xA3) {
                        mods |= MOD_CONTROL;
                    } else if (vk == 0x10 || vk == 0xA0 || vk == 0xA1) {
                        mods |= MOD_SHIFT;
                    } else if (vk == 0x12 || vk == 0xA4 || vk == 0xA5) {
                        mods |= MOD_ALT;
                    } else if (vk == 0x5B || vk == 0x5C) {
                        mods |= MOD_WIN;
                    } else {
                        mainVk = vk;
                    }
                }
                if (mainVk != -1) {
                    if (User32.INSTANCE.RegisterHotKey(null, nextId, mods, mainVk)) {
                        registeredIdToButtonId.put(nextId, entry.getKey());
                        nextId++;
                    }
                }
            } catch (Exception ignored) {
                // Skip invalid hotkey syntax
            }
        }
    }

    @Override
    public void close() {
        if (nativeThreadId > 0) {
            User32.INSTANCE.PostThreadMessage(nativeThreadId, WinUser.WM_QUIT, null, null);
        }
    }
}
