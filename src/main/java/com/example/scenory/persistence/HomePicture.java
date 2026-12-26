package com.example.scenory.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** Remembers which picture is behind the start screen. */
public class HomePicture {

    public enum Choice { SUNSET, MOONLIGHT, OWN, PLAIN }

    private static final String KEY = "homePicture";
    private static final ObjectMapper JSON = new ObjectMapper();

    private final Path settings;
    private final Path ownPicture;

    public HomePicture() {
        this(Path.of(System.getProperty("user.home"), ".scenory"));
    }

    HomePicture(Path folder) {
        settings = folder.resolve("home.json");
        ownPicture = folder.resolve("home-picture");
    }

    public Choice getChoice() {
        if (Files.exists(settings)) {
            try {
                Choice choice = Choice.valueOf(JSON.readTree(settings.toFile()).path(KEY).asText());
                return choice == Choice.OWN && !hasOwnPicture() ? Choice.SUNSET : choice;
            } catch (IOException | IllegalArgumentException e) {
                System.err.println("Could not read the start screen settings: " + e.getMessage());
            }
        }
        return Choice.SUNSET;
    }

    /** Failing to remember this is not worth interrupting the user for. */
    public void setChoice(Choice choice) {
        ObjectNode root = JSON.createObjectNode();
        root.put(KEY, choice.name());
        try {
            Files.createDirectories(settings.getParent());
            JSON.writeValue(settings.toFile(), root);
        } catch (IOException e) {
            System.err.println("Could not save the start screen settings: " + e.getMessage());
        }
    }

    public boolean hasOwnPicture() {
        return Files.isRegularFile(ownPicture);
    }

    public Path getOwnPicture() {
        return ownPicture;
    }

    /** Keeps a copy, so the start screen still has it when the original is moved or deleted. */
    public void setOwnPicture(Path picture) throws IOException {
        Files.createDirectories(ownPicture.getParent());
        Files.copy(picture, ownPicture, StandardCopyOption.REPLACE_EXISTING);
        setChoice(Choice.OWN);
    }
}
