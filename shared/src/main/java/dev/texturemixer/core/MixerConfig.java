package dev.texturemixer.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

/** Which pack is equipped for which texture. Saved as JSON in the config folder. */
public final class MixerConfig {
    private static final System.Logger LOG = System.getLogger("TextureMixer");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** texture key (e.g. minecraft:block/stone) -> pack name (file or folder name). */
    public Map<String, String> equipped = new TreeMap<>();

    public static MixerConfig load(Path file) {
        try {
            if (Files.isRegularFile(file)) {
                MixerConfig c = GSON.fromJson(Files.readString(file), MixerConfig.class);
                if (c != null) {
                    if (c.equipped == null) {
                        c.equipped = new TreeMap<>();
                    }
                    return c;
                }
            }
        } catch (Exception e) {
            LOG.log(System.Logger.Level.WARNING, "Could not read " + file + ", starting empty", e);
        }
        return new MixerConfig();
    }

    public void save(Path file) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(this));
        } catch (IOException e) {
            LOG.log(System.Logger.Level.ERROR, "Could not save " + file, e);
        }
    }

    /** Pass null to go back to the default texture. */
    public void equip(String textureKey, String packName) {
        if (packName == null) {
            equipped.remove(textureKey);
        } else {
            equipped.put(textureKey, packName);
        }
    }
}
