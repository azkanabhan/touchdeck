package com.touchkeymap.win32;

import com.sun.jna.Native;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HDC;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;

import java.nio.file.Path;

/**
 * Inspects foreground window identity and screen pixel colors for conditional macro triggers.
 */
public final class ScreenConditionHelper {

    private interface Gdi32Ext extends StdCallLibrary {
        Gdi32Ext INSTANCE = Native.load("gdi32", Gdi32Ext.class, W32APIOptions.DEFAULT_OPTIONS);
        int GetPixel(HDC hdc, int x, int y);
    }

    private interface Kernel32Ext extends StdCallLibrary {
        Kernel32Ext INSTANCE = Native.load("kernel32", Kernel32Ext.class, W32APIOptions.DEFAULT_OPTIONS);
        boolean QueryFullProcessImageNameW(WinNT.HANDLE hProcess, int dwFlags, char[] lpExeName, IntByReference lpdwSize);
    }

    public record ForegroundWindowInfo(String title, String processName) {}

    private ScreenConditionHelper() {}

    public static ForegroundWindowInfo getForegroundWindowInfo() {
        HWND hwnd = User32.INSTANCE.GetForegroundWindow();
        if (hwnd == null) {
            return new ForegroundWindowInfo("", "");
        }
        char[] titleBuf = new char[512];
        int len = User32.INSTANCE.GetWindowText(hwnd, titleBuf, titleBuf.length);
        String title = len > 0 ? Native.toString(titleBuf).substring(0, Math.min(len, titleBuf.length)) : "";

        String processName = "";
        IntByReference pidRef = new IntByReference();
        User32.INSTANCE.GetWindowThreadProcessId(hwnd, pidRef);
        int pid = pidRef.getValue();
        if (pid > 0) {
            WinNT.HANDLE handle = Kernel32.INSTANCE.OpenProcess(
                    WinNT.PROCESS_QUERY_LIMITED_INFORMATION, false, pid);
            if (handle != null) {
                try {
                    char[] exeBuf = new char[1024];
                    IntByReference size = new IntByReference(exeBuf.length);
                    if (Kernel32Ext.INSTANCE.QueryFullProcessImageNameW(handle, 0, exeBuf, size)) {
                        String fullPath = new String(exeBuf, 0, size.getValue());
                        if (!fullPath.isBlank()) {
                            processName = Path.of(fullPath).getFileName().toString();
                        }
                    }
                } catch (Exception ignored) {
                    // Process may be protected/elevated
                } finally {
                    Kernel32.INSTANCE.CloseHandle(handle);
                }
            }
        }
        return new ForegroundWindowInfo(title, processName);
    }

    /**
     * Samples the RGB color (0xRRGGBB) of the pixel at screen coordinates (x, y).
     */
    public static int getPixelRgb(int x, int y) {
        HDC hdc = User32.INSTANCE.GetDC(null);
        if (hdc == null) {
            return 0;
        }
        try {
            int colorRef = Gdi32Ext.INSTANCE.GetPixel(hdc, x, y);
            if (colorRef == -1) {
                return 0;
            }
            int r = colorRef & 0xFF;
            int g = (colorRef >> 8) & 0xFF;
            int b = (colorRef >> 16) & 0xFF;
            return (r << 16) | (g << 8) | b;
        } finally {
            User32.INSTANCE.ReleaseDC(null, hdc);
        }
    }

    public static boolean colorMatches(int actualRgb, int targetRgb, int tolerance) {
        int tol = Math.max(0, tolerance);
        int r1 = (actualRgb >> 16) & 0xFF;
        int g1 = (actualRgb >> 8) & 0xFF;
        int b1 = actualRgb & 0xFF;

        int r2 = (targetRgb >> 16) & 0xFF;
        int g2 = (targetRgb >> 8) & 0xFF;
        int b2 = targetRgb & 0xFF;

        return Math.abs(r1 - r2) <= tol
                && Math.abs(g1 - g2) <= tol
                && Math.abs(b1 - b2) <= tol;
    }

    public static String formatHexRgb(int rgb) {
        return String.format("#%06X", rgb & 0xFFFFFF);
    }

    public static int parseHexRgb(String hex) {
        if (hex == null || hex.isBlank()) {
            return 0;
        }
        String clean = hex.trim();
        if (clean.startsWith("#")) {
            clean = clean.substring(1);
        }
        return Integer.parseInt(clean, 16) & 0xFFFFFF;
    }
}
