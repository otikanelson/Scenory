package com.example.scenory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;

import com.example.scenory.controller.Navigator;

import javafx.application.Application;
import javafx.application.HostServices;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Screen;
import javafx.stage.Stage;

public class ScenoryApplication extends Application {

    private static final String[] FONTS = {
        "Inter/Inter-Regular.ttf",
        "Inter/Inter-SemiBold.ttf",
        "Inter/Inter-Bold.ttf",
        "Space_Grotesk/static/SpaceGrotesk-Regular.ttf",
        "Space_Grotesk/static/SpaceGrotesk-Medium.ttf",
        "Space_Grotesk/static/SpaceGrotesk-SemiBold.ttf",
        "Space_Grotesk/static/SpaceGrotesk-Bold.ttf",
    };

    private static final int[] ICON_SIZES = {16, 20, 24, 32, 40, 48, 64, 128, 256};

    private static HostServices hostServices;

    @Override
    public void start(Stage stage) {
        hostServices = getHostServices();
        loadFonts();

        Scene scene = new Scene(new Pane());
        scene.getStylesheets().add(ScenoryApplication.class.getResource("styles.css").toExternalForm());
        stage.setScene(scene);
        for (int size : ICON_SIZES) { // the title bar, taskbar and Alt+Tab each take the one that fits
            stage.getIcons().add(new Image(
                    ScenoryApplication.class.getResource("icons/icon-" + size + ".png").toExternalForm()));
        }
        scene.setFill(Color.web("#121212")); // no white flash while the window opens
        centerOnScreen(stage);

        Navigator.showWelcome(stage);
        stage.show();
        // Only now: the window is maximized from a proper centred place, and returns to it when restored.
        // Nothing may set its position or size after this, or it slips off the edges of the screen.
        stage.setMaximized(true);
    }

    /** Gives the window a comfortable size in the middle of the screen, leaving the taskbar free. */
    private static void centerOnScreen(Stage stage) {
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        double width = Math.min(1200, screen.getWidth() * 0.9);
        double height = Math.min(760, screen.getHeight() * 0.9);
        stage.setMinWidth(Math.min(900, width));
        stage.setMinHeight(Math.min(560, height));
        stage.setWidth(width);
        stage.setHeight(height);
        stage.setX(screen.getMinX() + (screen.getWidth() - width) / 2);
        stage.setY(screen.getMinY() + (screen.getHeight() - height) / 2);
    }

    private static void loadFonts() {
        for (String font : FONTS) {
            try (InputStream in = ScenoryApplication.class.getResourceAsStream("fonts/" + font)) {
                if (in == null || Font.loadFont(in, 14) == null) {
                    System.err.println("Font not found: " + font); // the system font is used instead
                }
            } catch (IOException e) {
                System.err.println("Could not load " + font + ": " + e.getMessage());
            }
        }
    }

    /** Opens a file in the program made for it, or a folder in the computer's own file manager. */
    public static void openFile(Path file) {
        hostServices.showDocument(file.toUri().toString());
    }

    /** Opens a web page in the browser. */
    public static void openLink(String address) {
        hostServices.showDocument(address);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
