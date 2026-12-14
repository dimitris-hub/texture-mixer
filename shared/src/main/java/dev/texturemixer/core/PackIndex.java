package dev.texturemixer.core;

import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

/** Everything found while scanning the resourcepacks folder. */
public final class PackIndex {

    /** Where one pack's copy of a texture lives. */
    public static final class Source {
        public final String packName;
        public final Path packPath;
        public final boolean zip;
        /** Path inside the pack, e.g. assets/minecraft/textures/block/stone.png */
        public final String entry;

        Source(String packName, Path packPath, boolean zip, String entry) {
            this.packName = packName;
            this.packPath = packPath;
            this.zip = zip;
            this.entry = entry;
        }
    }

    /** One texture (e.g. minecraft:block/stone) and every pack that provides it. */
    public static final class Texture {
        /** Unique key, e.g. minecraft:block/stone */
        public final String key;
        public final String namespace;
        /** Path under textures/, without extension, e.g. block/stone */
        public final String path;
        /** "block" or "item" */
        public final String category;
        public final Map<String, Source> sources = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        Texture(String namespace, String path) {
            this.namespace = namespace;
            this.path = path;
            this.category = path.substring(0, path.indexOf('/'));
            this.key = namespace + ":" + path;
        }

        /** Name without the block/ or item/ prefix. */
        public String displayName() {
            return path.substring(category.length() + 1);
        }
    }

    public final Map<String, Texture> textures = new TreeMap<>();
    public int packCount;

    void add(String namespace, String path, Source source) {
        Texture t = textures.computeIfAbsent(namespace + ":" + path, k -> new Texture(namespace, path));
        t.sources.putIfAbsent(source.packName, source);
    }
}
