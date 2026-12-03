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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.RenderingHints;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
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
    private TrayIcon trayIcon;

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
                },
                this::exitApp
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

        installSystemTray();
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

    private void installSystemTray() {
        if (!SystemTray.isSupported()) {
            return;
        }
        try {
            SystemTray tray = SystemTray.getSystemTray();
            BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(37, 99, 235));
            g.fillRoundRect(1, 1, 14, 14, 4, 4);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(1.5f));
            g.drawRect(4, 4, 3, 3);
            g.drawRect(9, 4, 3, 3);
            g.drawRect(4, 9, 8, 3);
            g.dispose();

            PopupMenu menu = new PopupMenu();
            MenuItem toggleItem = new MenuItem("Show / Hide Floating Pad");
            toggleItem.addActionListener(e -> Platform.runLater(() -> overlayStage.toggleVisible()));

            MenuItem studioItem = new MenuItem("Open Studio");
            studioItem.addActionListener(e -> Platform.runLater(this::openStudio));

            MenuItem pauseItem = new MenuItem("Pause / Resume (Ctrl+Alt+P)");
            pauseItem.addActionListener(e -> executionManager.toggleGlobalPause());

            MenuItem stopItem = new MenuItem("Stop All (F12)");
            stopItem.addActionListener(e -> executionManager.stopAll());

            MenuItem exitItem = new MenuItem("Exit TouchDeck");
            exitItem.addActionListener(e -> exitApp());

            menu.add(toggleItem);
            menu.add(studioItem);
            menu.addSeparator();
            menu.add(pauseItem);
            menu.add(stopItem);
            menu.addSeparator();
            menu.add(exitItem);

            trayIcon = new TrayIcon(img, "TouchDeck — Click to Toggle Pad", menu);
            trayIcon.setImageAutoSize(true);
            trayIcon.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getButton() == MouseEvent.BUTTON1) {
                        Platform.runLater(() -> overlayStage.toggleVisible());
                    }
                }
            });
            tray.add(trayIcon);
        } catch (Exception ignored) {
            // System tray unavailable
        }
    }

    private void exitApp() {
        Platform.runLater(() -> {
            if (trayIcon != null && SystemTray.isSupported()) {
                SystemTray.getSystemTray().remove(trayIcon);
            }
            Platform.exit();
            System.exit(0);
        });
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
