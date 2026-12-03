package com.touchkeymap.win32;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.IntByReference;
import javafx.stage.Stage;

/**
 * Win32 window style helpers so touch overlay stages never steal keyboard focus
 * from the active target application.
 */
public final class Win32WindowHelper {

    private static final int WS_EX_TOPMOST = 0x00000008;
    private static final int WS_EX_TRANSPARENT = 0x00000020;
    private static final int WS_EX_TOOLWINDOW = 0x00000080;
    private static final int WS_EX_NOACTIVATE = 0x08000000;

    private static final int SWP_NOSIZE = 0x0001;
    private static final int SWP_NOMOVE = 0x0002;
    private static final int SWP_NOACTIVATE = 0x0010;
    private static final int SWP_FRAMECHANGED = 0x0020;

    private static final HWND HWND_TOPMOST = new HWND(Pointer.createConstant(-1));

    private Win32WindowHelper() {}

    /**
     * Configures a JavaFX Stage to stay topmost and never steal focus on touch/click.
     * Must be called after stage.show().
     */
    public static HWND applyNoActivateTopmost(Stage stage) {
        HWND hwnd = findWindowByTitleForCurrentProcess(stage.getTitle());
        if (hwnd == null) {
            return null;
        }
        int exStyle = User32.INSTANCE.GetWindowLong(hwnd, WinUser.GWL_EXSTYLE);
        int updated = exStyle | WS_EX_NOACTIVATE | WS_EX_TOPMOST | WS_EX_TOOLWINDOW;
        User32.INSTANCE.SetWindowLong(hwnd, WinUser.GWL_EXSTYLE, updated);
        User32.INSTANCE.SetWindowPos(
                hwnd,
                HWND_TOPMOST,
                0, 0, 0, 0,
                SWP_NOMOVE | SWP_NOSIZE | SWP_NOACTIVATE | SWP_FRAMECHANGED
        );
        return hwnd;
    }

    /**
     * Toggles WS_EX_TRANSPARENT so the entire overlay window passes mouse/touch through.
     */
    public static void setClickThrough(HWND hwnd, boolean clickThrough) {
        if (hwnd == null) {
            return;
        }
        int exStyle = User32.INSTANCE.GetWindowLong(hwnd, WinUser.GWL_EXSTYLE);
        int updated = clickThrough
                ? (exStyle | WS_EX_TRANSPARENT)
                : (exStyle & ~WS_EX_TRANSPARENT);
        User32.INSTANCE.SetWindowLong(hwnd, WinUser.GWL_EXSTYLE, updated);
    }

    public static HWND findWindowByTitleForCurrentProcess(String title) {
        if (title == null || title.isBlank()) {
            return null;
        }
        int currentPid = Kernel32.INSTANCE.GetCurrentProcessId();
        final HWND[] found = new HWND[1];
        User32.INSTANCE.EnumWindows((hwnd, data) -> {
            IntByReference pidRef = new IntByReference();
            User32.INSTANCE.GetWindowThreadProcessId(hwnd, pidRef);
            if (pidRef.getValue() == currentPid) {
                char[] buffer = new char[512];
                int len = User32.INSTANCE.GetWindowText(hwnd, buffer, buffer.length);
                String windowTitle = Native.toString(buffer).substring(0, Math.min(len, buffer.length));
                if (title.equals(windowTitle)) {
                    found[0] = hwnd;
                    return false;
                }
            }
            return true;
        }, null);
        return found[0];
    }
}
