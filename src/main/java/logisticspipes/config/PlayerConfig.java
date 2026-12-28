package logisticspipes.config;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;

import logisticspipes.network.LPDataInputStream;
import logisticspipes.network.LPDataOutputStream;
import logisticspipes.network.PacketHandler;
import logisticspipes.network.packets.PlayerConfigToServerPacket;
import logisticspipes.proxy.MainProxy;
import logisticspipes.proxy.SimpleServiceLocator;
import logisticspipes.utils.PlayerIdentifier;
import lombok.Getter;

public class PlayerConfig {

    private static final Lock fileAccesLock = new ReentrantLock();

    private final PlayerIdentifier playerIdent;

    private boolean useNewRenderer = true;

    private boolean useVBORenderer = false;

    @Getter
    private boolean useFallbackRenderer = true;

    @Getter
    private int renderPipeDistance = 48;

    @Getter
    private int renderPipeContentDistance = 24;

    @Getter
    private boolean isUninitialised;

    /** Settings file named after the player, removed once the settings are saved under the player's id */
    private File oldFile;

    /** The settings file exists but couldn't be read, so it is kept until the client sends its settings */
    private boolean readFailed;

    public PlayerConfig(PlayerIdentifier ident) {
        this(false, ident);
    }

    public PlayerConfig(boolean uninitialised, PlayerIdentifier ident) {
        isUninitialised = uninitialised;
        playerIdent = ident;
    }

    public void setUseNewRenderer(boolean flag) {
        useNewRenderer = flag;
    }

    public void setUseVBORenderer(boolean flag) {
        useVBORenderer = flag;
    }

    public void setUseFallbackRenderer(boolean flag) {
        useFallbackRenderer = flag;
    }

    public void setRenderPipeDistance(int dist) {
        renderPipeDistance = dist;
    }

    public void setRenderPipeContentDistance(int dist) {
        renderPipeContentDistance = dist;
    }

    public void sendUpdate() {
        MainProxy.sendPacketToServer(PacketHandler.getPacket(PlayerConfigToServerPacket.class).setConfig(this));
    }

    public void writeData(LPDataOutputStream data) throws IOException {
        data.writeBoolean(useNewRenderer);
        data.writeBoolean(useVBORenderer);
        data.writeBoolean(useFallbackRenderer);
        data.writeInt(renderPipeDistance);
        data.writeInt(renderPipeContentDistance);
    }

    public void readData(LPDataInputStream data) throws IOException {
        useNewRenderer = data.readBoolean();
        useVBORenderer = data.readBoolean();
        useFallbackRenderer = data.readBoolean();
        renderPipeDistance = data.readInt();
        renderPipeContentDistance = data.readInt();
        isUninitialised = false;
    }

    public void readFromFile() {
        World world = DimensionManager.getWorld(0);
        if (world == null) {
            new UnsupportedOperationException("Dimension 0 doesn't have a world? Couldn't load LP's player config.")
                    .printStackTrace();
            return;
        }
        readFromFolder(new File(world.getSaveHandler().getWorldDirectory(), "logisticspipes"));
    }

