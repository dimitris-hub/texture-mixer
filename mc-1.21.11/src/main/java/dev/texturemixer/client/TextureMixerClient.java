package dev.texturemixer.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.texturemixer.compat.Compat;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class TextureMixerClient implements ClientModInitializer {
    private static KeyMapping openKey;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("texturemixer", "main"));

        openKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.texturemixer.open",
                InputConstants.Type.KEYSYM,
                InputConstants.KEY_K,
                category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.consumeClick()) {
                Compat.openScreen(client, new MixerScreen(null));
            }
        });
    }
}
