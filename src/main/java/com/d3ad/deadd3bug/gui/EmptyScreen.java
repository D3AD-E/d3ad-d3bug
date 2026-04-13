package com.d3ad.deadd3bug.gui;

import net.minecraft.client.gui.GuiScreen;

public class EmptyScreen extends GuiScreen {

    public EmptyScreen() {
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
