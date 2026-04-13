package com.d3ad.deadd3bug.gui;

import net.minecraft.client.Minecraft;

public abstract class TextElement extends GuiElement {

    private int indentX, indentY;
    private String text;
    
    public TextElement(String text) {
        this(text, 0, 0);
    }
    
    public TextElement(String text, int indentX, int indentY) {
        this.indentX = indentX;
        this.indentY = indentY;
        setText(text);
    }
    
    public void setText(String text) {
        Minecraft mc = Minecraft.getMinecraft();
        setWidth(mc.fontRendererObj.getStringWidth(text) + indentX);
        setHeight(mc.fontRendererObj.FONT_HEIGHT + indentY);
        this.text = text;
    }
    
    public String getText() {
        return text;
    }
    
    protected int getTextY() {
        return  getY() + indentY / 2;
    }
    
    protected int getTextX() {
        return getTextX(text);
    }
    
    protected int getTextX(String in) {
        Minecraft mc = Minecraft.getMinecraft();
        return getX() + (getWidth() - mc.fontRendererObj.getStringWidth(in)) / 2;
    }
}
