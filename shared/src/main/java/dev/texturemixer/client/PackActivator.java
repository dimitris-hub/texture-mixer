package dev.texturemixer.client;

import dev.texturemixer.core.OutputPackBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.PackRepository;

import java.util.ArrayList;
import java.util.List;

/** Makes sure the generated pack is enabled at the top of the stack, then reloads resources. */
public final class PackActivator {
    private static final System.Logger LOG = System.getLogger("TextureMixer");

    private PackActivator() {}

    /** @return true if the generated pack was found and is enabled. */
    public static boolean activateAndReload(Minecraft mc) {
        String id = "file/" + OutputPackBuilder.PACK_DIR;
        boolean found = false;
        boolean optionsReloaded = false;
        try {
            PackRepository repo = mc.getResourcePackRepository();
            repo.reload();
            if (repo.getAvailableIds().contains(id)) {
                found = true;
                List<String> selected = new ArrayList<>(repo.getSelectedIds());
                boolean alreadyOnTop = !selected.isEmpty() && selected.get(selected.size() - 1).equals(id);
                if (!alreadyOnTop) {
                    selected.remove(id);
                    selected.add(id); // last = highest priority
                    repo.setSelected(selected);
                    // Saves options.txt and triggers a reload itself because the pack list changed.
                    mc.options.updateResourcePacks(repo);
                    optionsReloaded = true;
                }
            }
        } catch (Throwable t) {
            LOG.log(System.Logger.Level.WARNING, "Could not auto-enable the generated pack", t);
        }
        if (!optionsReloaded) {
            mc.reloadResourcePacks();
        }
        return found;
    }
}
