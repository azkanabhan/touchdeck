package com.touchkeymap.engine;

import com.touchkeymap.model.ConditionConfig;
import com.touchkeymap.model.MacroStep;
import com.touchkeymap.model.TouchButtonConfig;
import com.touchkeymap.model.TriggerMode;
import com.touchkeymap.win32.InputDispatcher;
import com.touchkeymap.win32.KeyCodeMapper;
import com.touchkeymap.win32.ScreenConditionHelper;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Executes a TouchButtonConfig's macro steps with support for pause, resume,
 * cancellation, window-focus conditions, and physical mouse interruption.
 */
public final class MacroRunner {

    private static final int MOUSE_MOVE_THRESHOLD_PX = 14;

    private final TouchButtonConfig button;
    private final InputDispatcher dispatcher;
    private final ConditionEvaluator evaluator;
    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private final AtomicBoolean paused = new AtomicBoolean(false);
    private final AtomicInteger iterationCount = new AtomicInteger(0);
    private volatile String statusText = "Running";
    private final Consumer<MacroRunner> onStateChanged;
    private final Runnable onFinished;

    private InputDispatcher.Point expectedCursor;

    public MacroRunner(
            TouchButtonConfig button,
            InputDispatcher dispatcher,
            ConditionEvaluator evaluator,
            Consumer<MacroRunner> onStateChanged,
            Runnable onFinished
    ) {
        this.button = button;
        this.dispatcher = dispatcher;
        this.evaluator = evaluator;
        this.onStateChanged = onStateChanged;
        this.onFinished = onFinished;
    }

    public String getButtonId() {
        return button.getId();
    }

    public String getButtonLabel() {
        return button.getLabel();
    }

    public int getIterationCount() {
        return iterationCount.get();
    }

    public boolean isPaused() {
        return paused.get();
    }

    public boolean isCancelled() {
        return cancelled.get();
    }

    public String getStatusText() {
        return statusText;
    }

    public void setPaused(boolean value, String reason) {
        boolean changed = paused.getAndSet(value) != value;
        statusText = value ? (reason == null ? "Paused" : reason) : "Running";
        if (changed && onStateChanged != null) {
            onStateChanged.accept(this);
        }
    }

    public void cancel() {
        cancelled.set(true);
        statusText = "Stopped";
        if (onStateChanged != null) {
            onStateChanged.accept(this);
        }
    }

    public void run() {
        try {
            ConditionConfig cond = button.getConditions();
            if (cond.getStartDelayMs() > 0) {
                statusText = "Starting in " + cond.getStartDelayMs() + "ms";
                notifyState();
                if (!sleepInterruptible(cond.getStartDelayMs())) {
                    return;
                }
            }

            expectedCursor = dispatcher.getCursorPosition();
            TriggerMode mode = button.getTriggerMode();
            int maxIterations = mode == TriggerMode.TAP_ONCE
                    ? 1
                    : cond.getMaxLoopIterations();

            while (!cancelled.get()) {
                if (!waitWhilePausedOrWindowLost(cond)) {
                    break;
                }
                checkPhysicalMouseMove(cond);
                if (paused.get()) {
                    continue;
                }

                int iter = iterationCount.incrementAndGet();
                statusText = mode == TriggerMode.TAP_ONCE ? "Running" : ("Loop #" + iter);
                notifyState();

                executeSteps(button.getSteps(), cond);
                if (cancelled.get()) {
                    break;
                }

                if (maxIterations > 0 && iter >= maxIterations) {
                    break;
                }
                if (mode == TriggerMode.TAP_ONCE) {
                    break;
                }

                long interval = randomBetween(cond.getLoopIntervalMinMs(), cond.getLoopIntervalMaxMs());
                if (!sleepInterruptible(interval)) {
                    break;
                }
            }
        } finally {
            statusText = "Idle";
            if (onFinished != null) {
                onFinished.run();
            }
        }
    }

