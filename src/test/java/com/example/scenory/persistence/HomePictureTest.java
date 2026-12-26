package com.example.scenory.persistence;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.scenory.persistence.HomePicture.Choice;

public class HomePictureTest {

    @TempDir
    Path folder;

    @Test
    public void startsWithTheSunset() {
        assertEquals(Choice.SUNSET, new HomePicture(folder.resolve("new")).getChoice());
    }

    @Test
    public void remembersTheChoice() {
        for (Choice choice : new Choice[] {Choice.MOONLIGHT, Choice.PLAIN, Choice.SUNSET}) {
            new HomePicture(folder.resolve("new")).setChoice(choice);
            assertEquals(choice, new HomePicture(folder.resolve("new")).getChoice());
        }
    }

    @Test
    public void keepsItsOwnCopyOfAPicture() throws IOException {
        Path original = Files.write(folder.resolve("photo.jpg"), new byte[] {1, 2, 3});
        Path store = folder.resolve("store");
        HomePicture picture = new HomePicture(store);
        assertFalse(picture.hasOwnPicture());
        picture.setOwnPicture(original);
        Files.delete(original);

        HomePicture later = new HomePicture(store);
        assertEquals(Choice.OWN, later.getChoice());
        assertArrayEquals(new byte[] {1, 2, 3}, Files.readAllBytes(later.getOwnPicture()));
    }

    @Test
    public void aMissingPictureOrADamagedFileGivesTheSunset() throws IOException {
        HomePicture picture = new HomePicture(folder);
        picture.setChoice(Choice.OWN);
        assertFalse(picture.hasOwnPicture());
        assertEquals(Choice.SUNSET, picture.getChoice());

        Files.writeString(folder.resolve("home.json"), "{ damaged");
        assertEquals(Choice.SUNSET, picture.getChoice());
        Files.writeString(folder.resolve("home.json"), "{\"homePicture\":\"SOMETHING NEW\"}");
        assertEquals(Choice.SUNSET, picture.getChoice());
        assertTrue(Files.exists(folder.resolve("home.json")));
    }
}
