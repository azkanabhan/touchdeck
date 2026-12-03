package com.touchkeymap.model;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.touchkeymap.win32.InputDispatcher;

import java.util.List;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = MacroStep.KeyComboStep.class, name = "keyCombo"),
        @JsonSubTypes.Type(value = MacroStep.KeyHoldStep.class, name = "keyHold"),
        @JsonSubTypes.Type(value = MacroStep.TypeTextStep.class, name = "typeText"),
        @JsonSubTypes.Type(value = MacroStep.MouseClickStep.class, name = "mouseClick"),
        @JsonSubTypes.Type(value = MacroStep.DelayStep.class, name = "delay"),
        @JsonSubTypes.Type(value = MacroStep.WaitPixelStep.class, name = "waitPixel"),
        @JsonSubTypes.Type(value = MacroStep.RepeatBlockStep.class, name = "repeatBlock")
})
public sealed interface MacroStep permits
        MacroStep.KeyComboStep,
        MacroStep.KeyHoldStep,
        MacroStep.TypeTextStep,
        MacroStep.MouseClickStep,
        MacroStep.DelayStep,
        MacroStep.WaitPixelStep,
        MacroStep.RepeatBlockStep {

    String summary();

    record KeyComboStep(String combo) implements MacroStep {
        @Override
        public String summary() {
            return "Key: " + combo;
        }
    }

    record KeyHoldStep(String key, boolean down) implements MacroStep {
        @Override
        public String summary() {
            return (down ? "Key Down: " : "Key Up: ") + key;
        }
    }

    record TypeTextStep(String text) implements MacroStep {
        @Override
        public String summary() {
            String preview = text.length() > 24 ? text.substring(0, 24) + "..." : text;
            return "Type: \"" + preview + "\"";
        }
    }

    record MouseClickStep(
            InputDispatcher.MouseButton button,
            int x,
            int y,
            boolean useCurrentCursor,
            int clickCount
    ) implements MacroStep {
        @Override
        public String summary() {
            String loc = useCurrentCursor ? "at cursor" : ("at (" + x + ", " + y + ")");
            String countStr = clickCount > 1 ? (" x" + clickCount) : "";
            return "Click " + button.name() + countStr + " " + loc;
        }
    }

    record DelayStep(long minMs, long maxMs) implements MacroStep {
        @Override
        public String summary() {
            if (minMs == maxMs || maxMs <= minMs) {
                return "Delay " + minMs + " ms";
            }
            return "Delay " + minMs + "-" + maxMs + " ms";
        }
    }

    record WaitPixelStep(
            int x,
            int y,
            String targetHexRgb,
            int tolerance,
            long timeoutMs,
            boolean waitUntilMatches
    ) implements MacroStep {
        @Override
        public String summary() {
            return (waitUntilMatches ? "Wait Pixel " : "Wait Pixel != ")
                    + targetHexRgb + " at (" + x + ", " + y + ")";
        }
    }

    record RepeatBlockStep(int count, List<MacroStep> steps) implements MacroStep {
        @Override
        public String summary() {
            String times = count <= 0 ? "forever" : (count + "x");
            return "Repeat " + times + " (" + (steps == null ? 0 : steps.size()) + " steps)";
        }
    }
}
