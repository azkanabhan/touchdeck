package com.touchkeymap;

import com.touchkeymap.win32.KeyCodeMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KeyCodeMapperTest {

    @Test
    void parsesCommonCombos() {
        List<Integer> codes = KeyCodeMapper.parseCombo("Ctrl+Shift+S");
        assertEquals(List.of(0x11, 0x10, (int) 'S'), codes);
    }

    @Test
    void parsesFunctionKeysAndNavigation() {
        assertEquals(0x7B, KeyCodeMapper.toVkCode("F12"));
        assertEquals(0x0D, KeyCodeMapper.toVkCode("Enter"));
        assertEquals(0x1B, KeyCodeMapper.toVkCode("ESC"));
    }

    @Test
    void throwsOnUnknownKey() {
        assertThrows(IllegalArgumentException.class, () -> KeyCodeMapper.toVkCode("NON_EXISTENT_KEY"));
    }
}
