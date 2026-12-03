package com.touchkeymap.engine;

import com.touchkeymap.model.TouchButtonConfig;
import com.touchkeymap.model.TriggerMode;
import com.touchkeymap.win32.InputDispatcher;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Coordinates active macro runners, cooldowns, global pause/resume, and emergency stop.
 */
public final class ExecutionManager implements AutoCloseable {

    public interface StatusListener {
        void onStatusUpdated(int activeCount, boolean globallyPaused, String summaryText);
        void onButtonStateChanged(String buttonId, boolean active, boolean paused, int iterations);
    }

    private final InputDispatcher dispatcher;
    private final ConditionEvaluator evaluator;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Map<String, MacroRunner> activeRunners = new ConcurrentHashMap<>();
    private final Map<String, Long> lastTriggerTimeMs = new ConcurrentHashMap<>();
    private final AtomicBoolean globallyPaused = new AtomicBoolean(false);
    private volatile StatusListener statusListener;

    public ExecutionManager(InputDispatcher dispatcher, ConditionEvaluator evaluator) {
        this.dispatcher = dispatcher;
        this.evaluator = evaluator;
    }

    public void setStatusListener(StatusListener listener) {
        this.statusListener = listener;
        notifyOverallStatus();
    }

    public void onButtonPressed(TouchButtonConfig button) {
        if (button == null) {
            return;
        }
        String id = button.getId();

        // Toggle loop: if already running, stop it cleanly
        if (button.getTriggerMode() == TriggerMode.TOGGLE_LOOP) {
            MacroRunner existing = activeRunners.get(id);
            if (existing != null) {
                existing.cancel();
                activeRunners.remove(id);
                notifyButtonState(id, false, false, 0);
                notifyOverallStatus();
                return;
            }
        }

        // Cooldown check
        long now = System.currentTimeMillis();
        long last = lastTriggerTimeMs.getOrDefault(id, 0L);
        if (now - last < button.getConditions().getCooldownMs()) {
            return;
        }
        lastTriggerTimeMs.put(id, now);

        // Cancel any previous run for the same button
        MacroRunner prev = activeRunners.remove(id);
        if (prev != null) {
            prev.cancel();
        }

        MacroRunner runner = new MacroRunner(
                button,
                dispatcher,
                evaluator,
                r -> {
                    notifyButtonState(r.getButtonId(), !r.isCancelled(), r.isPaused(), r.getIterationCount());
                    notifyOverallStatus();
                },
                () -> {
                    activeRunners.remove(id);
                    notifyButtonState(id, false, false, 0);
                    notifyOverallStatus();
                }
        );

        if (globallyPaused.get()) {
            runner.setPaused(true, "Paused (Global)");
        }

        activeRunners.put(id, runner);
        notifyButtonState(id, true, runner.isPaused(), 0);
        notifyOverallStatus();
        executor.submit(runner::run);
    }

    public void onButtonReleased(TouchButtonConfig button) {
        if (button == null) {
            return;
        }
        if (button.getTriggerMode() == TriggerMode.HOLD_REPEAT) {
            MacroRunner runner = activeRunners.remove(button.getId());
            if (runner != null) {
                runner.cancel();
                notifyButtonState(button.getId(), false, false, 0);
                notifyOverallStatus();
            }
        }
    }

    public void toggleGlobalPause() {
        setGlobalPause(!globallyPaused.get());
    }

    public void setGlobalPause(boolean pause) {
        globallyPaused.set(pause);
        for (MacroRunner runner : activeRunners.values()) {
            runner.setPaused(pause, pause ? "Paused (Global)" : "Running");
        }
        notifyOverallStatus();
    }

    public boolean isGloballyPaused() {
        return globallyPaused.get();
    }

    public void stopAll() {
        globallyPaused.set(false);
        for (Map.Entry<String, MacroRunner> entry : activeRunners.entrySet()) {
            entry.getValue().cancel();
            notifyButtonState(entry.getKey(), false, false, 0);
        }
        activeRunners.clear();
        notifyOverallStatus();
    }

    public int getActiveCount() {
        return activeRunners.size();
    }

    private void notifyButtonState(String buttonId, boolean active, boolean paused, int iterations) {
        StatusListener l = statusListener;
        if (l != null) {
            l.onButtonStateChanged(buttonId, active, paused, iterations);
        }
    }

    private void notifyOverallStatus() {
        StatusListener l = statusListener;
        if (l == null) {
            return;
        }
        int count = activeRunners.size();
        boolean paused = globallyPaused.get();
        String summary;
        if (count == 0) {
            summary = paused ? "Paused (Idle)" : "Ready";
        } else if (paused) {
            summary = "Paused (" + count + " active)";
        } else {
            MacroRunner first = activeRunners.values().iterator().next();
            summary = count == 1
                    ? (first.getButtonLabel() + ": " + first.getStatusText())
                    : (count + " macros running");
        }
        l.onStatusUpdated(count, paused, summary);
    }

    @Override
    public void close() {
        stopAll();
        executor.shutdownNow();
    }
}
