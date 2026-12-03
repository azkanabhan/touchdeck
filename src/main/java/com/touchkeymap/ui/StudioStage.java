package com.touchkeymap.ui;

import com.touchkeymap.model.ConditionConfig;
import com.touchkeymap.model.MacroStep;
import com.touchkeymap.model.Profile;
import com.touchkeymap.model.TouchButtonConfig;
import com.touchkeymap.model.TriggerMode;
import com.touchkeymap.win32.InputDispatcher;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Configuration studio for editing profiles, touch buttons, multi-step macro sequences,
 * and pause/window/pixel conditions.
 */
public final class StudioStage {

    private final Stage stage = new Stage();
    private final List<Profile> profiles;
    private final Consumer<Profile> onProfileSelectedAndSaved;
    private final Consumer<Profile> onDeleteProfile;

    private Profile activeProfile;
    private TouchButtonConfig selectedButton;
    private boolean updatingUi = false;

    private final ComboBox<Profile> profileCombo = new ComboBox<>();
    private final TextField profileNameField = new TextField();
    private final TextField autoSwitchProcField = new TextField();
    private final Slider opacitySlider = new Slider(0.35, 1.0, 0.9);
    private final ListView<TouchButtonConfig> buttonList = new ListView<>();

    // Button editor fields
    private final TextField labelField = new TextField();
    private final TextField subtitleField = new TextField();
    private final ColorPicker colorPicker = new ColorPicker(Color.web("#2563EB"));
    private final TextField widthField = new TextField();
    private final TextField heightField = new TextField();
    private final ComboBox<TriggerMode> triggerModeCombo = new ComboBox<>();
    private final TextField triggerHotkeyField = new TextField();

    // Condition fields
    private final TextField loopMinField = new TextField();
    private final TextField loopMaxField = new TextField();
    private final TextField maxIterField = new TextField();
    private final TextField startDelayField = new TextField();
    private final TextField cooldownField = new TextField();
    private final TextField reqProcessField = new TextField();
    private final TextField reqTitleField = new TextField();
    private final CheckBox pauseWindowLostBox = new CheckBox("Auto-pause if target window loses focus");
    private final CheckBox pauseMouseMoveBox = new CheckBox("Auto-pause if physical mouse moves");

    // Steps list
    private final ListView<MacroStep> stepsList = new ListView<>();

    public StudioStage(
            List<Profile> profiles,
            Profile initialProfile,
            Consumer<Profile> onProfileSelectedAndSaved,
            Consumer<Profile> onDeleteProfile
    ) {
        this.profiles = profiles;
        this.activeProfile = initialProfile;
        this.onProfileSelectedAndSaved = onProfileSelectedAndSaved;
        this.onDeleteProfile = onDeleteProfile;
        stage.setTitle("TouchKeymap Studio — Profiles & Macro Builder");
        buildUi();
        loadProfileIntoUi(initialProfile);
    }

    public void show(Profile current) {
        loadProfileIntoUi(current);
        if (!stage.isShowing()) {
            stage.show();
        }
        stage.toFront();
    }

    private void buildUi() {
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(12));
        root.setStyle("-fx-background-color: #0F172A; -fx-text-fill: #F8FAFC;");

        // Left panel: Profiles & Buttons
        VBox leftPane = new VBox(10);
        leftPane.setPrefWidth(270);
        leftPane.setPadding(new Insets(10));
        leftPane.setStyle("-fx-background-color: #1E293B; -fx-background-radius: 10;");

