package com.touchkeymap.ui;

import com.sun.jna.platform.win32.WinDef.HWND;
import com.touchkeymap.engine.ExecutionManager;
import com.touchkeymap.model.Profile;
import com.touchkeymap.model.TouchButtonConfig;
import com.touchkeymap.win32.Win32WindowHelper;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Always-on-top, non-focus-stealing touch overlay window with a Master Control Bar
 * for pause/resume, emergency stop, profile switching, and layout dragging.
 */
public final class OverlayStage {

    private final Stage stage;
    private final ExecutionManager executionManager;
    private final Runnable onOpenStudio;
    private final Runnable onSaveProfile;
    private final Runnable onExit;

    private Profile currentProfile;
    private List<Profile> allProfiles = List.of();
    private HWND hwnd;
    private boolean layoutEditMode = false;

    private final Pane padCanvas = new Pane();
    private final Label statusLabel = new Label("Ready");
    private final Button pauseBtn = new Button("Pause");
    private final Button stopBtn = new Button("Stop (F12)");
    private final Button profileBtn = new Button("Profile");
    private final Button arrangeBtn = new Button("Arrange");
    private final Button studioBtn = new Button("Studio");
    private final Button hideBtn = new Button("—");
    private final Button exitBtn = new Button("✕");

    private final Map<String, StackPane> buttonNodes = new HashMap<>();
    private final Map<String, Label> badgeLabels = new HashMap<>();

    private double dragOffsetX;
    private double dragOffsetY;

    public OverlayStage(
            ExecutionManager executionManager,
            Runnable onOpenStudio,
            Runnable onSaveProfile,
            Runnable onExit
    ) {
        this.executionManager = executionManager;
        this.onOpenStudio = onOpenStudio;
        this.onSaveProfile = onSaveProfile;
        this.onExit = onExit;
        this.stage = new Stage(StageStyle.TRANSPARENT);
        this.stage.setTitle("TouchKeymap Overlay");
        this.stage.setAlwaysOnTop(true);
        buildUi();
    }

    private void buildUi() {
        BorderPane root = new BorderPane();
        root.setStyle("""
                -fx-background-color: rgba(15, 23, 42, 0.88);
                -fx-background-radius: 14;
                -fx-border-color: rgba(148, 163, 184, 0.35);
                -fx-border-width: 1.5;
                -fx-border-radius: 14;
                """);

        // Top Master Control Bar
        HBox controlBar = new HBox(6);
        controlBar.setAlignment(Pos.CENTER_LEFT);
        controlBar.setPadding(new Insets(8, 10, 8, 12));
        controlBar.setStyle("""
                -fx-background-color: rgba(30, 41, 59, 0.95);
                -fx-background-radius: 12 12 0 0;
                -fx-border-color: rgba(148, 163, 184, 0.2);
                -fx-border-width: 0 0 1 0;
                """);

        Label dragGrip = new Label("⋮⋮");
        dragGrip.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 14px; -fx-font-weight: bold; -fx-padding: 0 4 0 0;");
        dragGrip.setCursor(Cursor.MOVE);

        statusLabel.setStyle("-fx-text-fill: #E2E8F0; -fx-font-size: 11.5px; -fx-font-weight: bold;");
        statusLabel.setMaxWidth(155);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        styleBarButton(profileBtn, "#334155", "#F8FAFC");
        profileBtn.setTooltip(new Tooltip("Cycle Profile"));
        profileBtn.setOnAction(e -> cycleProfile());

        styleBarButton(pauseBtn, "#D97706", "#FFFFFF");
        pauseBtn.setTooltip(new Tooltip("Pause / Resume All (Ctrl+Alt+P)"));
        pauseBtn.setOnAction(e -> executionManager.toggleGlobalPause());

        styleBarButton(stopBtn, "#DC2626", "#FFFFFF");
        stopBtn.setTooltip(new Tooltip("Emergency Stop All (F12)"));
        stopBtn.setOnAction(e -> executionManager.stopAll());

        styleBarButton(arrangeBtn, "#334155", "#E2E8F0");
        arrangeBtn.setTooltip(new Tooltip("Drag buttons to reposition"));
        arrangeBtn.setOnAction(e -> toggleArrangeMode());

        styleBarButton(studioBtn, "#2563EB", "#FFFFFF");
        studioBtn.setTooltip(new Tooltip("Open Profile & Macro Studio"));
        studioBtn.setOnAction(e -> {
            if (onOpenStudio != null) {
                onOpenStudio.run();
            }
        });

        styleBarButton(hideBtn, "#334155", "#CBD5E1");
        hideBtn.setTooltip(new Tooltip("Hide to Taskbar Tray"));
        hideBtn.setOnAction(e -> hide());

        styleBarButton(exitBtn, "#991B1B", "#FFFFFF");
        exitBtn.setTooltip(new Tooltip("Exit TouchDeck"));
        exitBtn.setOnAction(e -> {
            if (onExit != null) {
                onExit.run();
            }
        });

        controlBar.getChildren().addAll(dragGrip, statusLabel, spacer, profileBtn, pauseBtn, stopBtn, arrangeBtn, studioBtn, hideBtn, exitBtn);

        // Drag entire overlay via controlBar background
        controlBar.setOnMousePressed(e -> {
            dragOffsetX = e.getScreenX() - stage.getX();
            dragOffsetY = e.getScreenY() - stage.getY();
        });
        controlBar.setOnMouseDragged(e -> {
            stage.setX(e.getScreenX() - dragOffsetX);
            stage.setY(e.getScreenY() - dragOffsetY);
            if (currentProfile != null) {
                currentProfile.setOverlayX(stage.getX());
                currentProfile.setOverlayY(stage.getY());
            }
        });
        controlBar.setOnMouseReleased(e -> {
            if (onSaveProfile != null) {
                onSaveProfile.run();
            }
        });

        // Bottom resize grip
        Label resizeGrip = new Label("◢");
        resizeGrip.setStyle("-fx-text-fill: #64748B; -fx-font-size: 12px; -fx-padding: 0 6 3 0;");
        resizeGrip.setCursor(Cursor.SE_RESIZE);
        final double[] resizeStart = new double[4];
        resizeGrip.setOnMousePressed(e -> {
            resizeStart[0] = e.getScreenX();
            resizeStart[1] = e.getScreenY();
            resizeStart[2] = stage.getWidth();
            resizeStart[3] = stage.getHeight();
        });
        resizeGrip.setOnMouseDragged(e -> {
            double newW = Math.max(360, resizeStart[2] + (e.getScreenX() - resizeStart[0]));
            double newH = Math.max(200, resizeStart[3] + (e.getScreenY() - resizeStart[1]));
            stage.setWidth(newW);
            stage.setHeight(newH);
            if (currentProfile != null) {
                currentProfile.setOverlayWidth(newW);
                currentProfile.setOverlayHeight(newH);
            }
        });
        resizeGrip.setOnMouseReleased(e -> {
            if (onSaveProfile != null) {
                onSaveProfile.run();
            }
        });

        HBox bottomBar = new HBox(resizeGrip);
        bottomBar.setAlignment(Pos.CENTER_RIGHT);

        root.setTop(controlBar);
        root.setCenter(padCanvas);
        root.setBottom(bottomBar);

        Scene scene = new Scene(root, Color.TRANSPARENT);
        stage.setScene(scene);
    }

