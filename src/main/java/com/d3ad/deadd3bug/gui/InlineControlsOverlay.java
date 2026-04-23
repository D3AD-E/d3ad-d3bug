package com.d3ad.deadd3bug.gui;

import java.lang.reflect.Field;
import java.util.Iterator;
import java.util.List;

import com.d3ad.deadd3bug.ClientRuntime;
import com.d3ad.deadd3bug.common.SharedVariables;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;

public final class InlineControlsOverlay {
    private static final int BASE_ID = 880000;
    private static final Field BUTTON_LIST_FIELD = resolveButtonListField();

    private boolean visible;

    public void toggleForCurrentScreen(Minecraft minecraft, ClientRuntime runtime) {
        if (minecraft == null || !isEligible(minecraft.currentScreen)) {
            return;
        }

        visible = !visible;
        sync(minecraft, runtime);
    }

    public void sync(Minecraft minecraft, ClientRuntime runtime) {
        if (minecraft == null || runtime == null) {
            return;
        }

        GuiScreen screen = minecraft.currentScreen;
        if (!isEligible(screen)) {
            return;
        }

        List buttonList = getButtonList(screen);
        if (buttonList == null) {
            return;
        }

        removeButtons(buttonList);
        if (!visible) {
            return;
        }

        int x = 5;
        int y = 5;
        int width = 115;
        int height = 20;
        int gap = 5;

        buttonList.add(new InlineActionButton(BASE_ID, x, y, width, height, new LabelProvider() {
            @Override
            public String getLabel() {
                return "Close without packet";
            }
        }, new Runnable() {
            @Override
            public void run() {
                runtime.closeWithoutSending();
            }
        }, minecraft, runtime));
        y += height + gap;

        buttonList.add(new InlineActionButton(BASE_ID + 1, x, y, width, height, new LabelProvider() {
            @Override
            public String getLabel() {
                return "De-sync";
            }
        }, new Runnable() {
            @Override
            public void run() {
                runtime.deSync();
            }
        }, minecraft, runtime));
        y += height + gap;

        buttonList.add(new InlineActionButton(BASE_ID + 2, x, y, width, height, new LabelProvider() {
            @Override
            public String getLabel() {
                return "Send packets: " + runtime.isSendUiPacketsEnabled();
            }
        }, new Runnable() {
            @Override
            public void run() {
                runtime.toggleSendUiPackets();
            }
        }, minecraft, runtime));
        y += height + gap;

        buttonList.add(new InlineActionButton(BASE_ID + 3, x, y, width, height, new LabelProvider() {
            @Override
            public String getLabel() {
                return "Delay packets: " + runtime.isDelayUiPacketsEnabled();
            }
        }, new Runnable() {
            @Override
            public void run() {
                runtime.toggleDelayPackets();
            }
        }, minecraft, runtime));
        y += height + gap;

        buttonList.add(new InlineActionButton(BASE_ID + 4, x, y, width, height, new LabelProvider() {
            @Override
            public String getLabel() {
                return "Send delayed [" + runtime.getDelayedPacketCount() + "]";
            }
        }, new Runnable() {
            @Override
            public void run() {
                runtime.sendDelayedPackets();
            }
        }, minecraft, runtime));
        y += height + gap;

        buttonList.add(new InlineActionButton(BASE_ID + 5, x, y, 160, height, new LabelProvider() {
            @Override
            public String getLabel() {
                return "Send keep queue [" + runtime.getDelayedPacketCount() + "]";
            }
        }, new Runnable() {
            @Override
            public void run() {
                runtime.sendDelayedPacketsWithoutClearing();
            }
        }, minecraft, runtime));
        y += height + gap;

        buttonList.add(new InlineActionButton(BASE_ID + 6, x, y, 160, height, new LabelProvider() {
            @Override
            public String getLabel() {
                return "Send delayed x" + runtime.getRepeatMultiplier() + " [" + runtime.getDelayedPacketCount() + "]";
            }
        }, new Runnable() {
            @Override
            public void run() {
                runtime.sendDelayedPacketsUsingMultiplier();
            }
        }, minecraft, runtime));
        y += height + gap;

        buttonList.add(new InlineActionButton(BASE_ID + 7, x, y, 160, height, new LabelProvider() {
            @Override
            public String getLabel() {
                return "Send x" + runtime.getRepeatMultiplier() + " keep [" + runtime.getDelayedPacketCount() + "]";
            }
        }, new Runnable() {
            @Override
            public void run() {
                runtime.sendDelayedPacketsUsingMultiplierWithoutClearing();
            }
        }, minecraft, runtime));
        y += height + gap;

        buttonList.add(new InlineActionButton(BASE_ID + 8, x, y, 160, height, new LabelProvider() {
            @Override
            public String getLabel() {
                return "Send x" + runtime.getRepeatMultiplier() + " + disconnect [" + runtime.getDelayedPacketCount() + "]";
            }
        }, new Runnable() {
            @Override
            public void run() {
                runtime.sendDelayedPacketsUsingMultiplierAndDisconnect();
            }
        }, minecraft, runtime));
        y += height + gap;

        buttonList.add(new InlineActionButton(BASE_ID + 9, x, y, 160, height, new LabelProvider() {
            @Override
            public String getLabel() {
                return "Send queue + disconnect [" + runtime.getDelayedPacketCount() + "]";
            }
        }, new Runnable() {
            @Override
            public void run() {
                runtime.sendDelayedPacketsAndDisconnect();
            }
        }, minecraft, runtime));
        y += height + gap;

        buttonList.add(new InlineActionButton(BASE_ID + 10, x, y, width, height, new LabelProvider() {
            @Override
            public String getLabel() {
                return "Save GUI";
            }
        }, new Runnable() {
            @Override
            public void run() {
                runtime.saveCurrentScreen(minecraft.currentScreen);
            }
        }, minecraft, runtime));
        y += height + gap;

        buttonList.add(new InlineActionButton(BASE_ID + 11, x, y, width, height, new LabelProvider() {
            @Override
            public String getLabel() {
                return "Full controls/chat";
            }
        }, new Runnable() {
            @Override
            public void run() {
                runtime.openControlScreenNow();
            }
        }, minecraft, runtime));
        y += height + gap;

        buttonList.add(new InlineActionButton(BASE_ID + 12, x, y, width, height, new LabelProvider() {
            @Override
            public String getLabel() {
                return "Log recent packets";
            }
        }, new Runnable() {
            @Override
            public void run() {
                runtime.dumpRecentPackets();
            }
        }, minecraft, runtime));
        y += height + gap;

        buttonList.add(new InlineActionButton(BASE_ID + 13, x, y, 145, height, new LabelProvider() {
            @Override
            public String getLabel() {
                return "Queue drop current slot";
            }
        }, new Runnable() {
            @Override
            public void run() {
                runtime.queueDropCurrentHeldItemPacket();
            }
        }, minecraft, runtime));
        y += height + gap;

        buttonList.add(new InlineActionButton(BASE_ID + 14, x, y, 145, height, new LabelProvider() {
            @Override
            public String getLabel() {
                return "Resend selected [" + runtime.getSelectedPacketLabel() + "]";
            }
        }, new Runnable() {
            @Override
            public void run() {
                runtime.resendSelectedCapturedPacket();
            }
        }, minecraft, runtime));
        y += height + gap;

        buttonList.add(new InlineActionButton(BASE_ID + 15, x, y, 145, height, new LabelProvider() {
            @Override
            public String getLabel() {
                return "Stored GUI: " + describeStoredScreen();
            }
        }, null, minecraft, runtime));
        y += height + gap;

        buttonList.add(new InlineActionButton(BASE_ID + 16, x, y, 180, height, new LabelProvider() {
            @Override
            public String getLabel() {
                String state = runtime.isAutoRepeatActive() ? "ON" : "OFF";
                return "Auto-repeat: " + state + " (x" + runtime.getRepeatMultiplier() + "/" + runtime.getAutoRepeatIntervalMs() + "ms)";
            }
        }, new Runnable() {
            @Override
            public void run() {
                runtime.toggleAutoRepeat();
            }
        }, minecraft, runtime));
    }

