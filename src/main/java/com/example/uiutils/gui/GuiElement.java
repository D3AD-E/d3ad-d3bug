package com.example.uiutils.gui;


import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public abstract class GuiElement extends InteractableElement implements IDrawable {
    private static final Logger LOGGER = LogManager.getLogger("Button");
    private boolean hovered, selected, hoverCheck;
    private int x, y, width, height;

    public GuiElement() {
        onInit();
    }

    public void setPos(int x, int y) {
        setX(x);
        setY(y);
    }

    public void setX(int x) {
        this.x = x;
    }

    public void setY(int y) {
        this.y = y;
    }

    public void setWidth(int width) {
        this.width = width;
    }

    public void setHeight(int height) {
        this.height = height;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getMaxX() {
        return getX() + getWidth();
    }

    public int getMaxY() {
        return getY() + getHeight();
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    public boolean isSelected() {
        return selected;
    }

    public boolean isHovered() {
        return hovered;
    }

    public void scroll(int dir, boolean withShift) {
        if (isHovered()) {
            onScroll(dir, withShift);
        }
    }

    public void keyTyped(char symb, int key) {
        if (isHovered()) {
            onKeyTyped(symb, key);
        }
    }

    public boolean click(int key) {
        if (isHovered()) {
            switch (key) {
            case 0:
            	LOGGER.info("CLICK");
                onLeftClick();
                break;
            case 1:
            	LOGGER.info("CLICK2");
                onRightClick();
                break;
            case 2:
               	LOGGER.info("CLICK3");
                onScrollClick();
                break;
            }
            return true;
        }
        return false;
    }


    @Override public void draw(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
    	   int mouseX = (int) (mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth());
           int mouseY = (int) (mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight());
        if (hovered = (mouseX >= getX() && mouseX < getMaxX()) && (mouseY >= getY() && mouseY < getMaxY())) {
            if (!hoverCheck) {
                hoverCheck = true;
                onHovered();
            }
        } else {
            if (hoverCheck) {
                hoverCheck = false;
                onDishovered();
            }
        }
        onDraw(graphics);
    }

}