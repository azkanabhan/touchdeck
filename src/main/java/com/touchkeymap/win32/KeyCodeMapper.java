package com.touchkeymap.win32;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Maps human-readable key names (e.g. "CTRL", "SHIFT", "F5", "A") to Win32 Virtual-Key codes.
 */
public final class KeyCodeMapper {

    private static final Map<String, Integer> NAME_TO_VK = new LinkedHashMap<>();

    static {
        // Modifiers
        NAME_TO_VK.put("CTRL", 0x11);      // VK_CONTROL
        NAME_TO_VK.put("CONTROL", 0x11);
        NAME_TO_VK.put("LCTRL", 0xA2);
        NAME_TO_VK.put("RCTRL", 0xA3);
        NAME_TO_VK.put("SHIFT", 0x10);     // VK_SHIFT
        NAME_TO_VK.put("LSHIFT", 0xA0);
        NAME_TO_VK.put("RSHIFT", 0xA1);
        NAME_TO_VK.put("ALT", 0x12);       // VK_MENU
        NAME_TO_VK.put("LALT", 0xA4);
        NAME_TO_VK.put("RALT", 0xA5);
        NAME_TO_VK.put("WIN", 0x5B);       // VK_LWIN
        NAME_TO_VK.put("LWIN", 0x5B);
        NAME_TO_VK.put("RWIN", 0x5C);

        // Navigation & Editing
        NAME_TO_VK.put("ENTER", 0x0D);
        NAME_TO_VK.put("RETURN", 0x0D);
        NAME_TO_VK.put("TAB", 0x09);
        NAME_TO_VK.put("SPACE", 0x20);
        NAME_TO_VK.put("BACKSPACE", 0x08);
        NAME_TO_VK.put("ESC", 0x1B);
        NAME_TO_VK.put("ESCAPE", 0x1B);
        NAME_TO_VK.put("DELETE", 0x2E);
        NAME_TO_VK.put("DEL", 0x2E);
        NAME_TO_VK.put("INSERT", 0x2D);
        NAME_TO_VK.put("HOME", 0x24);
        NAME_TO_VK.put("END", 0x23);
        NAME_TO_VK.put("PAGEUP", 0x21);
        NAME_TO_VK.put("PGUP", 0x21);
        NAME_TO_VK.put("PAGEDOWN", 0x22);
        NAME_TO_VK.put("PGDN", 0x22);
        NAME_TO_VK.put("UP", 0x26);
        NAME_TO_VK.put("DOWN", 0x28);
        NAME_TO_VK.put("LEFT", 0x25);
        NAME_TO_VK.put("RIGHT", 0x27);
        NAME_TO_VK.put("CAPSLOCK", 0x14);
        NAME_TO_VK.put("PRINTSCREEN", 0x2C);

        // Function keys F1-F24
        for (int i = 1; i <= 24; i++) {
            NAME_TO_VK.put("F" + i, 0x6F + i);
        }

        // Digits 0-9
        for (char c = '0'; c <= '9'; c++) {
            NAME_TO_VK.put(String.valueOf(c), (int) c);
        }

        // Letters A-Z
        for (char c = 'A'; c <= 'Z'; c++) {
            NAME_TO_VK.put(String.valueOf(c), (int) c);
        }

        // Common punctuation
        NAME_TO_VK.put(";", 0xBA);
        NAME_TO_VK.put("=", 0xBB);
        NAME_TO_VK.put(",", 0xBC);
        NAME_TO_VK.put("-", 0xBD);
        NAME_TO_VK.put(".", 0xBE);
        NAME_TO_VK.put("/", 0xBF);
        NAME_TO_VK.put("`", 0xC0);
        NAME_TO_VK.put("[", 0xDB);
        NAME_TO_VK.put("\\", 0xDC);
        NAME_TO_VK.put("]", 0xDD);
        NAME_TO_VK.put("'", 0xDE);
    }

    private KeyCodeMapper() {}

    public static int toVkCode(String keyName) {
        if (keyName == null || keyName.isBlank()) {
            throw new IllegalArgumentException("Key name cannot be blank");
        }
        String normalized = keyName.trim().toUpperCase(Locale.ROOT);
        Integer vk = NAME_TO_VK.get(normalized);
        if (vk != null) {
            return vk;
        }
        if (normalized.startsWith("0X")) {
            return Integer.parseInt(normalized.substring(2), 16);
        }
        throw new IllegalArgumentException("Unknown key name: " + keyName);
    }

    /**
     * Parses a combo string like "Ctrl+Shift+S" into a list of Win32 VK codes.
     */
    public static List<Integer> parseCombo(String combo) {
        if (combo == null || combo.isBlank()) {
            return List.of();
        }
        String[] parts = combo.split("\\+");
        List<Integer> codes = new ArrayList<>(parts.length);
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                codes.add(toVkCode(trimmed));
            }
        }
        return codes;
    }

    public static boolean isModifierVk(int vkCode) {
        return vkCode == 0x10 || vkCode == 0x11 || vkCode == 0x12
                || vkCode == 0x5B || vkCode == 0x5C
                || (vkCode >= 0xA0 && vkCode <= 0xA5);
    }

    public static boolean isExtendedKey(int vkCode) {
        return vkCode == KeyEvent.VK_INSERT
                || vkCode == KeyEvent.VK_DELETE
                || vkCode == KeyEvent.VK_HOME
                || vkCode == KeyEvent.VK_END
                || vkCode == KeyEvent.VK_PAGE_UP
                || vkCode == KeyEvent.VK_PAGE_DOWN
                || vkCode == KeyEvent.VK_UP
                || vkCode == KeyEvent.VK_DOWN
                || vkCode == KeyEvent.VK_LEFT
                || vkCode == KeyEvent.VK_RIGHT
                || vkCode == 0x5B || vkCode == 0x5C;
    }
}