    void readFromFolder(File lpData) {
        File lpNameLookup = new File(lpData, "names");
        NBTTagCompound lpUserData = null;
        lpNameLookup.mkdirs();
        if (playerIdent.getId() == null && playerIdent.canUseUsernameAsFileName()) {
            File lookup = new File(lpNameLookup, playerIdent.getUsername() + ".info");
            if (lookup.exists()) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(new GZIPInputStream(new FileInputStream(lookup))))) {
                    String uid = reader.readLine();
                    if (uid != null) {
                        playerIdent.setID(UUID.fromString(uid));
                    }
                } catch (IOException | IllegalArgumentException e) {
                    // Without a readable id we use the name.
                }
            }
        }
        File idFile = playerIdent.getId() == null ? null : new File(lpData, playerIdent.getId().toString() + ".info");
        File nameFile = playerIdent.canUseUsernameAsFileName() ? new File(lpData, playerIdent.getUsername() + ".info")
                : null;
        if (idFile != null && idFile.exists()) {
            lpUserData = readSettings(idFile);
        } else if (nameFile != null && nameFile.exists()) {
            lpUserData = readSettings(nameFile);
        }
        if (lpUserData == null) {
            return;
        }
        oldFile = nameFile;
        useNewRenderer = lpUserData.getBoolean("useNewRenderer");
        useVBORenderer = lpUserData.getBoolean("useVBORenderer");
        renderPipeDistance = lpUserData.getInteger("renderPipeDistance");
        renderPipeContentDistance = lpUserData.getInteger("renderPipeContentDistance");
        useFallbackRenderer = lpUserData.getBoolean("useFallbackRenderer");
        isUninitialised = false;
    }

    public void writeToFile() {
        World world = DimensionManager.getWorld(0);
        if (world == null) {
            new UnsupportedOperationException("Dimension 0 doesn't have a world? Couldn't load LP's player config.")
                    .printStackTrace();
            return;
        }
        writeToFolder(new File(world.getSaveHandler().getWorldDirectory(), "logisticspipes"));
    }

    void writeToFolder(File lpData) {
        File lpNameLookup = new File(lpData, "names");
        NBTTagCompound lpUserData = new NBTTagCompound();
        lpUserData.setBoolean("useNewRenderer", useNewRenderer);
        lpUserData.setBoolean("useVBORenderer", useVBORenderer);
        lpUserData.setBoolean("useFallbackRenderer", useFallbackRenderer);
        lpUserData.setInteger("renderPipeDistance", renderPipeDistance);
        lpUserData.setInteger("renderPipeContentDistance", renderPipeContentDistance);
        if (playerIdent.getId() != null && playerIdent.canUseUsernameAsFileName()) {
            File lookup = new File(lpNameLookup, playerIdent.getUsername() + ".info");
            if (lookup.exists()) {
                lookup.delete();
            }
            try (PrintWriter writer = new PrintWriter(new GZIPOutputStream(new FileOutputStream(lookup)))) {
                writer.println(playerIdent.getId().toString());
            } catch (IOException e) {
                // If we can't save it, so be it.
            }
        }
        if (readFailed) {
            return;
        }
        if (playerIdent.getId() != null) {
            boolean saved = writeSettings(new File(lpData, playerIdent.getId().toString() + ".info"), lpUserData);
            if (saved && oldFile != null) {
                oldFile.delete();
                oldFile = null;
            }
        } else if (playerIdent.canUseUsernameAsFileName()) {
            writeSettings(new File(lpData, playerIdent.getUsername() + ".info"), lpUserData);
        }
    }

    private NBTTagCompound readSettings(File file) {
        fileAccesLock.lock();
        try (FileInputStream in = new FileInputStream(file)) {
            return CompressedStreamTools.readCompressed(in);
        } catch (IOException | RuntimeException e) {
            // Damaged data can throw both. Just fall back to the default.
            readFailed = true;
            return null;
        } finally {
            fileAccesLock.unlock();
        }
    }

    private static boolean writeSettings(File file, NBTTagCompound settings) {
        // Write a new file first, so a failed save leaves the previous one intact
        File newFile = new File(file.getPath() + ".tmp");
        fileAccesLock.lock();
        try {
            try (FileOutputStream out = new FileOutputStream(newFile)) {
                CompressedStreamTools.writeCompressed(settings, out);
            }
            try {
                Files.move(newFile.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE);
                return true;
            } catch (InvalidPathException e) {
                // The system encoding can't represent the path, which only File supports
                return newFile.renameTo(file);
            }
        } catch (IOException e) {
            // If we can't save them, so be it.
            return false;
        } finally {
            fileAccesLock.unlock();
        }
    }

    public void applyTo(PlayerConfig playerConfig) {
        playerConfig.renderPipeContentDistance = renderPipeContentDistance;
        playerConfig.renderPipeDistance = renderPipeDistance;
        playerConfig.useNewRenderer = useNewRenderer;
        playerConfig.useVBORenderer = useVBORenderer;
        playerConfig.useFallbackRenderer = useFallbackRenderer;
        playerConfig.isUninitialised = false;
        playerConfig.readFailed = false;
    }

    public boolean isUseNewRenderer() {
        return useNewRenderer && SimpleServiceLocator.cclProxy.isActivated();
    }

    public boolean isUseVBORenderer() {
        return useVBORenderer && SimpleServiceLocator.cclProxy.isActivated();
    }
}
