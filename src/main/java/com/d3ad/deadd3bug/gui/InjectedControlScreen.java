package com.d3ad.deadd3bug.gui;

import java.util.List;

import com.d3ad.deadd3bug.ClientRuntime;
import com.d3ad.deadd3bug.common.SharedVariables;

import org.lwjgl.input.Keyboard;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

public class InjectedControlScreen extends EmptyScreen {
    private static final int ID_CLOSE = 7000;
    private static final int ID_DESYNC = 7001;
    private static final int ID_SEND_PACKETS = 7002;
    private static final int ID_DELAY_PACKETS = 7003;
    private static final int ID_SEND_DELAYED = 7004;
    private static final int ID_SEND_AND_DISCONNECT = 7005;
    private static final int ID_STORE_SCREEN = 7006;
    private static final int ID_RESTORE_SCREEN = 7007;
    private static final int ID_DUMP_PACKETS = 7008;
    private static final int ID_PREV_PACKET = 7009;
    private static final int ID_NEXT_PACKET = 7010;
    private static final int ID_RESEND_SELECTED_PACKET = 7011;
    private static final int ID_SEND_DELAYED_MULTIPLIER = 7012;
    private static final int ID_SEND_DELAYED_MULTIPLIER_AND_DISCONNECT = 7013;
    private static final int ID_APPLY_MULTIPLIER = 7014;
    private static final int ID_QUEUE_DROP_CURRENT_SLOT = 7015;
    private static final int ID_SEND_DELAYED_KEEP_QUEUE = 7016;
    private static final int ID_SEND_DELAYED_MULTIPLIER_KEEP_QUEUE = 7017;
    private static final int ID_DELAYED_PREV = 7018;
    private static final int ID_DELAYED_NEXT = 7019;
    private static final int ID_DELAYED_APPLY_HEX = 7020;
    private static final int ID_DELAYED_REMOVE = 7021;
    private static final int ID_DELAYED_DUPLICATE = 7022;
    private static final int ID_DELAYED_LOAD_HEX = 7023;
    private static final int ID_AUTO_REPEAT = 7024;
    private static final int ID_APPLY_INTERVAL = 7025;

    private final ClientRuntime runtime;
    private final GuiScreen previousScreen;
    private GuiTextField chatField;
    private GuiTextField multiplierField;
    private GuiTextField intervalField;
    private GuiTextField hexField;

    public InjectedControlScreen(ClientRuntime runtime, GuiScreen previousScreen) {
        this.runtime = runtime;
        this.previousScreen = previousScreen;
    }

