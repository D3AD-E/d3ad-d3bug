package com.example.uiutils.common;

//import com.example.uiutils.UIUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;

public class GUIScreen extends Screen {
    public GUIScreen(Component title) {
		super(title);
	}

    @Override
    protected void init() {
        // Add your widgets here
        this.addRenderableWidget(Button.builder(Component.literal("Close without packet"), (button) -> {
            this.onClose();
        }).bounds(5, 5, 115, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("De-sync"), (button) -> {
            if (Minecraft.getInstance().getConnection() != null && Minecraft.getInstance().player != null) {
                Minecraft.getInstance().getConnection().send(new ServerboundContainerClosePacket(Minecraft.getInstance().player.containerMenu.containerId));
            } else {
//                UIUtils.LOGGER.warn("Minecraft network handler or player was null while using 'De-sync' in UI Utils.");
            }
        }).bounds(5, 35, 115, 20).build());

        // Add more widgets as needed
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(guiGraphics);
        super.render(guiGraphics, mouseX, mouseY, partialTicks);
    }
}