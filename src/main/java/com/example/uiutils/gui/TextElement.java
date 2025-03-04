package com.example.uiutils.gui;

import net.minecraft.client.Minecraft;

public abstract class TextElement extends GuiElement {

    private int indentX, indentY;
    private String text;
    
    public TextElement(String text) {
        this(text, 0, 0);
    }
    
    public TextElement(String text,  int indentX, int indentY) {
        this.indentX = indentX;
        this.indentY = indentY;
        setText(text);
    }
    
    public void setText(String text) {
    	Minecraft mc = Minecraft.getInstance();
        setWidth(mc.font.width(text) + indentX);
        setHeight(mc.font.lineHeight + indentY);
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
    	Minecraft mc = Minecraft.getInstance();
    	return getX() + (getWidth() - mc.font.width(text)) / 2;
    }
}