    @Override
    public void initGui() {
        buttonList.clear();

        int buttonWidth = 180;
        int buttonHeight = 20;
        int gap = 2;
        int x = 10;
        int y = 20;

        buttonList.add(new GuiButton(ID_CLOSE, x, y, buttonWidth, buttonHeight, "Close without packet"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_DESYNC, x, y, buttonWidth, buttonHeight, "De-sync"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_SEND_PACKETS, x, y, buttonWidth, buttonHeight, "Send packets [" + runtime.isSendUiPacketsEnabled() + "]"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_DELAY_PACKETS, x, y, buttonWidth, buttonHeight, "Delay packets [" + runtime.isDelayUiPacketsEnabled() + "]"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_SEND_DELAYED, x, y, buttonWidth, buttonHeight, "Send delayed queue [" + runtime.getDelayedPacketCount() + "]"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_SEND_DELAYED_KEEP_QUEUE, x, y, buttonWidth, buttonHeight, "Send delayed keep queue [" + runtime.getDelayedPacketCount() + "]"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_SEND_DELAYED_MULTIPLIER, x, y, buttonWidth, buttonHeight, "Send delayed x" + runtime.getRepeatMultiplier() + " [" + runtime.getDelayedPacketCount() + "]"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_SEND_DELAYED_MULTIPLIER_KEEP_QUEUE, x, y, buttonWidth, buttonHeight, "Send x" + runtime.getRepeatMultiplier() + " keep queue [" + runtime.getDelayedPacketCount() + "]"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_SEND_DELAYED_MULTIPLIER_AND_DISCONNECT, x, y, buttonWidth, buttonHeight, "Send x" + runtime.getRepeatMultiplier() + " + disconnect [" + runtime.getDelayedPacketCount() + "]"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_SEND_AND_DISCONNECT, x, y, buttonWidth, buttonHeight, "Send queue + disconnect [" + runtime.getDelayedPacketCount() + "]"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_STORE_SCREEN, x, y, buttonWidth, buttonHeight, "Store previous screen"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_RESTORE_SCREEN, x, y, buttonWidth, buttonHeight, "Restore stored screen"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_DUMP_PACKETS, x, y, buttonWidth, buttonHeight, "Log recent packets"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_PREV_PACKET, x, y, buttonWidth / 2 - 1, buttonHeight, "< Older"));
        buttonList.add(new GuiButton(ID_NEXT_PACKET, x + buttonWidth / 2 + 1, y, buttonWidth / 2 - 1, buttonHeight, "Newer >"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_RESEND_SELECTED_PACKET, x, y, buttonWidth, buttonHeight, "Resend selected [" + runtime.getSelectedPacketLabel() + "]"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_QUEUE_DROP_CURRENT_SLOT, x, y, buttonWidth, buttonHeight, "Queue drop current slot"));
        y += buttonHeight + gap;
        String autoLabel = runtime.isAutoRepeatActive() ? "Auto-repeat: ON" : "Auto-repeat: OFF";
        buttonList.add(new GuiButton(ID_AUTO_REPEAT, x, y, buttonWidth, buttonHeight, autoLabel + " (x" + runtime.getRepeatMultiplier() + "/" + runtime.getAutoRepeatIntervalMs() + "ms)"));
        y += buttonHeight + gap;

        multiplierField = new GuiTextField(fontRendererObj, x, y, 70, 16);
        multiplierField.setMaxStringLength(3);
        multiplierField.setFocused(false);
        multiplierField.setCanLoseFocus(true);
        multiplierField.setText(Integer.toString(runtime.getRepeatMultiplier()));
        buttonList.add(new GuiButton(ID_APPLY_MULTIPLIER, x + 76, y - 2, 104, buttonHeight, "Set repeat xN"));
        y += buttonHeight + gap;

        intervalField = new GuiTextField(fontRendererObj, x, y, 70, 16);
        intervalField.setMaxStringLength(6);
        intervalField.setFocused(false);
        intervalField.setCanLoseFocus(true);
        intervalField.setText(Integer.toString(runtime.getAutoRepeatIntervalMs()));
        buttonList.add(new GuiButton(ID_APPLY_INTERVAL, x + 76, y - 2, 104, buttonHeight, "Set interval (ms)"));

        int editorX = 200;
        int editorY = height - 120;
        int editorW = Math.max(280, width - editorX - 20);

        buttonList.add(new GuiButton(ID_DELAYED_PREV, editorX, editorY, 40, buttonHeight, "<"));
        buttonList.add(new GuiButton(ID_DELAYED_NEXT, editorX + 42, editorY, 40, buttonHeight, ">"));
        buttonList.add(new GuiButton(ID_DELAYED_REMOVE, editorX + 84, editorY, 60, buttonHeight, "Remove"));
        buttonList.add(new GuiButton(ID_DELAYED_DUPLICATE, editorX + 146, editorY, 60, buttonHeight, "Dupe"));
        buttonList.add(new GuiButton(ID_DELAYED_LOAD_HEX, editorX + 208, editorY, 70, buttonHeight, "Load hex"));
        editorY += buttonHeight + 2;

        hexField = new GuiTextField(fontRendererObj, editorX, editorY, editorW, 16);
        hexField.setMaxStringLength(1024);
        hexField.setFocused(false);
        hexField.setCanLoseFocus(true);
        editorY += 20;

        buttonList.add(new GuiButton(ID_DELAYED_APPLY_HEX, editorX, editorY, 120, buttonHeight, "Apply hex edit"));

        chatField = new GuiTextField(fontRendererObj, 10, height - 26, Math.min(320, width - 20), 16);
        chatField.setMaxStringLength(256);
        chatField.setFocused(false);
        chatField.setCanLoseFocus(true);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button == null) {
            return;
        }