    public boolean isVisible() {
        return visible;
    }

    private String describeStoredScreen() {
        if (SharedVariables.storedScreen == null) {
            return "none";
        }
        String name = SharedVariables.storedScreen.getClass().getSimpleName();
        if (name == null || name.length() == 0) {
            name = SharedVariables.storedScreen.getClass().getName();
        }
        if (name.length() > 18) {
            return name.substring(0, 15) + "...";
        }
        return name;
    }

    private boolean isEligible(GuiScreen screen) {
        return screen instanceof GuiContainer && !(screen instanceof InjectedControlScreen);
    }

    private void removeButtons(List buttonList) {
        for (Iterator iterator = buttonList.iterator(); iterator.hasNext();) {
            Object element = iterator.next();
            if (element instanceof InlineActionButton) {
                iterator.remove();
            }
        }
    }

    private List getButtonList(GuiScreen screen) {
        if (screen == null || BUTTON_LIST_FIELD == null) {
            return null;
        }

        try {
            return (List) BUTTON_LIST_FIELD.get(screen);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Field resolveButtonListField() {
        String[] names = new String[] { "buttonList", "field_146292_n" };
        for (int i = 0; i < names.length; i++) {
            try {
                Field field = GuiScreen.class.getDeclaredField(names[i]);
                field.setAccessible(true);
                return field;
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private interface LabelProvider {
        String getLabel();
    }

    private static final class InlineActionButton extends GuiButton {
        private final LabelProvider labelProvider;
        private final Runnable action;
        private final Minecraft minecraft;
        private final ClientRuntime runtime;

        private InlineActionButton(int id, int x, int y, int width, int height, LabelProvider labelProvider, Runnable action, Minecraft minecraft, ClientRuntime runtime) {
            super(id, x, y, width, height, "");
            this.labelProvider = labelProvider;
            this.action = action;
            this.minecraft = minecraft;
            this.runtime = runtime;
        }

        @Override
        public boolean mousePressed(Minecraft minecraft, int mouseX, int mouseY) {
            boolean pressed = super.mousePressed(minecraft, mouseX, mouseY);
            if (pressed && action != null) {
                action.run();
                if (this.minecraft != null && runtime != null) {
                    runtime.refreshInlineOverlay(this.minecraft);
                }
            }
            return pressed;
        }

        @Override
        public void drawButton(Minecraft minecraft, int mouseX, int mouseY) {
            if (labelProvider != null) {
                displayString = labelProvider.getLabel();
            }
            super.drawButton(minecraft, mouseX, mouseY);
        }
    }
}
