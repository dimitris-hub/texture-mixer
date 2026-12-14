package dev.texturemixer.client;

import dev.texturemixer.core.MixerConfig;
import dev.texturemixer.core.PackIndex;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

/** Shared state that survives the screen being re-created (resize, resource reload...). */
public final class MixerState {
    private static PackIndex index;
    private static boolean scanning;
    private static MixerConfig config;

    private MixerState() {}

    public static Path packsDir() {
        return FabricLoader.getInstance().getGameDir().resolve("resourcepacks");
    }

    public static Path configFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("texturemixer.json");
    }

    public static MixerConfig config() {
        if (config == null) {
            config = MixerConfig.load(configFile());
        }
        return config;
    }

    public static void saveConfig() {
        config().save(configFile());
    }

    public static PackIndex index() {
        return index;
    }

    public static void setIndex(PackIndex i) {
        index = i;
    }

    public static boolean scanning() {
        return scanning;
    }

    public static void setScanning(boolean s) {
        scanning = s;
    }
}