        switch (button.id) {
        case ID_CLOSE:
            runtime.closeWithoutSending();
            return;
        case ID_DESYNC:
            runtime.deSync();
            break;
        case ID_SEND_PACKETS:
            runtime.toggleSendUiPackets();
            break;
        case ID_DELAY_PACKETS:
            runtime.toggleDelayPackets();
            break;
        case ID_SEND_DELAYED:
            runtime.sendDelayedPackets();
            break;
        case ID_SEND_DELAYED_KEEP_QUEUE:
            runtime.sendDelayedPacketsWithoutClearing();
            break;
        case ID_SEND_DELAYED_MULTIPLIER:
            runtime.sendDelayedPacketsUsingMultiplier();
            break;
        case ID_SEND_DELAYED_MULTIPLIER_KEEP_QUEUE:
            runtime.sendDelayedPacketsUsingMultiplierWithoutClearing();
            break;
        case ID_SEND_DELAYED_MULTIPLIER_AND_DISCONNECT:
            runtime.sendDelayedPacketsUsingMultiplierAndDisconnect();
            break;
        case ID_SEND_AND_DISCONNECT:
            runtime.sendDelayedPacketsAndDisconnect();
            break;
        case ID_STORE_SCREEN:
            runtime.saveCurrentScreen(previousScreen);
            break;
        case ID_RESTORE_SCREEN:
            runtime.restoreGui();
            return;
        case ID_DUMP_PACKETS:
            runtime.dumpRecentPackets();
            break;
        case ID_PREV_PACKET:
            runtime.movePacketSelectionOlder();
            break;
        case ID_NEXT_PACKET:
            runtime.movePacketSelectionNewer();
            break;
        case ID_RESEND_SELECTED_PACKET:
            runtime.resendSelectedCapturedPacket();
            break;
        case ID_QUEUE_DROP_CURRENT_SLOT:
            runtime.queueDropCurrentHeldItemPacket();
            break;
        case ID_AUTO_REPEAT:
            runtime.toggleAutoRepeat();
            break;
        case ID_APPLY_MULTIPLIER:
            applyMultiplierField();
            break;
        case ID_APPLY_INTERVAL:
            applyIntervalField();
            break;
        case ID_DELAYED_PREV:
            runtime.moveDelayedSelectionPrev();
            return;
        case ID_DELAYED_NEXT:
            runtime.moveDelayedSelectionNext();
            return;
        case ID_DELAYED_LOAD_HEX:
            loadSelectedDelayedHex();
            return;
        case ID_DELAYED_APPLY_HEX:
            applyHexEdit();
            break;
        case ID_DELAYED_REMOVE:
            runtime.removeSelectedDelayedPacket();
            break;
        case ID_DELAYED_DUPLICATE:
            runtime.duplicateSelectedDelayedPacket();
            break;
        default:
            break;
        }

