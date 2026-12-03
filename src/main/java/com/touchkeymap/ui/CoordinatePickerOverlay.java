package com.touchkeymap.ui;

import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.POINT;
import com.touchkeymap.win32.ScreenConditionHelper;
import javafx.geometry.Insets;
import javafx.geometry.Rectangle2D;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

/**
 * Fullscreen crosshair overlay for visually picking screen (x, y) coordinates and pixel RGB colors.
 */
public final class CoordinatePickerOverlay {

    public interface PickCallback {
        void onPicked(int screenX, int screenY, String hexRgb);
    }

    private CoordinatePickerOverlay() {}

    public static void show(PickCallback callback) {
        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (Screen s : Screen.getScreens()) {
            Rectangle2D b = s.getBounds();
            minX = Math.min(minX, b.getMinX());
            minY = Math.min(minY, b.getMinY());
            maxX = Math.max(maxX, b.getMaxX());
            maxY = Math.max(maxY, b.getMaxY());
        }

        Stage stage = new Stage(StageStyle.TRANSPARENT);
        stage.setAlwaysOnTop(true);
        stage.setX(minX);
        stage.setY(minY);
        stage.setWidth(maxX - minX);
        stage.setHeight(maxY - minY);

        Pane root = new Pane();
        root.setStyle("-fx-background-color: rgba(15, 23, 42, 0.28);");
        root.setCursor(Cursor.CROSSHAIR);

        Region swatch = new Region();
        swatch.setPrefSize(18, 18);
        swatch.setStyle("-fx-background-color: #000000; -fx-border-color: white; -fx-border-width: 1; -fx-background-radius: 4; -fx-border-radius: 4;");

        Label infoLabel = new Label("Click to pick coordinate & pixel color (ESC or Right-Click to cancel)");
        infoLabel.setStyle("-fx-text-fill: white; -fx-font-size: 13px; -fx-font-weight: bold;");

        HBox hud = new HBox(10, swatch, infoLabel);
        hud.setPadding(new Insets(8, 14, 8, 14));
        hud.setStyle("-fx-background-color: rgba(15, 23, 42, 0.90); -fx-background-radius: 10; -fx-border-color: rgba(255,255,255,0.25); -fx-border-radius: 10;");
        hud.setLayoutX(24);
        hud.setLayoutY(24);
        hud.setMouseTransparent(true);
        root.getChildren().add(hud);

        root.setOnMouseMoved(e -> {
            POINT pt = new POINT();
            User32.INSTANCE.GetCursorPos(pt);
            int sx = pt.x;
            int sy = pt.y;
            int rgb = ScreenConditionHelper.getPixelRgb(sx, sy);
            String hex = ScreenConditionHelper.formatHexRgb(rgb);
            swatch.setStyle("-fx-background-color: " + hex + "; -fx-border-color: white; -fx-border-width: 1; -fx-background-radius: 4; -fx-border-radius: 4;");
            infoLabel.setText("X: " + sx + "  Y: " + sy + "  Color: " + hex + "   (Click to select, ESC to cancel)");
            hud.setLayoutX(Math.min(e.getX() + 20, root.getWidth() - 420));
            hud.setLayoutY(Math.min(e.getY() + 20, root.getHeight() - 60));
        });

        root.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                POINT pt = new POINT();
                User32.INSTANCE.GetCursorPos(pt);
                int sx = pt.x;
                int sy = pt.y;
                stage.close();
                int rgb = ScreenConditionHelper.getPixelRgb(sx, sy);
                String hex = ScreenConditionHelper.formatHexRgb(rgb);
                if (callback != null) {
                    callback.onPicked(sx, sy, hex);
                }
            } else if (e.getButton() == MouseButton.SECONDARY) {
                stage.close();
            }
        });

        Scene scene = new Scene(root, Color.TRANSPARENT);
        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                stage.close();
            }
        });

        stage.setScene(scene);
        stage.show();
    }
}
