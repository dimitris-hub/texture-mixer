package dev.texturemixer.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Scans a resourcepacks folder (zips and unzipped folders) for block and item textures. */
public final class PackScanner {
    private static final System.Logger LOG = System.getLogger("TextureMixer");
    private static final Pattern TEXTURE =
            Pattern.compile("^assets/([a-z0-9_.-]+)/textures/((?:block|item)/.+)\\.png$");

    private PackScanner() {}

    public static PackIndex scan(Path packsDir) {
        PackIndex index = new PackIndex();
        if (!Files.isDirectory(packsDir)) {
            return index;
        }
        List<Path> children;
        try (Stream<Path> s = Files.list(packsDir)) {
            children = s.sorted().toList();
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "Could not list " + packsDir, e);
            return index;
        }
        for (Path p : children) {
            String name = p.getFileName().toString();
            if (name.equals(OutputPackBuilder.PACK_DIR)) {
                continue; // never read our own output
            }
            try {
                if (Files.isDirectory(p)) {
                    scanDirectory(index, name, p);
                    index.packCount++;
                } else if (name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
                    scanZip(index, name, p);
                    index.packCount++;
                }
            } catch (Exception e) {
                LOG.log(System.Logger.Level.WARNING, "Skipping unreadable pack " + name, e);
            }
        }
        return index;
    }

    private static void scanDirectory(PackIndex index, String name, Path pack) throws IOException {
        Path assets = pack.resolve("assets");
        if (!Files.isDirectory(assets)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(assets)) {
            for (Path f : (Iterable<Path>) walk.filter(Files::isRegularFile)::iterator) {
                String rel = pack.relativize(f).toString().replace('\\', '/');
                Matcher m = TEXTURE.matcher(rel);
                if (m.matches()) {
                    index.add(m.group(1), m.group(2), new PackIndex.Source(name, pack, false, rel));
                }
            }
        }
    }

    private static void scanZip(PackIndex index, String name, Path pack) throws IOException {
        try (ZipFile zf = new ZipFile(pack.toFile())) {
            Enumeration<? extends ZipEntry> entries = zf.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                if (e.isDirectory()) {
                    continue;
                }
                Matcher m = TEXTURE.matcher(e.getName());
                if (m.matches()) {
                    index.add(m.group(1), m.group(2), new PackIndex.Source(name, pack, true, e.getName()));
                }
            }
        }
    }
}