        initGui();
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (chatField != null && chatField.isFocused()) {
            if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
                sendChatFieldContents();
                return;
            }
            if (keyCode == Keyboard.KEY_ESCAPE) {
                chatField.setFocused(false);
                return;
            }
            chatField.textboxKeyTyped(typedChar, keyCode);
            return;
        }

        if (multiplierField != null && multiplierField.isFocused()) {
            if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
                applyMultiplierField();
                return;
            }
            if (keyCode == Keyboard.KEY_ESCAPE) {
                multiplierField.setFocused(false);
                return;
            }
            multiplierField.textboxKeyTyped(typedChar, keyCode);
            return;
        }

        if (intervalField != null && intervalField.isFocused()) {
            if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
                applyIntervalField();
                return;
            }
            if (keyCode == Keyboard.KEY_ESCAPE) {
                intervalField.setFocused(false);
                return;
            }
            intervalField.textboxKeyTyped(typedChar, keyCode);
            return;
        }

        if (hexField != null && hexField.isFocused()) {
            if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
                applyHexEdit();
                return;
            }
            if (keyCode == Keyboard.KEY_ESCAPE) {
                hexField.setFocused(false);
                return;
            }
            hexField.textboxKeyTyped(typedChar, keyCode);
            return;
        }

        if (keyCode == Keyboard.KEY_SLASH || keyCode == Keyboard.KEY_T) {
            if (chatField != null) {
                chatField.setFocused(true);
                if (keyCode == Keyboard.KEY_SLASH && chatField.getText().length() == 0) {
                    chatField.setText("/");
                    chatField.setCursorPositionEnd();
                }
            }
            return;
        }

        if (keyCode == 1) {
            runtime.closeControlScreen(mc);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        super.drawScreen(mouseX, mouseY, partialTicks);
        drawCenteredString(fontRendererObj, "D3AD D3BUG Injected Controls", width / 2, 8, 0xFFFFFF);

        List<SharedVariables.PacketCapture> all = runtime.getSelectablePacketCaptures();
        int x = 200;
        int y = 24;
        int lineHeight = 10;
        int maxLines = 12;

        fontRendererObj.drawStringWithShadow("Captured packets (newest first)", x, y, 0xFFFFFF);
        y += lineHeight + 2;

        if (all.isEmpty()) {
            fontRendererObj.drawStringWithShadow("No non-movement packets captured yet.", x, y, 0xAAAAAA);
        } else {
            int newestIndex = all.size() - 1;
            SharedVariables.PacketCapture selected = runtime.getSelectedPacketCapture();

            for (int i = 0; i < maxLines; i++) {
                int index = newestIndex - i;
                if (index < 0) {
                    break;
                }

                SharedVariables.PacketCapture capture = all.get(index);
                boolean isSelected = selected != null && selected == capture;
                String marker = isSelected ? ">" : " ";
                String line = marker + " " + runtime.simplePacketName(capture.className);
                int color = isSelected ? 0x00FFAA : 0xDDDDDD;
                fontRendererObj.drawStringWithShadow(line, x, y, color);
                y += lineHeight;
            }

            y += 6;
            fontRendererObj.drawStringWithShadow("Selected packet details", x, y, 0xFFFFFF);
            y += lineHeight + 2;

            List<String> detailLines = runtime.getSelectedPacketDetails();
            for (int i = 0; i < detailLines.size(); i++) {
                fontRendererObj.drawStringWithShadow(detailLines.get(i), x, y, 0xBBBBBB);
                y += lineHeight;
            }
        }

        int queueX = x + 300;
        int queueY = 24;
        fontRendererObj.drawStringWithShadow("Delayed queue (send order)", queueX, queueY, 0xFFFFFF);
        queueY += lineHeight + 2;

        int selectedDelayedIdx = runtime.getSelectedDelayedIndex();
        List<String> delayedQueueLines = runtime.getDelayedPacketLabels();
        for (int i = 0; i < delayedQueueLines.size() && i < 12; i++) {
            int color = (i == selectedDelayedIdx) ? 0x00FFAA : 0xFFCC66;
            String prefix = (i == selectedDelayedIdx) ? "> " : "  ";
            fontRendererObj.drawStringWithShadow(prefix + delayedQueueLines.get(i), queueX, queueY, color);
            queueY += lineHeight;
        }

        y += 4;
        fontRendererObj.drawStringWithShadow("Delay stores managed outgoing packets until you send the queue.", x, y, 0x88CCFF);
        y += lineHeight + 2;
        fontRendererObj.drawStringWithShadow("Repeat multiplier for xN buttons (1-100):", x, y, 0x88CCFF);

        if (multiplierField != null) {
            multiplierField.drawTextBox();
        }
        if (intervalField != null) {
            intervalField.drawTextBox();
        }

        int editorX = 200;
        int editorLabelY = height - 138;
        fontRendererObj.drawStringWithShadow("Queue packet editor", editorX, editorLabelY, 0xFFFFFF);
        editorLabelY += lineHeight + 2;
        String selLabel = runtime.getSelectedDelayedLabel();
        fontRendererObj.drawStringWithShadow("Selected: " + selLabel, editorX, editorLabelY, 0x00FFAA);

        if (hexField != null) {
            hexField.drawTextBox();
        }

        if (chatField != null) {
            fontRendererObj.drawStringWithShadow("Chat/command field: press T or / while in a GUI, Enter to send.", 10, height - 26 - 14, 0x88CCFF);
            chatField.drawTextBox();
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (multiplierField != null) {
            multiplierField.mouseClicked(mouseX, mouseY, mouseButton);
        }
        if (intervalField != null) {
            intervalField.mouseClicked(mouseX, mouseY, mouseButton);
        }
        if (hexField != null) {
            hexField.mouseClicked(mouseX, mouseY, mouseButton);
        }
        if (chatField != null) {
            chatField.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (multiplierField != null) {
            multiplierField.updateCursorCounter();
        }
        if (intervalField != null) {
            intervalField.updateCursorCounter();
        }
        if (hexField != null) {
            hexField.updateCursorCounter();
        }
        if (chatField != null) {
            chatField.updateCursorCounter();
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    public boolean isChatInputFocused() {
        return (chatField != null && chatField.isFocused())
            || (hexField != null && hexField.isFocused())
            || (multiplierField != null && multiplierField.isFocused())
            || (intervalField != null && intervalField.isFocused());
    }

    private void sendChatFieldContents() {
        if (chatField == null || mc == null || mc.thePlayer == null) {
            return;
        }

        String message = chatField.getText();
        if (message == null) {
            message = "";
        }
        message = message.trim();
        if (message.length() == 0) {
            chatField.setFocused(false);
            return;
        }

        mc.thePlayer.sendChatMessage(message);
        chatField.setText("");
        chatField.setFocused(false);
    }

    private void loadSelectedDelayedHex() {
        if (hexField == null) return;
        String hex = runtime.getSelectedDelayedHex();
        hexField.setText(hex != null ? hex : "");
        hexField.setCursorPositionEnd();
    }

    private void applyHexEdit() {
        if (hexField == null) return;
        String text = hexField.getText();
        if (text == null || text.trim().length() == 0) return;
        runtime.applyDelayedHex(text);
        initGui();
    }

    private void applyMultiplierField() {
        if (multiplierField == null) {
            return;
        }
        String value = multiplierField.getText();
        int parsedValue = runtime.getRepeatMultiplier();
        try {
            parsedValue = Integer.parseInt(value == null ? "" : value.trim());
        } catch (NumberFormatException ignored) {
        }
        runtime.setRepeatMultiplier(parsedValue);
        initGui();
    }

    private void applyIntervalField() {
        if (intervalField == null) {
            return;
        }
        String value = intervalField.getText();
        int parsedValue = runtime.getAutoRepeatIntervalMs();
        try {
            parsedValue = Integer.parseInt(value == null ? "" : value.trim());
        } catch (NumberFormatException ignored) {
        }
        runtime.setAutoRepeatIntervalMs(parsedValue);
        initGui();
    }
}
