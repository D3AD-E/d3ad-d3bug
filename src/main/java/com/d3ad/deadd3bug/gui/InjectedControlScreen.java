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

    private final ClientRuntime runtime;
    private final GuiScreen previousScreen;
    private GuiTextField chatField;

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
            return;
        }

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

        int queueX = x + 300;
        int queueY = 24;
        fontRendererObj.drawStringWithShadow("Delayed queue (send order)", queueX, queueY, 0xFFFFFF);
        queueY += lineHeight + 2;

        List<String> delayedQueueLines = runtime.getDelayedPacketLabels();
        for (int i = 0; i < delayedQueueLines.size() && i < 12; i++) {
            fontRendererObj.drawStringWithShadow(delayedQueueLines.get(i), queueX, queueY, 0xFFCC66);
            queueY += lineHeight;
        }

        y += 4;
        fontRendererObj.drawStringWithShadow("Delay stores managed outgoing packets until you send the queue.", x, y, 0x88CCFF);

        if (chatField != null) {
            fontRendererObj.drawStringWithShadow("Chat/command field: press T or / while in a GUI, Enter to send.", 10, height - 40, 0x88CCFF);
            chatField.drawTextBox();
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (chatField != null) {
            chatField.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (chatField != null) {
            chatField.updateCursorCounter();
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    public boolean isChatInputFocused() {
        return chatField != null && chatField.isFocused();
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
}
