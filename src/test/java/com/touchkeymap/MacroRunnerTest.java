package com.touchkeymap;

import com.touchkeymap.engine.ConditionEvaluator;
import com.touchkeymap.engine.ExecutionManager;
import com.touchkeymap.model.ConditionConfig;
import com.touchkeymap.model.MacroStep;
import com.touchkeymap.model.TouchButtonConfig;
import com.touchkeymap.model.TriggerMode;
import com.touchkeymap.win32.InputDispatcher;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class MacroRunnerTest {

    private static final class RecordingDispatcher implements InputDispatcher {
        final List<String> log = new CopyOnWriteArrayList<>();
        final AtomicReference<Point> cursor = new AtomicReference<>(new Point(100, 100));

        @Override
        public void sendKeyCombo(List<Integer> vkCodes) {
            log.add("KEY:" + vkCodes);
        }

        @Override
        public void keyDown(int vkCode) {
            log.add("DOWN:" + vkCode);
        }

        @Override
        public void keyUp(int vkCode) {
            log.add("UP:" + vkCode);
        }

        @Override
        public void typeText(String text) {
            log.add("TEXT:" + text);
        }

        @Override
        public void mouseClick(MouseButton button, int x, int y, boolean useCurrentCursor, int clickCount) {
            log.add("CLICK:" + button + ":" + (useCurrentCursor ? "CURSOR" : (x + "," + y)));
        }

        @Override
        public Point getCursorPosition() {
            return cursor.get();
        }
    }

    @Test
    void executesMultiStepSequenceOnce() throws InterruptedException {
        RecordingDispatcher dispatcher = new RecordingDispatcher();
        ConditionEvaluator evaluator = new ConditionEvaluator() {
            @Override
            public boolean isTargetWindowActive(ConditionConfig config) { return true; }
            @Override
            public int getPixelRgb(int x, int y) { return 0; }
        };

        TouchButtonConfig btn = new TouchButtonConfig();
        btn.setTriggerMode(TriggerMode.TAP_ONCE);
        btn.setSteps(List.of(
                new MacroStep.KeyComboStep("Ctrl+C"),
                new MacroStep.DelayStep(10, 10),
                new MacroStep.TypeTextStep("hello"),
                new MacroStep.MouseClickStep(InputDispatcher.MouseButton.LEFT, 250, 300, false, 1)
        ));

        try (ExecutionManager manager = new ExecutionManager(dispatcher, evaluator)) {
            manager.onButtonPressed(btn);
            Thread.sleep(200);
            assertEquals(3, dispatcher.log.size());
            assertTrue(dispatcher.log.get(0).startsWith("KEY:"));
            assertEquals("TEXT:hello", dispatcher.log.get(1));
            assertEquals("CLICK:LEFT:250,300", dispatcher.log.get(2));
        }
    }

    @Test
    void toggleLoopPausesAndResumesAndStops() throws InterruptedException {
        RecordingDispatcher dispatcher = new RecordingDispatcher();
        AtomicBoolean windowActive = new AtomicBoolean(true);
        ConditionEvaluator evaluator = new ConditionEvaluator() {
            @Override
            public boolean isTargetWindowActive(ConditionConfig config) { return windowActive.get(); }
            @Override
            public int getPixelRgb(int x, int y) { return 0; }
        };

        TouchButtonConfig btn = new TouchButtonConfig();
        btn.setTriggerMode(TriggerMode.TOGGLE_LOOP);
        btn.getConditions().setLoopIntervalMinMs(20);
        btn.getConditions().setLoopIntervalMaxMs(20);
        btn.getConditions().setPauseOnWindowLost(true);
        btn.setSteps(List.of(new MacroStep.MouseClickStep(InputDispatcher.MouseButton.LEFT, 0, 0, true, 1)));

        try (ExecutionManager manager = new ExecutionManager(dispatcher, evaluator)) {
            manager.onButtonPressed(btn);
            Thread.sleep(100);
            int countBeforePause = dispatcher.log.size();
            assertTrue(countBeforePause >= 2);

            // Simulate losing target window -> should auto-pause
            windowActive.set(false);
            Thread.sleep(100);
            int countWhilePaused = dispatcher.log.size();
            Thread.sleep(100);
            assertEquals(countWhilePaused, dispatcher.log.size());

            // Regain window -> resumes
            windowActive.set(true);
            Thread.sleep(150);
            assertTrue(dispatcher.log.size() > countWhilePaused);

            // Toggle off
            manager.onButtonPressed(btn);
            assertEquals(0, manager.getActiveCount());
        }
    }

    @Test
    void waitPixelWaitsUntilColorMatches() throws InterruptedException {
        RecordingDispatcher dispatcher = new RecordingDispatcher();
        AtomicInteger pixel = new AtomicInteger(0x000000);
        ConditionEvaluator evaluator = new ConditionEvaluator() {
            @Override
            public boolean isTargetWindowActive(ConditionConfig config) { return true; }
            @Override
            public int getPixelRgb(int x, int y) { return pixel.get(); }
        };

        TouchButtonConfig btn = new TouchButtonConfig();
        btn.setTriggerMode(TriggerMode.TAP_ONCE);
        btn.setSteps(List.of(
                new MacroStep.WaitPixelStep(10, 20, "#FF0000", 5, 2000, true),
                new MacroStep.KeyComboStep("Enter")
        ));

        try (ExecutionManager manager = new ExecutionManager(dispatcher, evaluator)) {
            manager.onButtonPressed(btn);
            Thread.sleep(100);
            assertTrue(dispatcher.log.isEmpty());

            pixel.set(0xFF0200); // Within tolerance 5
            Thread.sleep(120);
            assertEquals(1, dispatcher.log.size());
        }
    }
}
