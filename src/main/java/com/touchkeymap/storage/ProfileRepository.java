package com.touchkeymap.storage;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.touchkeymap.model.ConditionConfig;
import com.touchkeymap.model.MacroStep;
import com.touchkeymap.model.Profile;
import com.touchkeymap.model.TouchButtonConfig;
import com.touchkeymap.model.TriggerMode;
import com.touchkeymap.win32.InputDispatcher;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Persists user profiles as JSON files under %APPDATA%\TouchKeymap\profiles.
 */
public final class ProfileRepository {

    private final Path profilesDir;
    private final ObjectMapper mapper;

    public ProfileRepository() {
        this(defaultProfilesDir());
    }

    public ProfileRepository(Path profilesDir) {
        this.profilesDir = profilesDir;
        this.mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    }

    public static Path defaultProfilesDir() {
        String appData = System.getenv("APPDATA");
        Path base = (appData != null && !appData.isBlank())
                ? Path.of(appData)
                : Path.of(System.getProperty("user.home"));
        return base.resolve("TouchKeymap").resolve("profiles");
    }

    public List<Profile> loadAll() {
        try {
            Files.createDirectories(profilesDir);
        } catch (IOException e) {
            throw new RuntimeException("Failed to create profiles directory: " + profilesDir, e);
        }

        List<Profile> profiles = new ArrayList<>();
        try (Stream<Path> files = Files.list(profilesDir)) {
            files.filter(p -> p.toString().endsWith(".json"))
                    .sorted(Comparator.comparing(Path::getFileName))
                    .forEach(p -> {
                        try {
                            profiles.add(mapper.readValue(p.toFile(), Profile.class));
                        } catch (IOException ignored) {
                            // Skip corrupted profile file
                        }
                    });
        } catch (IOException e) {
            throw new RuntimeException("Failed to list profiles", e);
        }

        if (profiles.isEmpty()) {
            Profile starter = createStarterProfile();
            save(starter);
            profiles.add(starter);
        }
        return profiles;
    }

    public void save(Profile profile) {
        try {
            Files.createDirectories(profilesDir);
            Path file = profilesDir.resolve(profile.getId() + ".json");
            mapper.writeValue(file.toFile(), profile);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save profile: " + profile.getName(), e);
        }
    }

    public void delete(Profile profile) {
        try {
            Path file = profilesDir.resolve(profile.getId() + ".json");
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new RuntimeException("Failed to delete profile: " + profile.getName(), e);
        }
    }

    public static Profile createStarterProfile() {
        Profile profile = new Profile();
        profile.setName("General Work Pad");
        profile.setOverlayWidth(470);
        profile.setOverlayHeight(310);

        TouchButtonConfig copy = new TouchButtonConfig();
        copy.setLabel("Copy");
        copy.setSubtitle("Ctrl+C");
        copy.setColorHex("#2563EB");
        copy.setX(18);
        copy.setY(18);
        copy.setWidth(130);
        copy.setHeight(74);
        copy.setSteps(List.of(new MacroStep.KeyComboStep("Ctrl+C")));

        TouchButtonConfig paste = new TouchButtonConfig();
        paste.setLabel("Paste");
        paste.setSubtitle("Ctrl+V");
        paste.setColorHex("#0D9488");
        paste.setX(162);
        paste.setY(18);
        paste.setWidth(130);
        paste.setHeight(74);
        paste.setSteps(List.of(new MacroStep.KeyComboStep("Ctrl+V")));

        TouchButtonConfig save = new TouchButtonConfig();
        save.setLabel("Save");
        save.setSubtitle("Ctrl+S");
        save.setColorHex("#7C3AED");
        save.setX(306);
        save.setY(18);
        save.setWidth(130);
        save.setHeight(74);
        save.setSteps(List.of(new MacroStep.KeyComboStep("Ctrl+S")));

        TouchButtonConfig undo = new TouchButtonConfig();
        undo.setLabel("Undo");
        undo.setSubtitle("Hold Repeat");
        undo.setColorHex("#D97706");
        undo.setX(18);
        undo.setY(108);
        undo.setWidth(130);
        undo.setHeight(74);
        undo.setTriggerMode(TriggerMode.HOLD_REPEAT);
        ConditionConfig undoCond = new ConditionConfig();
        undoCond.setLoopIntervalMinMs(180);
        undoCond.setLoopIntervalMaxMs(180);
        undo.setConditions(undoCond);
        undo.setSteps(List.of(new MacroStep.KeyComboStep("Ctrl+Z")));

        TouchButtonConfig autoClick = new TouchButtonConfig();
        autoClick.setLabel("Auto Click");
        autoClick.setSubtitle("Toggle Loop");
        autoClick.setColorHex("#DC2626");
        autoClick.setX(162);
        autoClick.setY(108);
        autoClick.setWidth(274);
        autoClick.setHeight(74);
        autoClick.setTriggerMode(TriggerMode.TOGGLE_LOOP);
        ConditionConfig clickCond = new ConditionConfig();
        clickCond.setLoopIntervalMinMs(350);
        clickCond.setLoopIntervalMaxMs(450);
        clickCond.setPauseOnPhysicalMouseMove(true);
        autoClick.setConditions(clickCond);
        autoClick.setSteps(List.of(
                new MacroStep.MouseClickStep(InputDispatcher.MouseButton.LEFT, 0, 0, true, 1)
        ));

        profile.setButtons(List.of(copy, paste, save, undo, autoClick));
        return profile;
    }
}
