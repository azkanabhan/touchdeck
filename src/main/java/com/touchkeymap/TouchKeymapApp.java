package com.touchkeymap;

import com.touchkeymap.engine.ExecutionManager;
import com.touchkeymap.engine.Win32ConditionEvaluator;
import com.touchkeymap.model.Profile;
import com.touchkeymap.model.TouchButtonConfig;
import com.touchkeymap.storage.ProfileRepository;
import com.touchkeymap.ui.OverlayStage;
import com.touchkeymap.ui.StudioStage;
import com.touchkeymap.win32.GlobalHotkeyService;
import com.touchkeymap.win32.ScreenConditionHelper;
import com.touchkeymap.win32.Win32InputDispatcher;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Main JavaFX application coordinating the non-activating touch overlay,
 * macro execution engine, global hotkeys, and profile studio.
 */
public final class TouchKeymapApp extends Application {

    private ProfileRepository repository;
    private ExecutionManager executionManager;
    private GlobalHotkeyService hotkeyService;
    private OverlayStage overlayStage;
    private StudioStage studioStage;
    private List<Profile> profiles;
    private ScheduledExecutorService autoSwitchScheduler;

    @Override
    public void start(Stage primaryStage) {
        Platform.setImplicitExit(false);

        repository = new ProfileRepository();
        profiles = repository.loadAll();

        executionManager = new ExecutionManager(
                new Win32InputDispatcher(),
                new Win32ConditionEvaluator()
        );

        overlayStage = new OverlayStage(
                executionManager,
                this::openStudio,
                () -> {
                    Profile cur = overlayStage.getCurrentProfile();
                    if (cur != null) {
                        repository.save(cur);
                    }
                }
        );

        executionManager.setStatusListener(new ExecutionManager.StatusListener() {
            @Override
            public void onStatusUpdated(int activeCount, boolean globallyPaused, String summaryText) {
                overlayStage.updateOverallStatus(activeCount, globallyPaused, summaryText);
                if (hotkeyService != null) {
                    hotkeyService.setButtonHotkeysEnabled(!globallyPaused);
                }
            }

            @Override
            public void onButtonStateChanged(String buttonId, boolean active, boolean paused, int iterations) {
                overlayStage.updateButtonState(buttonId, active, paused, iterations);
            }
        });

        overlayStage.setProfiles(profiles, profiles.get(0));
        overlayStage.show();

        hotkeyService = new GlobalHotkeyService(
                () -> executionManager.stopAll(),
                () -> executionManager.toggleGlobalPause(),
                this::onButtonHotkeyTriggered
        );
        hotkeyService.start();
        syncHotkeysForProfile(profiles.get(0));

        startAutoProfileWatcher();
    }

    private void openStudio() {
        if (studioStage == null) {
            studioStage = new StudioStage(
                    profiles,
                    overlayStage.getCurrentProfile(),
                    saved -> {
                        repository.save(saved);
                        overlayStage.setProfiles(profiles, saved);
                        syncHotkeysForProfile(saved);
                    },
                    deleted -> repository.delete(deleted)
            );
        }
        studioStage.show(overlayStage.getCurrentProfile());
    }

    private void startAutoProfileWatcher() {
        autoSwitchScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "AutoProfileWatcher");
            t.setDaemon(true);
            return t;
        });
        autoSwitchScheduler.scheduleAtFixedRate(() -> {
            if (executionManager.getActiveCount() > 0) {
                return; // Never switch profiles while a macro is actively running
            }
            ScreenConditionHelper.ForegroundWindowInfo fg = ScreenConditionHelper.getForegroundWindowInfo();
            String proc = fg.processName().toLowerCase(Locale.ROOT);
            if (proc.isEmpty()) {
                return;
            }
            for (Profile p : profiles) {
                String target = p.getAutoSwitchProcess().trim().toLowerCase(Locale.ROOT);
                if (!target.isEmpty() && proc.contains(target)) {
                    Profile current = overlayStage.getCurrentProfile();
                    if (current == null || !current.getId().equals(p.getId())) {
                        Platform.runLater(() -> {
                            overlayStage.setActiveProfile(p);
                            syncHotkeysForProfile(p);
                        });
                    }
                    break;
                }
            }
        }, 1200, 700, TimeUnit.MILLISECONDS);
    }

    private void syncHotkeysForProfile(Profile profile) {
        if (hotkeyService == null || profile == null) {
            return;
        }
        Map<String, String> map = new HashMap<>();
        for (TouchButtonConfig btn : profile.getButtons()) {
            if (btn.getTriggerHotkey() != null && !btn.getTriggerHotkey().isBlank()) {
                map.put(btn.getId(), btn.getTriggerHotkey());
            }
        }
        hotkeyService.setButtonHotkeys(map);
    }

    private void onButtonHotkeyTriggered(String buttonId) {
        Profile current = overlayStage.getCurrentProfile();
        if (current == null) {
            return;
        }
        current.getButtons().stream()
                .filter(b -> b.getId().equals(buttonId))
                .findFirst()
                .ifPresent(btn -> executionManager.onButtonPressed(btn));
    }

    @Override
    public void stop() {
        if (autoSwitchScheduler != null) {
            autoSwitchScheduler.shutdownNow();
        }
        if (hotkeyService != null) {
            hotkeyService.close();
        }
        if (executionManager != null) {
            executionManager.close();
        }
    }
}