    private static void styleBarButton(Button btn, String bgHex, String textHex) {
        btn.setFocusTraversable(false);
        btn.setStyle("-fx-background-color: " + bgHex + "; -fx-text-fill: " + textHex
                + "; -fx-font-size: 11px; -fx-font-weight: bold; -fx-background-radius: 6; -fx-padding: 4 8 4 8; -fx-cursor: hand;");
    }

    public void show() {
        stage.show();
        Platform.runLater(() -> hwnd = Win32WindowHelper.applyNoActivateTopmost(stage));
    }

    public void hide() {
        stage.hide();
    }

    public void toggleVisible() {
        if (stage.isShowing()) {
            hide();
        } else {
            show();
        }
    }

    public boolean isShowing() {
        return stage.isShowing();
    }

    public void setProfiles(List<Profile> profiles, Profile active) {
        this.allProfiles = profiles;
        setActiveProfile(active);
    }

    public void setActiveProfile(Profile profile) {
        this.currentProfile = profile;
        if (profile == null) {
            return;
        }
        stage.setX(profile.getOverlayX());
        stage.setY(profile.getOverlayY());
        stage.setWidth(profile.getOverlayWidth());
        stage.setHeight(profile.getOverlayHeight());
        stage.setOpacity(profile.getOverlayOpacity());
        profileBtn.setText(truncate(profile.getName(), 11));
        rebuildButtons();
    }

    public Profile getCurrentProfile() {
        return currentProfile;
    }

    public void rebuildButtons() {
        padCanvas.getChildren().clear();
        buttonNodes.clear();
        badgeLabels.clear();
        if (currentProfile == null) {
            return;
        }
        for (TouchButtonConfig cfg : currentProfile.getButtons()) {
            StackPane node = createTouchButtonNode(cfg);
            padCanvas.getChildren().add(node);
            buttonNodes.put(cfg.getId(), node);
        }
    }