    private void executeSteps(List<MacroStep> steps, ConditionConfig cond) {
        if (steps == null) {
            return;
        }
        for (MacroStep step : steps) {
            if (cancelled.get()) {
                return;
            }
            if (!waitWhilePausedOrWindowLost(cond)) {
                return;
            }
            checkPhysicalMouseMove(cond);
            if (paused.get()) {
                if (!waitWhilePausedOrWindowLost(cond)) {
                    return;
                }
            }

            switch (step) {
                case MacroStep.KeyComboStep k -> {
                    List<Integer> codes = KeyCodeMapper.parseCombo(k.combo());
                    dispatcher.sendKeyCombo(codes);
                }
                case MacroStep.KeyHoldStep kh -> {
                    int vk = KeyCodeMapper.toVkCode(kh.key());
                    if (kh.down()) {
                        dispatcher.keyDown(vk);
                    } else {
                        dispatcher.keyUp(vk);
                    }
                }
                case MacroStep.TypeTextStep tt -> dispatcher.typeText(tt.text());
                case MacroStep.MouseClickStep mc -> {
                    dispatcher.mouseClick(mc.button(), mc.x(), mc.y(), mc.useCurrentCursor(), mc.clickCount());
                    expectedCursor = dispatcher.getCursorPosition();
                }
                case MacroStep.DelayStep d -> {
                    long delay = randomBetween(d.minMs(), d.maxMs());
                    sleepInterruptible(delay);
                }
                case MacroStep.WaitPixelStep wp -> executeWaitPixel(wp, cond);
                case MacroStep.RepeatBlockStep rb -> {
                    int count = rb.count();
                    int i = 0;
                    while (!cancelled.get() && (count <= 0 || i < count)) {
                        executeSteps(rb.steps(), cond);
                        i++;
                    }
                }
            }
        }
    }

    private void executeWaitPixel(MacroStep.WaitPixelStep wp, ConditionConfig cond) {
        int targetRgb = ScreenConditionHelper.parseHexRgb(wp.targetHexRgb());
        long deadline = wp.timeoutMs() > 0 ? System.currentTimeMillis() + wp.timeoutMs() : Long.MAX_VALUE;
        statusText = "Waiting for pixel " + wp.targetHexRgb();
        notifyState();

        while (!cancelled.get() && System.currentTimeMillis() < deadline) {
            if (!waitWhilePausedOrWindowLost(cond)) {
                return;
            }
            int actual = evaluator.getPixelRgb(wp.x(), wp.y());
            boolean matches = ScreenConditionHelper.colorMatches(actual, targetRgb, wp.tolerance());
            if (matches == wp.waitUntilMatches()) {
                return;
            }
            sleepInterruptible(40);
        }
    }

    private boolean waitWhilePausedOrWindowLost(ConditionConfig cond) {
        boolean pausedByWindow = false;
        while (!cancelled.get()) {
            boolean windowOk = evaluator.isTargetWindowActive(cond);
            if (!windowOk && cond.isPauseOnWindowLost()) {
                if (!pausedByWindow) {
                    pausedByWindow = true;
                    statusText = "Paused: Target window inactive";
                    notifyState();
                }
                sleepRaw(80);
                continue;
            }
            if (pausedByWindow && windowOk) {
                pausedByWindow = false;
                expectedCursor = dispatcher.getCursorPosition();
                statusText = "Running";
                notifyState();
            }

            if (paused.get()) {
                sleepRaw(60);
                continue;
            }
            return true;
        }
        return false;
    }

    private void checkPhysicalMouseMove(ConditionConfig cond) {
        if (!cond.isPauseOnPhysicalMouseMove() || expectedCursor == null) {
            return;
        }
        InputDispatcher.Point current = dispatcher.getCursorPosition();
        int dx = Math.abs(current.x() - expectedCursor.x());
        int dy = Math.abs(current.y() - expectedCursor.y());
        if (dx > MOUSE_MOVE_THRESHOLD_PX || dy > MOUSE_MOVE_THRESHOLD_PX) {
            setPaused(true, "Paused: Mouse moved");
        }
    }

    private boolean sleepInterruptible(long ms) {
        if (ms <= 0) {
            return !cancelled.get();
        }
        long remaining = ms;
        while (remaining > 0 && !cancelled.get()) {
            if (paused.get()) {
                sleepRaw(50);
                continue;
            }
            long slice = Math.min(remaining, 40);
            sleepRaw(slice);
            remaining -= slice;
        }
        return !cancelled.get();
    }

    private static void sleepRaw(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static long randomBetween(long min, long max) {
        if (max <= min) {
            return Math.max(0, min);
        }
        return ThreadLocalRandom.current().nextLong(min, max + 1);
    }

    private void notifyState() {
        if (onStateChanged != null) {
            onStateChanged.accept(this);
        }
    }
}
