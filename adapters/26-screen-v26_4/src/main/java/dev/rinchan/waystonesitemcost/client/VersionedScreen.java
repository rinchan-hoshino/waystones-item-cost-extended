package dev.rinchan.waystonesitemcost.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Screen base bridging the 26.4+ extractRenderState signature. */
abstract class VersionedScreen extends Screen {
    protected VersionedScreen(Component title) {
        super(title);
    }

    protected abstract void renderScreenContent(GuiGraphicsExtractor graphics);

    @Override
    public final void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        renderScreenContent(graphics);
    }
}
