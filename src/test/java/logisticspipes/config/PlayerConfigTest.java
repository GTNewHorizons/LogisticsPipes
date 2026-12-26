package logisticspipes.config;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.UUID;
import java.util.zip.GZIPOutputStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import logisticspipes.utils.PlayerIdentifier;

class PlayerConfigTest {

    private static final int DEFAULT = new PlayerConfig(null).getRenderPipeDistance();

    @TempDir
    File folder;

    private final UUID id = UUID.randomUUID();
    private final String name = "Player" + (id.hashCode() & 0xFFFF);
    private File idFile;
    private File nameFile;

    @BeforeEach
    void setUp() {
        idFile = new File(folder, id + ".info");
        nameFile = new File(folder, name + ".info");
    }

    private PlayerConfig load() {
        PlayerConfig config = new PlayerConfig(PlayerIdentifier.get(name, id));
        config.readFromFolder(folder);
        return config;
    }

    private void save(File file, int distance) throws IOException {
        UUID other = UUID.randomUUID();
        PlayerConfig config = new PlayerConfig(PlayerIdentifier.get("Other", other));
        config.setRenderPipeDistance(distance);
        config.writeToFolder(folder);
        Files.move(new File(folder, other + ".info").toPath(), file.toPath());
    }

    @Test
    void movesSettingsFromNameToId() throws IOException {
        save(nameFile, 20);
        PlayerConfig config = load();
        assertEquals(20, config.getRenderPipeDistance());
        assertTrue(nameFile.exists(), "kept until saved");

        config.writeToFolder(folder);
        assertFalse(nameFile.exists());
        assertEquals(20, load().getRenderPipeDistance());
    }

    @Test
    void prefersSettingsSavedUnderId() throws IOException {
        save(nameFile, 20);
        save(idFile, 30);
        PlayerConfig config = load();
        assertEquals(30, config.getRenderPipeDistance());

        config.writeToFolder(folder);
        assertFalse(nameFile.exists());
        assertEquals(30, load().getRenderPipeDistance());
    }

    @Test
    void keepsUnreadableFilesUntilSettingsChange() throws IOException {
        ByteArrayOutputStream invalidTag = new ByteArrayOutputStream();
        try (OutputStream out = new GZIPOutputStream(invalidTag)) {
            out.write(new byte[] { 10, 0, 0, 99, 0, 0 });
        }
        checkUnreadable(new byte[] { 1, 2, 3 });
        checkUnreadable(invalidTag.toByteArray());
    }

    private void checkUnreadable(byte[] content) throws IOException {
        for (File file : new File[] { nameFile, idFile }) {
            Files.write(file.toPath(), content);
            PlayerConfig config = load();
            assertEquals(DEFAULT, config.getRenderPipeDistance());
            config.writeToFolder(folder);
            assertArrayEquals(content, Files.readAllBytes(file.toPath()));
            if (file == nameFile) {
                assertFalse(idFile.exists());
            }

            PlayerConfig changed = new PlayerConfig(null);
            changed.setRenderPipeDistance(40);
            changed.applyTo(config);
            config.writeToFolder(folder);
            assertEquals(40, load().getRenderPipeDistance());
            Files.delete(idFile.toPath());
            Files.deleteIfExists(nameFile.toPath());
        }
    }

    @Test
    void keepsOldFileWhenSavingFails() throws IOException {
        save(nameFile, 20);
        PlayerConfig config = load();
        File blocked = new File(idFile.getPath() + ".tmp");
        assertTrue(blocked.mkdir());
        config.writeToFolder(folder);
        assertTrue(nameFile.exists());

        assertTrue(blocked.delete());
        assertEquals(20, load().getRenderPipeDistance());

        File inside = new File(idFile, "file");
        assertTrue(inside.mkdirs());
        config.writeToFolder(folder);
        assertTrue(nameFile.exists());
    }

    @Test
    void keepsPreviousSettingsWhenSavingFails() throws IOException {
        save(idFile, 30);
        PlayerConfig config = load();
        config.setRenderPipeDistance(40);
        File blocked = new File(idFile.getPath() + ".tmp");
        assertTrue(blocked.mkdir());
        config.writeToFolder(folder);
        assertEquals(30, load().getRenderPipeDistance());

        assertTrue(blocked.delete());
        config.writeToFolder(folder);
        assertEquals(40, load().getRenderPipeDistance());
        assertFalse(blocked.exists());
    }

    @Test
    void savesUnderIdWhenNameIsNoFileName() {
        PlayerConfig config = new PlayerConfig(PlayerIdentifier.get("Con", id));
        config.readFromFolder(folder);
        config.setRenderPipeDistance(40);
        config.writeToFolder(folder);
        assertFalse(new File(folder, "names/Con.info").exists());

        config = new PlayerConfig(PlayerIdentifier.get("Con", id));
        config.readFromFolder(folder);
        assertEquals(40, config.getRenderPipeDistance());
    }
}
