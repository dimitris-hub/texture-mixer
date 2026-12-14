package dev.texturemixer.core;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Builds the single generated resource pack ("TextureMixer_Output") that contains
 * exactly the textures you equipped, copied out of your other packs.
 */
public final class OutputPackBuilder {
    public static final String PACK_DIR = "TextureMixer_Output";

    // min_format/max_format = "works on any version from 1.21.9 up" (no exact pack_format needed).
    private static final String MCMETA = """
            {
              "pack": {
                "description": "Texture Mixer output (auto-generated, do not edit)",
                "min_format": 65,
                "max_format": 9999
              }
            }
            """;

    public static final class Result {
        public int written;
        public int missing;
    }

    private OutputPackBuilder() {}

    public static Result build(Path packsDir, PackIndex index, MixerConfig config) throws IOException {
        Path out = packsDir.resolve(PACK_DIR);
        deleteRecursively(out);
        Files.createDirectories(out);
        Files.writeString(out.resolve("pack.mcmeta"), MCMETA, StandardCharsets.UTF_8);

        Result result = new Result();

        // Group by pack so each zip is opened once.
        Map<String, List<PackIndex.Source>> byPack = new TreeMap<>();
        for (Map.Entry<String, String> e : config.equipped.entrySet()) {
            PackIndex.Texture t = index.textures.get(e.getKey());
            PackIndex.Source s = t == null ? null : t.sources.get(e.getValue());
            if (s == null) {
                result.missing++;
                continue;
            }
            byPack.computeIfAbsent(e.getValue(), k -> new ArrayList<>()).add(s);
        }

        for (List<PackIndex.Source> sources : byPack.values()) {
            PackIndex.Source first = sources.get(0);
            if (first.zip) {
                try (ZipFile zf = new ZipFile(first.packPath.toFile())) {
                    for (PackIndex.Source s : sources) {
                        copyFromZip(zf, s.entry, out);
                        result.written++;
                    }
                }
            } else {
                for (PackIndex.Source s : sources) {
                    copyFromDir(s.packPath, s.entry, out);
                    result.written++;
                }
            }
        }
        return result;
    }

    private static void copyFromZip(ZipFile zf, String entry, Path outRoot) throws IOException {
        copyZipEntry(zf, entry, outRoot.resolve(entry));
        String meta = entry + ".mcmeta";
        if (zf.getEntry(meta) != null) {
            copyZipEntry(zf, meta, outRoot.resolve(meta));
        }
    }

    private static void copyZipEntry(ZipFile zf, String name, Path dest) throws IOException {
        ZipEntry e = zf.getEntry(name);
        if (e == null) {
            return;
        }
        Files.createDirectories(dest.getParent());
        try (InputStream in = zf.getInputStream(e)) {
            Files.copy(in, dest, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void copyFromDir(Path pack, String entry, Path outRoot) throws IOException {
        Path src = pack.resolve(entry);
        Path dest = outRoot.resolve(entry);
        Files.createDirectories(dest.getParent());
        Files.copy(src, dest, StandardCopyOption.REPLACE_EXISTING);
        Path meta = pack.resolve(entry + ".mcmeta");
        if (Files.isRegularFile(meta)) {
            Files.copy(meta, outRoot.resolve(entry + ".mcmeta"), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void deleteRecursively(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path p : (Iterable<Path>) walk.sorted(Comparator.reverseOrder())::iterator) {
                Files.delete(p);
            }
        }
    }
}
