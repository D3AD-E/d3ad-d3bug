package com.d3ad.deadd3bug.gui;

import net.minecraft.client.Minecraft;

@FunctionalInterface
public interface IDrawable {

    void draw(Minecraft mc, int mouseX, int mouseY);

}