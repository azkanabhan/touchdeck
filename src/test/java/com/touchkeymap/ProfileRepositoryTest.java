package com.touchkeymap;

import com.touchkeymap.model.MacroStep;
import com.touchkeymap.model.Profile;
import com.touchkeymap.model.TouchButtonConfig;
import com.touchkeymap.model.TriggerMode;
import com.touchkeymap.storage.ProfileRepository;
import com.touchkeymap.win32.InputDispatcher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProfileRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void savesAndLoadsAllMacroStepTypes() {
        ProfileRepository repo = new ProfileRepository(tempDir);

        Profile p = new Profile();
        p.setName("Work CAD");
        p.setAutoSwitchProcess("acad.exe");

        TouchButtonConfig btn = new TouchButtonConfig();
        btn.setLabel("Sequence");
        btn.setTriggerMode(TriggerMode.TOGGLE_LOOP);
        btn.setSteps(List.of(
                new MacroStep.KeyComboStep("Ctrl+Shift+S"),
                new MacroStep.DelayStep(100, 200),
                new MacroStep.MouseClickStep(InputDispatcher.MouseButton.LEFT, 400, 500, false, 1),
                new MacroStep.WaitPixelStep(400, 500, "#10B981", 10, 5000, true)
        ));
        p.setButtons(List.of(btn));

        repo.save(p);
        List<Profile> loaded = repo.loadAll();

        assertEquals(1, loaded.size());
        Profile out = loaded.get(0);
        assertEquals("Work CAD", out.getName());
        assertEquals("acad.exe", out.getAutoSwitchProcess());
        assertEquals(1, out.getButtons().size());
        assertEquals(4, out.getButtons().get(0).getSteps().size());
        assertInstanceOf(MacroStep.WaitPixelStep.class, out.getButtons().get(0).getSteps().get(3));
    }
}
