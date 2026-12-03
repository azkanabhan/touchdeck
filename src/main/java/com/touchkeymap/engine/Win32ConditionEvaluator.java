package com.touchkeymap.engine;

import com.touchkeymap.model.ConditionConfig;
import com.touchkeymap.win32.ScreenConditionHelper;

import java.util.Locale;

public final class Win32ConditionEvaluator implements ConditionEvaluator {

    @Override
    public boolean isTargetWindowActive(ConditionConfig config) {
        if (config == null) {
            return true;
        }
        String reqProc = config.getRequiredProcessName().trim();
        String reqTitle = config.getRequiredWindowTitleContains().trim();
        if (reqProc.isEmpty() && reqTitle.isEmpty()) {
            return true;
        }
        ScreenConditionHelper.ForegroundWindowInfo info = ScreenConditionHelper.getForegroundWindowInfo();
        if (!reqProc.isEmpty()) {
            if (!info.processName().toLowerCase(Locale.ROOT).contains(reqProc.toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        if (!reqTitle.isEmpty()) {
            if (!info.title().toLowerCase(Locale.ROOT).contains(reqTitle.toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int getPixelRgb(int x, int y) {
        return ScreenConditionHelper.getPixelRgb(x, y);
    }
}
