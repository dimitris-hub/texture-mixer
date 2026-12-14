package dev.texturemixer.client;

import dev.texturemixer.compat.Compat;
import dev.texturemixer.core.MixerConfig;
import dev.texturemixer.core.OutputPackBuilder;
import dev.texturemixer.core.PackIndex;
import dev.texturemixer.core.PackScanner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Texture Mixer menu. Built only from vanilla widgets (no custom rendering) so the same
 * code works on 1.21.11 and 26.2.
 */
public class MixerScreen extends Screen {
    private enum Mode { LIST, PICK }

    private record Entry(Component label, Runnable action) {}

    private static final String G = "\u00a7a"; // green
    private static final String R = "\u00a7c"; // red
    private static final String GR = "\u00a77"; // gray
    private static final String W = "\u00a7f"; // white

    private final Screen parent;

    private Mode mode = Mode.LIST;
    private String category = "block";
    private String query = "";
    private int page = 0;
    private int listPage = 0;
    private PackIndex.Texture picking;
    private boolean busy;
    private boolean dirty;
    private String status = "";

    private Button header;
    private Button catButton;
    private Button rescanButton;
    private Button prevButton;
    private Button pageButton;
    private Button nextButton;
    private Button applyButton;
    private Button doneButton;
    private EditBox searchBox;
    private Button[] rows = new Button[0];
    private List<Entry> entries = List.of();

