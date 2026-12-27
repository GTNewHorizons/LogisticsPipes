package logisticspipes.utils;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

import lombok.Getter;
import lombok.experimental.Accessors;

@Accessors(chain = true)
public class PlayerIdentifier {

    private static final Map<UUID, PlayerIdentifier> idBased = new HashMap<>();
    private static final Map<String, PlayerIdentifier> nameBased = new HashMap<>();

    // One to 16 characters allowed in file names on every platform, and not a name Windows reserves
    private static final Pattern FILE_NAME = Pattern.compile(
            "(?i)(?!(con|prn|aux|nul|(com|lpt)[\\d\u00b9\u00b2\u00b3]) *(\\.|$))[^\\\\/:*?\"<>|\\p{Cntrl}]{1,16}");

    private PlayerIdentifier(String username, UUID id) {
        this.username = username;
        this.id = id;
    }

    @Getter
    private String username;

    @Getter
    private UUID id;

    public static PlayerIdentifier get(EntityPlayer player) {
        String name = player.getGameProfile().getName();
        UUID id = player.getGameProfile().getId();
        PlayerIdentifier ident = PlayerIdentifier.get(name, id);
        if (id != null) {
            // The profile knows the current name and id, saved data may not
            ident.setID(id);
            if (name != null && !name.isEmpty()) {
                ident.username = name;
            }
        }
        return ident;
    }

    public static PlayerIdentifier get(String username, UUID id) {
        if (PlayerIdentifier.idBased.containsKey(id)) {
            return PlayerIdentifier.idBased.get(id).setUsername(username);
        }
        PlayerIdentifier named = PlayerIdentifier.nameBased.get(username);
        // Names can move to another player, ids can't
        if (named != null && (id == null || named.id == null)) {
            return named;
        }
        if (id != null) {
            PlayerIdentifier ident = new PlayerIdentifier(username, id);
            PlayerIdentifier.idBased.put(id, ident);
            return ident;
        }
        if (username == null) {
            throw new NullPointerException();
        }
        PlayerIdentifier ident = new PlayerIdentifier(username, id);
        PlayerIdentifier.nameBased.put(username, ident);
        return ident;
    }

    public void writeToNBT(NBTTagCompound nbt, String prefix) {
        if (id != null) {
            nbt.setString(prefix + "_id", id.toString());
        }
        nbt.setString(prefix + "_name", username);
    }

    public static PlayerIdentifier readFromNBT(NBTTagCompound nbt, String prefix) {
        UUID id = null;
        if (nbt.hasKey(prefix + "_id")) {
            String tmp = nbt.getString(prefix + "_id");
            try {
                id = UUID.fromString(tmp);
            } catch (Exception ignored) {}
        }
        String username = nbt.getString(prefix + "_name");
        return PlayerIdentifier.get(username, id);
    }

    public static PlayerIdentifier convertFromUsername(String name) {
        return PlayerIdentifier.get(name, null);
    }

    public String getAsString() {
        return id != null ? id.toString() : username;
    }

    /**
     * @return whether the username can be used as a file name
     */
    public boolean canUseUsernameAsFileName() {
        return username != null && FILE_NAME.matcher(username).matches();
    }

    public PlayerIdentifier setUsername(String string) {
        if (username == null || username.isEmpty()) {
            username = string;
        }
        return this;
    }

    public PlayerIdentifier setID(UUID uuid) {
        if (id == null) {
            id = uuid;
            PlayerIdentifier.idBased.put(id, this);
        }
        return this;
    }
}
