package com.d3ad.deadd3bug.gui;

import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;

public class ButtonElement extends TextElement {
    
    private int bgColor, hoverColor, selectColor, textColor, selectTextColor, hoverTextColor;
    private final Consumer<ButtonElement> onPress;
    public ButtonElement(String text, Consumer<ButtonElement> onPress) {
        this(text,  Colors.DEEP_GRAY, Colors.BRIGHTER_BLUE, Colors.BRIGHTER_BLUE, Colors.ELECTRIC_BLUE, Colors.WHITE, Colors.WHITE, onPress);
    }
    
    public ButtonElement(String text,  int bgColor, int hoverColor, int selectColor, int textColor, int selectTextColor, int hoverTextColor, Consumer<ButtonElement> onPress) {
        super(text, 4, 2);
        this.selectTextColor = selectTextColor;
        this.hoverTextColor = hoverTextColor;
        this.selectColor = selectColor;
        this.hoverColor = hoverColor;
        this.textColor = textColor;
        this.bgColor = bgColor;
        this.onPress = onPress;
    }
    
    @Override public void onLeftClick() {
    	onPress.accept(this);
    }
    
    @Override public boolean click(int key) {
        return super.click(key);
    }
    
    @Override public void onDraw() {
        Minecraft mc = Minecraft.getMinecraft();
        Gui.drawRect(getX(), getY(), getMaxX(), getMaxY(), isSelected() ? selectColor : isHovered() ? hoverColor : bgColor);
        String out = getText();
        mc.fontRendererObj.drawString(out, getTextX(out), getTextY(), isSelected() ? selectTextColor : isHovered() ? hoverTextColor : textColor);
    }
    
    @Override public String toString() {
        return getText();
    }
    
}