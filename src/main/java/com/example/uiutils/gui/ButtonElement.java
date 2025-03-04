package com.example.uiutils.gui;

import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public class ButtonElement extends TextElement {
    
    private int bgColor, hoverColor, selectColor, textColor, selectTextColor, hoverTextColor;
    
    public ButtonElement(String text) {
        this(text,  Colors.TRANSPARENT, Colors.SKY, Colors.SKY, Colors.SKY, Colors.WHITE, Colors.WHITE);
    }
    
    public ButtonElement(String text,  int bgColor, int hoverColor, int selectColor, int textColor, int selectTextColor, int hoverTextColor) {
        super(text, 4, 2);
        this.selectTextColor = selectTextColor;
        this.hoverTextColor = hoverTextColor;
        this.selectColor = selectColor;
        this.hoverColor = hoverColor;
        this.textColor = textColor;
        this.bgColor = bgColor;
    }
    
    
    @Override public boolean click(int key) {
        return super.click(key);
    }
    
    @Override public void onDraw(GuiGraphics graphics) {
    	Minecraft mc = Minecraft.getInstance();
    	 RenderSystem.enableBlend();
         graphics.fill(getX(), getY(), getMaxX(), getMaxY(), isSelected() ? selectColor : isHovered() ? hoverColor : bgColor); // Semi-transparent black
         String out = getText();
         graphics.drawString(mc.font, out, getTextX(out), getTextY(), isSelected() ? selectTextColor : isHovered() ? hoverTextColor : textColor);
         RenderSystem.disableBlend();
    }
    
    @Override public String toString() {
        return getText();
    }
    
}