        Label profHeader = sectionLabel("Profiles");
        profileCombo.setMaxWidth(Double.MAX_VALUE);
        profileCombo.setItems(FXCollections.observableArrayList(profiles));
        profileCombo.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Profile item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : item.getName());
            }
        });
        profileCombo.setButtonCell(profileCombo.getCellFactory().call(null));
        profileCombo.setOnAction(e -> {
            if (!updatingUi && profileCombo.getValue() != null) {
                loadProfileIntoUi(profileCombo.getValue());
            }
        });

        Button newProfBtn = smallBtn("+ New Profile", "#2563EB");
        newProfBtn.setOnAction(e -> createNewProfile());
        Button delProfBtn = smallBtn("Delete", "#DC2626");
        delProfBtn.setOnAction(e -> deleteActiveProfile());
        HBox profActions = new HBox(6, newProfBtn, delProfBtn);

        profileNameField.setPromptText("Profile Name");
        autoSwitchProcField.setPromptText("Auto-switch exe (e.g. notepad.exe)");
        Label opLabel = fieldLabel("Overlay Opacity");
        opacitySlider.setShowTickMarks(true);

        Separator sep = new Separator();
        Label btnHeader = sectionLabel("Touch Buttons");

        buttonList.setPrefHeight(260);
        buttonList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(TouchButtonConfig item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText("");
                } else {
                    setText(item.getLabel() + "  [" + item.getTriggerMode().name() + "]");
                }
            }
        });
        buttonList.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
            if (!updatingUi) {
                saveButtonFieldsToModel(oldV);
                loadButtonIntoUi(newV);
            }
        });

        Button addBtn = smallBtn("+ Add Button", "#0D9488");
        addBtn.setOnAction(e -> addNewButton());
        Button dupBtn = smallBtn("Duplicate", "#475569");
        dupBtn.setOnAction(e -> duplicateSelectedButton());
        Button rmBtn = smallBtn("Remove", "#DC2626");
        rmBtn.setOnAction(e -> removeSelectedButton());
        HBox btnActions = new HBox(6, addBtn, dupBtn, rmBtn);

        leftPane.getChildren().addAll(
                profHeader, profileCombo, profActions,
                fieldLabel("Profile Name"), profileNameField,
                fieldLabel("Auto-Switch Process (optional)"), autoSwitchProcField,
                opLabel, opacitySlider,
                sep, btnHeader, buttonList, btnActions
        );
        VBox.setVgrow(buttonList, Priority.ALWAYS);

        // Right panel: Button Editor + Macro Sequence
        VBox editorBox = new VBox(12);
        editorBox.setPadding(new Insets(14));
        editorBox.setStyle("-fx-background-color: #1E293B; -fx-background-radius: 10;");

        GridPane basicGrid = new GridPane();
        basicGrid.setHgap(10);
        basicGrid.setVgap(8);

        labelField.setPromptText("Button Label");
        subtitleField.setPromptText("Subtitle (e.g. Ctrl+C)");
        widthField.setPrefWidth(80);
        heightField.setPrefWidth(80);
        triggerModeCombo.setItems(FXCollections.observableArrayList(TriggerMode.values()));
        triggerModeCombo.setMaxWidth(Double.MAX_VALUE);

        basicGrid.add(fieldLabel("Label"), 0, 0);
        basicGrid.add(labelField, 1, 0);
        basicGrid.add(fieldLabel("Subtitle"), 2, 0);
        basicGrid.add(subtitleField, 3, 0);

        basicGrid.add(fieldLabel("Color"), 0, 1);
        basicGrid.add(colorPicker, 1, 1);
        basicGrid.add(fieldLabel("Size (W × H)"), 2, 1);
        basicGrid.add(new HBox(6, widthField, new Label("×"), heightField), 3, 1);

        basicGrid.add(fieldLabel("Trigger Mode"), 0, 2);
        basicGrid.add(triggerModeCombo, 1, 2);
        triggerHotkeyField.setPromptText("Optional key (e.g. M, I, F1, Ctrl+1)");
        basicGrid.add(fieldLabel("Trigger Hotkey"), 2, 2);
        basicGrid.add(triggerHotkeyField, 3, 2);

        // Timing & Conditions
        GridPane condGrid = new GridPane();
        condGrid.setHgap(10);
        condGrid.setVgap(8);

        condGrid.add(fieldLabel("Loop Interval Min (ms)"), 0, 0);
        condGrid.add(loopMinField, 1, 0);
        condGrid.add(fieldLabel("Max (ms)"), 2, 0);
        condGrid.add(loopMaxField, 3, 0);

        condGrid.add(fieldLabel("Max Iterations (0=∞)"), 0, 1);
        condGrid.add(maxIterField, 1, 1);
        condGrid.add(fieldLabel("Start Delay (ms)"), 2, 1);
        condGrid.add(startDelayField, 3, 1);

        condGrid.add(fieldLabel("Cooldown (ms)"), 0, 2);
        condGrid.add(cooldownField, 1, 2);
        condGrid.add(fieldLabel("Target Process"), 2, 2);
        condGrid.add(reqProcessField, 3, 2);

        condGrid.add(fieldLabel("Window Title Contains"), 0, 3);
        condGrid.add(reqTitleField, 1, 3, 3, 1);

        pauseWindowLostBox.setStyle("-fx-text-fill: #E2E8F0;");
        pauseMouseMoveBox.setStyle("-fx-text-fill: #E2E8F0;");

        // Macro steps
        stepsList.setPrefHeight(180);
        stepsList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(MacroStep item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : item.summary());
            }
        });

        Button addKeyBtn = smallBtn("+ Key Combo", "#2563EB");
        addKeyBtn.setOnAction(e -> promptAddKeyCombo());
        Button addClickCursorBtn = smallBtn("+ Click Cursor", "#0D9488");
        addClickCursorBtn.setOnAction(e -> addStep(new MacroStep.MouseClickStep(InputDispatcher.MouseButton.LEFT, 0, 0, true, 1)));
        Button addClickPickBtn = smallBtn("+ Pick Click (X,Y)", "#7C3AED");
        addClickPickBtn.setOnAction(e -> pickCoordinateClick());
        Button addTypeBtn = smallBtn("+ Type Text", "#475569");
        addTypeBtn.setOnAction(e -> promptAddText());
        Button addDelayBtn = smallBtn("+ Delay", "#D97706");
        addDelayBtn.setOnAction(e -> promptAddDelay());
        Button addWaitPixelBtn = smallBtn("+ Wait Pixel", "#0284C7");
        addWaitPixelBtn.setOnAction(e -> pickWaitPixel());

        HBox stepAddBar = new HBox(6, addKeyBtn, addClickCursorBtn, addClickPickBtn, addTypeBtn, addDelayBtn, addWaitPixelBtn);

        Button upBtn = smallBtn("↑ Up", "#334155");
        upBtn.setOnAction(e -> moveStep(-1));
        Button downBtn = smallBtn("↓ Down", "#334155");
        downBtn.setOnAction(e -> moveStep(1));
        Button delStepBtn = smallBtn("Remove Step", "#DC2626");
        delStepBtn.setOnAction(e -> removeSelectedStep());
        HBox stepOrderBar = new HBox(6, upBtn, downBtn, delStepBtn);

        Button saveApplyBtn = new Button("Save & Apply to Overlay");
        saveApplyBtn.setStyle("-fx-background-color: #16A34A; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 13px; -fx-padding: 8 18 8 18; -fx-background-radius: 8; -fx-cursor: hand;");
        saveApplyBtn.setOnAction(e -> saveAllChanges());

        HBox bottomActions = new HBox(saveApplyBtn);
        bottomActions.setAlignment(Pos.CENTER_RIGHT);

        editorBox.getChildren().addAll(
                sectionLabel("Button Appearance & Trigger"), basicGrid,
                new Separator(),
                sectionLabel("Timing, Repetitive Loop & Safety Conditions"), condGrid,
                new HBox(16, pauseWindowLostBox, pauseMouseMoveBox),
                new Separator(),
                sectionLabel("Multi-Step Macro Sequence"),
                stepsList, stepAddBar, stepOrderBar,
                bottomActions
        );

        ScrollPane rightScroll = new ScrollPane(editorBox);
        rightScroll.setFitToWidth(true);
        rightScroll.setStyle("-fx-background: #0F172A; -fx-background-color: transparent;");

        root.setLeft(leftPane);
        BorderPane.setMargin(leftPane, new Insets(0, 12, 0, 0));
        root.setCenter(rightScroll);

        Scene scene = new Scene(root, 980, 720);
        stage.setScene(scene);
    }

    private void loadProfileIntoUi(Profile profile) {
        if (profile == null) {
            return;
        }
        updatingUi = true;
        this.activeProfile = profile;
        profileCombo.setItems(FXCollections.observableArrayList(profiles));
        profileCombo.setValue(profile);
        profileNameField.setText(profile.getName());
        autoSwitchProcField.setText(profile.getAutoSwitchProcess());
        opacitySlider.setValue(profile.getOverlayOpacity());
        buttonList.setItems(FXCollections.observableArrayList(profile.getButtons()));
        updatingUi = false;

        if (!profile.getButtons().isEmpty()) {
            buttonList.getSelectionModel().select(0);
            loadButtonIntoUi(profile.getButtons().get(0));
        } else {
            loadButtonIntoUi(null);
        }
    }

    private void loadButtonIntoUi(TouchButtonConfig btn) {
        updatingUi = true;
        this.selectedButton = btn;
        if (btn == null) {
            labelField.clear();
            subtitleField.clear();
            stepsList.setItems(FXCollections.observableArrayList());
            updatingUi = false;
            return;
        }
        labelField.setText(btn.getLabel());
        subtitleField.setText(btn.getSubtitle());
        try {
            colorPicker.setValue(Color.web(btn.getColorHex()));
        } catch (Exception ignored) {
            colorPicker.setValue(Color.web("#2563EB"));
        }
        widthField.setText(String.valueOf((int) btn.getWidth()));
        heightField.setText(String.valueOf((int) btn.getHeight()));
        triggerModeCombo.setValue(btn.getTriggerMode());
        triggerHotkeyField.setText(btn.getTriggerHotkey());

        ConditionConfig c = btn.getConditions();
        loopMinField.setText(String.valueOf(c.getLoopIntervalMinMs()));
        loopMaxField.setText(String.valueOf(c.getLoopIntervalMaxMs()));
        maxIterField.setText(String.valueOf(c.getMaxLoopIterations()));
        startDelayField.setText(String.valueOf(c.getStartDelayMs()));
        cooldownField.setText(String.valueOf(c.getCooldownMs()));
        reqProcessField.setText(c.getRequiredProcessName());
        reqTitleField.setText(c.getRequiredWindowTitleContains());
        pauseWindowLostBox.setSelected(c.isPauseOnWindowLost());
        pauseMouseMoveBox.setSelected(c.isPauseOnPhysicalMouseMove());

        stepsList.setItems(FXCollections.observableArrayList(btn.getSteps()));
        updatingUi = false;
    }

    private void saveButtonFieldsToModel(TouchButtonConfig btn) {
        if (btn == null) {
            return;
        }
        btn.setLabel(labelField.getText().isBlank() ? "Button" : labelField.getText().trim());
        btn.setSubtitle(subtitleField.getText().trim());
        btn.setColorHex(toHex(colorPicker.getValue()));
        btn.setWidth(parseDouble(widthField.getText(), btn.getWidth()));
        btn.setHeight(parseDouble(heightField.getText(), btn.getHeight()));
        if (triggerModeCombo.getValue() != null) {
            btn.setTriggerMode(triggerModeCombo.getValue());
        }
        btn.setTriggerHotkey(triggerHotkeyField.getText());

        ConditionConfig c = btn.getConditions();
        c.setLoopIntervalMinMs(parseLong(loopMinField.getText(), c.getLoopIntervalMinMs()));
        c.setLoopIntervalMaxMs(parseLong(loopMaxField.getText(), c.getLoopIntervalMaxMs()));
        c.setMaxLoopIterations((int) parseLong(maxIterField.getText(), c.getMaxLoopIterations()));
        c.setStartDelayMs(parseLong(startDelayField.getText(), c.getStartDelayMs()));
        c.setCooldownMs(parseLong(cooldownField.getText(), c.getCooldownMs()));
        c.setRequiredProcessName(reqProcessField.getText().trim());
        c.setRequiredWindowTitleContains(reqTitleField.getText().trim());
        c.setPauseOnWindowLost(pauseWindowLostBox.isSelected());
        c.setPauseOnPhysicalMouseMove(pauseMouseMoveBox.isSelected());

        btn.setSteps(new ArrayList<>(stepsList.getItems()));
    }

    private void saveAllChanges() {
        if (activeProfile == null) {
            return;
        }
        activeProfile.setName(profileNameField.getText().isBlank() ? "Profile" : profileNameField.getText().trim());
        activeProfile.setAutoSwitchProcess(autoSwitchProcField.getText().trim());
        activeProfile.setOverlayOpacity(opacitySlider.getValue());
        saveButtonFieldsToModel(selectedButton);
        buttonList.refresh();
        profileCombo.setItems(FXCollections.observableArrayList(profiles));
        profileCombo.setValue(activeProfile);
        if (onProfileSelectedAndSaved != null) {
            onProfileSelectedAndSaved.accept(activeProfile);
        }
    }

    private void createNewProfile() {
        TextInputDialog dlg = new TextInputDialog("New Profile");
        dlg.setTitle("New Profile");
        dlg.setHeaderText("Enter profile name:");
        dlg.showAndWait().ifPresent(name -> {
            Profile p = new Profile();
            p.setName(name.isBlank() ? "New Profile" : name.trim());
            profiles.add(p);
            loadProfileIntoUi(p);
            if (onProfileSelectedAndSaved != null) {
                onProfileSelectedAndSaved.accept(p);
            }
        });
    }

    private void deleteActiveProfile() {
        if (profiles.size() <= 1 || activeProfile == null) {
            return;
        }
        Profile toRemove = activeProfile;
        profiles.remove(toRemove);
        if (onDeleteProfile != null) {
            onDeleteProfile.accept(toRemove);
        }
        loadProfileIntoUi(profiles.get(0));
        if (onProfileSelectedAndSaved != null) {
            onProfileSelectedAndSaved.accept(profiles.get(0));
        }
    }

    private void addNewButton() {
        if (activeProfile == null) return;
        TouchButtonConfig btn = new TouchButtonConfig();
        btn.setLabel("Key " + (activeProfile.getButtons().size() + 1));
        btn.setX(20 + (activeProfile.getButtons().size() % 3) * 144);
        btn.setY(20 + (activeProfile.getButtons().size() / 3) * 88);
        btn.setSteps(new ArrayList<>(List.of(new MacroStep.KeyComboStep("Ctrl+C"))));
        activeProfile.getButtons().add(btn);
        buttonList.setItems(FXCollections.observableArrayList(activeProfile.getButtons()));
        buttonList.getSelectionModel().select(btn);
    }

    private void duplicateSelectedButton() {
        if (activeProfile == null || selectedButton == null) return;
        saveButtonFieldsToModel(selectedButton);
        TouchButtonConfig copy = new TouchButtonConfig();
        copy.setLabel(selectedButton.getLabel() + " Copy");
        copy.setSubtitle(selectedButton.getSubtitle());
        copy.setColorHex(selectedButton.getColorHex());
        copy.setX(selectedButton.getX() + 20);
        copy.setY(selectedButton.getY() + 20);
        copy.setWidth(selectedButton.getWidth());
        copy.setHeight(selectedButton.getHeight());
        copy.setTriggerMode(selectedButton.getTriggerMode());
        copy.setSteps(new ArrayList<>(selectedButton.getSteps()));
        activeProfile.getButtons().add(copy);
        buttonList.setItems(FXCollections.observableArrayList(activeProfile.getButtons()));
        buttonList.getSelectionModel().select(copy);
    }

    private void removeSelectedButton() {
        if (activeProfile == null || selectedButton == null) return;
        activeProfile.getButtons().remove(selectedButton);
        selectedButton = null;
        buttonList.setItems(FXCollections.observableArrayList(activeProfile.getButtons()));
        if (!activeProfile.getButtons().isEmpty()) {
            buttonList.getSelectionModel().select(0);
        } else {
            loadButtonIntoUi(null);
        }
    }

    private void addStep(MacroStep step) {
        if (selectedButton == null) return;
        stepsList.getItems().add(step);
    }

    private void promptAddKeyCombo() {
        TextInputDialog dlg = new TextInputDialog("Ctrl+C");
        dlg.setTitle("Add Key Combo");
        dlg.setHeaderText("Enter key or combo (e.g. Ctrl+Shift+S, Alt+Tab, F5, Enter):");
        dlg.showAndWait().ifPresent(txt -> {
            if (!txt.isBlank()) {
                addStep(new MacroStep.KeyComboStep(txt.trim()));
            }
        });
    }

    private void promptAddText() {
        TextInputDialog dlg = new TextInputDialog();
        dlg.setTitle("Add Type Text");
        dlg.setHeaderText("Enter text to type:");
        dlg.showAndWait().ifPresent(txt -> {
            if (!txt.isEmpty()) {
                addStep(new MacroStep.TypeTextStep(txt));
            }
        });
    }

    private void promptAddDelay() {
        TextInputDialog dlg = new TextInputDialog("200-350");
        dlg.setTitle("Add Delay");
        dlg.setHeaderText("Enter delay in ms (e.g. 250 or range 200-350):");
        dlg.showAndWait().ifPresent(txt -> {
            String[] parts = txt.trim().split("-");
            long min = parseLong(parts[0], 200);
            long max = parts.length > 1 ? parseLong(parts[1], min) : min;
            addStep(new MacroStep.DelayStep(min, max));
        });
    }

    private void pickCoordinateClick() {
        stage.setIconified(true);
        CoordinatePickerOverlay.show((x, y, hex) -> {
            stage.setIconified(false);
            addStep(new MacroStep.MouseClickStep(InputDispatcher.MouseButton.LEFT, x, y, false, 1));
        });
    }

    private void pickWaitPixel() {
        stage.setIconified(true);
        CoordinatePickerOverlay.show((x, y, hex) -> {
            stage.setIconified(false);
            addStep(new MacroStep.WaitPixelStep(x, y, hex, 12, 10000, true));
        });
    }

    private void moveStep(int delta) {
        int idx = stepsList.getSelectionModel().getSelectedIndex();
        int target = idx + delta;
        if (idx < 0 || target < 0 || target >= stepsList.getItems().size()) {
            return;
        }
        MacroStep item = stepsList.getItems().remove(idx);
        stepsList.getItems().add(target, item);
        stepsList.getSelectionModel().select(target);
    }

    private void removeSelectedStep() {
        int idx = stepsList.getSelectionModel().getSelectedIndex();
        if (idx >= 0) {
            stepsList.getItems().remove(idx);
        }
    }

    private static Label sectionLabel(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-text-fill: #F8FAFC; -fx-font-size: 13.5px; -fx-font-weight: bold;");
        return l;
    }

    private static Label fieldLabel(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-text-fill: #CBD5E1; -fx-font-size: 11.5px;");
        return l;
    }

    private static Button smallBtn(String text, String bgHex) {
        Button b = new Button(text);
        b.setStyle("-fx-background-color: " + bgHex + "; -fx-text-fill: white; -fx-font-size: 11px; -fx-font-weight: bold; -fx-background-radius: 6; -fx-padding: 5 9 5 9; -fx-cursor: hand;");
        return b;
    }

    private static String toHex(Color c) {
        return String.format("#%02X%02X%02X",
                (int) Math.round(c.getRed() * 255),
                (int) Math.round(c.getGreen() * 255),
                (int) Math.round(c.getBlue() * 255));
    }

    private static long parseLong(String s, long fallback) {
        try {
            return Long.parseLong(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private static double parseDouble(String s, double fallback) {
        try {
            return Double.parseDouble(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
