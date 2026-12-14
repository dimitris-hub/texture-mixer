package dev.texturemixer.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** The only places where 1.21.11 and 26.2 differ for the shared UI code. */
public final class Compat {
    private Compat() {}

    public static void openScreen(Minecraft mc, Screen screen) {
        mc.setScreen(screen);
    }
}