    public MixerScreen(Screen parent) {
        super(Component.literal("Texture Mixer"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int bw = Math.min(320, this.width - 20);
        int x = (this.width - bw) / 2;
        int gap = 4;

        header = Button.builder(Component.empty(), b -> {}).bounds(x, 8, bw, 20).build();
        header.active = false;
        this.addRenderableWidget(header);

        int catW = 70;
        int rescanW = 64;
        int searchW = bw - catW - rescanW - 2 * gap;

        searchBox = new EditBox(this.font, x, 34, searchW, 20, Component.literal("Search"));
        searchBox.setHint(Component.literal("Search textures..."));
        searchBox.setMaxLength(64);
        searchBox.setValue(query);
        searchBox.setResponder(s -> {
            query = s;
            page = 0;
            refresh();
        });
        this.addRenderableWidget(searchBox);

        catButton = Button.builder(Component.empty(), b -> {
            category = category.equals("block") ? "item" : "block";
            page = 0;
            refresh();
        }).bounds(x + searchW + gap, 34, catW, 20).build();
        this.addRenderableWidget(catButton);

        rescanButton = Button.builder(Component.literal("Rescan"), b -> startScan())
                .bounds(x + searchW + gap + catW + gap, 34, rescanW, 20).build();
        this.addRenderableWidget(rescanButton);

        int rowsTop = 60;
        int footerTop = this.height - 54;
        int rowCount = Math.max(1, (footerTop - rowsTop - 2) / 22);
        rows = new Button[rowCount];
        for (int i = 0; i < rowCount; i++) {
            final int slot = i;
            rows[i] = Button.builder(Component.empty(), b -> onRowClick(slot))
                    .bounds(x, rowsTop + i * 22, bw, 20).build();
            this.addRenderableWidget(rows[i]);
        }

        int third = (bw - 2 * gap) / 3;
        prevButton = Button.builder(Component.literal("< Prev"), b -> changePage(-1))
                .bounds(x, footerTop, third, 20).build();
        pageButton = Button.builder(Component.empty(), b -> {})
                .bounds(x + third + gap, footerTop, third, 20).build();
        pageButton.active = false;
        nextButton = Button.builder(Component.literal("Next >"), b -> changePage(1))
                .bounds(x + 2 * (third + gap), footerTop, third, 20).build();
        this.addRenderableWidget(prevButton);
        this.addRenderableWidget(pageButton);
        this.addRenderableWidget(nextButton);

        int half = (bw - gap) / 2;
        applyButton = Button.builder(Component.empty(), b -> apply())
                .bounds(x, this.height - 28, half, 20).build();
        doneButton = Button.builder(Component.empty(), b -> onClose())
                .bounds(x + half + gap, this.height - 28, half, 20).build();
        this.addRenderableWidget(applyButton);
        this.addRenderableWidget(doneButton);

        this.setInitialFocus(searchBox);

        if (MixerState.index() == null && !MixerState.scanning()) {
            startScan();
        }
        refresh();
    }

    // ---------------------------------------------------------------- state / refresh

    private void refresh() {
        if (header == null) {
            return;
        }
        boolean list = mode == Mode.LIST;
        entries = list ? buildListEntries() : buildPickEntries();

        int pages = Math.max(1, (entries.size() + rows.length - 1) / rows.length);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < rows.length; i++) {
            int idx = page * rows.length + i;
            if (idx < entries.size()) {
                rows[i].visible = true;
                rows[i].setMessage(entries.get(idx).label());
            } else {
                rows[i].visible = false;
            }
        }
        pageButton.setMessage(Component.literal("Page " + (page + 1) + "/" + pages));
        prevButton.active = page > 0;
        nextButton.active = page < pages - 1;

        searchBox.visible = list;
        catButton.visible = list;
        rescanButton.visible = list;
        rescanButton.active = !MixerState.scanning();
        catButton.setMessage(Component.literal(category.equals("block") ? "Blocks" : "Items"));
        doneButton.setMessage(Component.literal(list ? "Done" : "< Back"));

        applyButton.active = !busy && !MixerState.scanning();
        applyButton.setMessage(Component.literal(busy ? "Building..." : dirty ? "Apply & Reload *" : "Apply & Reload"));

        String title;
        if (MixerState.scanning()) {
            title = "Scanning resource packs...";
        } else if (!status.isEmpty()) {
            title = status;
        } else if (!list && picking != null) {
            title = "Pick a pack for: " + picking.displayName();
        } else {
            PackIndex idx = MixerState.index();
            int n = idx == null ? 0 : idx.packCount;
            title = "Texture Mixer - " + n + " packs found";
        }
        header.setMessage(Component.literal(title));
    }

    private List<Entry> buildListEntries() {
        List<Entry> out = new ArrayList<>();
        PackIndex idx = MixerState.index();
        if (idx == null) {
            return out;
        }
        MixerConfig cfg = MixerState.config();
        String q = query.trim().toLowerCase(Locale.ROOT);
        for (PackIndex.Texture t : idx.textures.values()) {
            if (!t.category.equals(category)) {
                continue;
            }
            if (!q.isEmpty() && !t.key.contains(q)) {
                continue;
            }
            String name = t.displayName();
            if (!t.namespace.equals("minecraft")) {
                name += " " + GR + "(" + t.namespace + ")";
            }
            String eq = cfg.equipped.get(t.key);
            String label;
            if (eq == null) {
                label = name + " " + GR + "[" + t.sources.size() + (t.sources.size() == 1 ? " pack]" : " packs]");
            } else if (t.sources.containsKey(eq)) {
                label = W + name + " " + G + "> " + eq;
            } else {
                label = W + name + " " + R + "> " + eq + " (missing)";
            }
            out.add(new Entry(Component.literal(label), () -> {
                picking = t;
                listPage = page;
                mode = Mode.PICK;
                page = 0;
                status = "";
                refresh();
            }));
        }
        return out;
    }

    private List<Entry> buildPickEntries() {
        List<Entry> out = new ArrayList<>();
        if (picking == null) {
            return out;
        }
        final PackIndex.Texture t = picking;
        String current = MixerState.config().equipped.get(t.key);

        out.add(new Entry(
                Component.literal((current == null ? G + "[x] " : "    ") + W + "Default (vanilla)"),
                () -> equip(t, null)));
        for (String pack : t.sources.keySet()) {
            boolean on = pack.equals(current);
            out.add(new Entry(
                    Component.literal((on ? G + "[x] " : "    ") + W + pack),
                    () -> equip(t, pack)));
        }
        return out;
    }

    private void equip(PackIndex.Texture t, String pack) {
        MixerState.config().equip(t.key, pack);
        MixerState.saveConfig();
        dirty = true;
        status = "";
        mode = Mode.LIST;
        page = listPage;
        refresh();
    }

    // ---------------------------------------------------------------- actions

    private void onRowClick(int slot) {
        int idx = page * rows.length + slot;
        if (idx >= 0 && idx < entries.size()) {
            entries.get(idx).action().run();
        }
    }

    private void changePage(int delta) {
        page += delta;
        refresh();
    }

    private void startScan() {
        if (MixerState.scanning()) {
            return;
        }
        MixerState.setScanning(true);
        status = "";
        refresh();
        final Minecraft mc = Minecraft.getInstance();
        Thread t = new Thread(() -> {
            PackIndex idx = PackScanner.scan(MixerState.packsDir());
            mc.execute(() -> {
                MixerState.setIndex(idx);
                MixerState.setScanning(false);
                page = 0;
                refresh();
            });
        }, "TextureMixer-Scan");
        t.setDaemon(true);
        t.start();
    }

    private void apply() {
        PackIndex idx = MixerState.index();
        if (busy || idx == null) {
            return;
        }
        busy = true;
        status = "";
        refresh();
        final Minecraft mc = Minecraft.getInstance();
        final MixerConfig cfg = MixerState.config();
        Thread t = new Thread(() -> {
            OutputPackBuilder.Result result = null;
            Exception error = null;
            try {
                result = OutputPackBuilder.build(MixerState.packsDir(), idx, cfg);
            } catch (Exception e) {
                error = e;
            }
            final OutputPackBuilder.Result r = result;
            final Exception err = error;
            mc.execute(() -> {
                busy = false;
                if (err != null) {
                    status = R + "Build failed: " + err.getMessage();
                    refresh();
                    return;
                }
                dirty = false;
                boolean enabled = PackActivator.activateAndReload(mc);
                if (!enabled) {
                    status = R + "Enable '" + OutputPackBuilder.PACK_DIR + "' in Resource Packs";
                } else {
                    status = G + "Applied " + r.written + " textures"
                            + (r.missing > 0 ? " (" + r.missing + " missing)" : "");
                }
                refresh();
            });
        }, "TextureMixer-Build");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY > 0) {
            changePage(-1);
            return true;
        } else if (scrollY < 0) {
            changePage(1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        if (mode == Mode.PICK) {
            mode = Mode.LIST;
            page = listPage;
            refresh();
        } else {
            Compat.openScreen(Minecraft.getInstance(), parent);
        }
    }
}