    private StackPane createTouchButtonNode(TouchButtonConfig cfg) {
        Label title = new Label(cfg.getLabel());
        title.setStyle("-fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold;");

        Label sub = new Label(cfg.getSubtitle());
        sub.setStyle("-fx-text-fill: rgba(255,255,255,0.82); -fx-font-size: 10.5px;");
        sub.setVisible(cfg.getSubtitle() != null && !cfg.getSubtitle().isBlank());
        sub.setManaged(sub.isVisible());

        VBox content = new VBox(2, title, sub);
        content.setAlignment(Pos.CENTER);

        Label badge = new Label("");
        badge.setStyle("-fx-background-color: rgba(15, 23, 42, 0.85); -fx-text-fill: #FBBF24; -fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 1 5 1 5; -fx-background-radius: 8;");
        badge.setVisible(false);
        StackPane.setAlignment(badge, Pos.TOP_RIGHT);
        StackPane.setMargin(badge, new Insets(4, 5, 0, 0));
        badgeLabels.put(cfg.getId(), badge);

        StackPane card = new StackPane(content, badge);
        card.setLayoutX(cfg.getX());
        card.setLayoutY(cfg.getY());
        card.setPrefSize(cfg.getWidth(), cfg.getHeight());
        card.setCursor(layoutEditMode ? Cursor.MOVE : Cursor.HAND);
        applyCardStyle(card, cfg.getColorHex(), false, false);

        final double[] btnDrag = new double[4];
        card.setOnMousePressed(e -> {
            if (layoutEditMode) {
                btnDrag[0] = e.getScreenX();
                btnDrag[1] = e.getScreenY();
                btnDrag[2] = cfg.getX();
                btnDrag[3] = cfg.getY();
                return;
            }
            card.setScaleX(0.96);
            card.setScaleY(0.96);
            if (cfg.getTriggerMode() == com.touchkeymap.model.TriggerMode.HOLD_REPEAT) {
                executionManager.onButtonPressed(cfg);
            }
        });

        card.setOnMouseDragged(e -> {
            if (!layoutEditMode) {
                return;
            }
            double nx = Math.max(4, btnDrag[2] + (e.getScreenX() - btnDrag[0]));
            double ny = Math.max(4, btnDrag[3] + (e.getScreenY() - btnDrag[1]));
            cfg.setX(nx);
            cfg.setY(ny);
            card.setLayoutX(nx);
            card.setLayoutY(ny);
        });

        card.setOnMouseReleased(e -> {
            if (layoutEditMode) {
                if (onSaveProfile != null) {
                    onSaveProfile.run();
                }
                return;
            }
            card.setScaleX(1.0);
            card.setScaleY(1.0);
            if (cfg.getTriggerMode() == com.touchkeymap.model.TriggerMode.HOLD_REPEAT) {
                executionManager.onButtonReleased(cfg);
            } else {
                executionManager.onButtonPressed(cfg);
            }
        });

        return card;
    }

    private void applyCardStyle(StackPane card, String baseHex, boolean active, boolean paused) {
        String borderColor = paused ? "#F59E0B" : (active ? "#38BDF8" : "rgba(255,255,255,0.22)");
        String borderWidth = (active || paused) ? "2.5" : "1.2";
        card.setStyle("-fx-background-color: " + baseHex
                + "; -fx-background-radius: 12; -fx-border-color: " + borderColor
                + "; -fx-border-width: " + borderWidth
                + "; -fx-border-radius: 12; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.35), 8, 0, 0, 2);");
    }

    public void updateOverallStatus(int activeCount, boolean globallyPaused, String summary) {
        Platform.runLater(() -> {
            statusLabel.setText(summary);
            pauseBtn.setText(globallyPaused ? "Resume" : "Pause");
            styleBarButton(pauseBtn, globallyPaused ? "#16A34A" : "#D97706", "#FFFFFF");
            stopBtn.setDisable(activeCount == 0 && !globallyPaused);
        });
    }

    public void updateButtonState(String buttonId, boolean active, boolean paused, int iterations) {
        Platform.runLater(() -> {
            StackPane card = buttonNodes.get(buttonId);
            Label badge = badgeLabels.get(buttonId);
            if (card == null || currentProfile == null) {
                return;
            }
            TouchButtonConfig cfg = currentProfile.getButtons().stream()
                    .filter(b -> b.getId().equals(buttonId))
                    .findFirst()
                    .orElse(null);
            if (cfg == null) {
                return;
            }
            applyCardStyle(card, cfg.getColorHex(), active, paused);
            if (badge != null) {
                if (paused) {
                    badge.setText("PAUSED");
                    badge.setVisible(true);
                } else if (active && iterations > 0) {
                    badge.setText("#" + iterations);
                    badge.setVisible(true);
                } else {
                    badge.setVisible(false);
                }
            }
        });
    }

    private void toggleArrangeMode() {
        layoutEditMode = !layoutEditMode;
        styleBarButton(arrangeBtn, layoutEditMode ? "#0D9488" : "#334155", "#FFFFFF");
        arrangeBtn.setText(layoutEditMode ? "Done" : "Arrange");
        rebuildButtons();
    }

    private void cycleProfile() {
        if (allProfiles == null || allProfiles.size() <= 1 || currentProfile == null) {
            return;
        }
        int idx = 0;
        for (int i = 0; i < allProfiles.size(); i++) {
            if (allProfiles.get(i).getId().equals(currentProfile.getId())) {
                idx = (i + 1) % allProfiles.size();
                break;
            }
        }
        executionManager.stopAll();
        setActiveProfile(allProfiles.get(idx));
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
