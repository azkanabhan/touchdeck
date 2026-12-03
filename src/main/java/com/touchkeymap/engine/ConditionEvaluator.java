package com.touchkeymap.engine;

import com.touchkeymap.model.ConditionConfig;

/**
 * Evaluates runtime window and pixel conditions for macro execution.
 */
public interface ConditionEvaluator {

    boolean isTargetWindowActive(ConditionConfig config);

    int getPixelRgb(int x, int y);
}
