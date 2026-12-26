package com.example.scenory.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** Remembers which projects were used last, in a small file in the user's home folder. */
public class RecentProjects {

    public record Entry(Path file, String name, LocalDateTime lastUsed) { }

    private static final int MAX_ENTRIES = 12;
    private static final ObjectMapper JSON = new ObjectMapper();

    private final Path store;

    public RecentProjects() {
        this(Path.of(System.getProperty("user.home"), ".scenory", "recent.json"));
    }

    RecentProjects(Path store) {
        this.store = store;
    }

    /** The newest first, leaving out files that have been moved or deleted. */
    public List<Entry> list() {
        List<Entry> entries = new ArrayList<>();
        if (!Files.exists(store)) {
            return entries;
        }
        try {
            for (JsonNode node : JSON.readTree(store.toFile())) {
                Path file = Path.of(node.path("file").asText());
                if (Files.isRegularFile(file)) {
                    entries.add(new Entry(file, node.path("name").asText(),
                            LocalDateTime.parse(node.path("lastUsed").asText())));
                }
            }
        } catch (IOException | IllegalArgumentException | DateTimeParseException e) {
            System.err.println("Could not read the list of recent projects: " + e.getMessage());
        }
        return entries;
    }

    /** Moves a project to the top of the list. Failing to do so is not worth interrupting the user for. */
    public void add(Path file, String name) {
        List<Entry> entries = list();
        entries.removeIf(entry -> entry.file().equals(file));
        entries.add(0, new Entry(file, name, LocalDateTime.now()));

        ArrayNode root = JSON.createArrayNode();
        for (Entry entry : entries.subList(0, Math.min(MAX_ENTRIES, entries.size()))) {
            ObjectNode node = root.addObject();
            node.put("file", entry.file().toString());
            node.put("name", entry.name());
            node.put("lastUsed", entry.lastUsed().toString());
        }
        try {
            Files.createDirectories(store.getParent());
            JSON.writerWithDefaultPrettyPrinter().writeValue(store.toFile(), root);
        } catch (IOException e) {
            System.err.println("Could not save the list of recent projects: " + e.getMessage());
        }
    }
}
