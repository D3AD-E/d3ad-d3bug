package com.d3ad.deadd3bug;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

import com.d3ad.deadd3bug.common.ClientPacketInterceptor;
import com.d3ad.deadd3bug.common.SharedVariables;
import com.d3ad.deadd3bug.gui.EmptyScreen;
import com.d3ad.deadd3bug.utils.RandUtil;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.Mod.EventHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent.KeyInputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent.ClientConnectedToServerEvent;
import cpw.mods.fml.relauncher.ReflectionHelper;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@Mod(modid = DeadDebugMain.MODID, name = "D3AD D3BUG", version = "1.0.0")
@SideOnly(Side.CLIENT)
public class DeadDebugMain {
    public static final String MODID = "deadd3bug";
    private static final Logger LOGGER = LogManager.getLogger(DeadDebugMain.class);
    private static boolean areButtonsVisible = false;
    private static KeyBinding openUiScreenKey;
    private static KeyBinding restoreScreenKey;
    public static final Minecraft mc = Minecraft.getMinecraft();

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
    private int selectedPacketOffsetFromEnd = 0;
    private boolean movementPassthroughActive = false;

    @EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        Config.init(event.getSuggestedConfigurationFile());
    }

    @EventHandler
    public void init(FMLInitializationEvent event) {
        openUiScreenKey = new KeyBinding("Open UI", Keyboard.KEY_V, "UI Utils");
        restoreScreenKey = new KeyBinding("Open stored screen", Keyboard.KEY_X, "UI Utils");
        ClientRegistry.registerKeyBinding(openUiScreenKey);
        ClientRegistry.registerKeyBinding(restoreScreenKey);

        MinecraftForge.EVENT_BUS.register(this);
        FMLCommonHandler.instance().bus().register(this);
    }

    @SubscribeEvent
    public void onClientConnected(ClientConnectedToServerEvent event) {
        NetworkManager connection = event.manager;
        if (connection != null && connection.channel().pipeline().get("packet_handler") != null) {
            connection.channel().pipeline().addBefore("packet_handler", RandUtil.str(), new ClientPacketInterceptor());
        }
    }

    @SubscribeEvent
    public void onKeyPress(KeyInputEvent event) {
        while (openUiScreenKey.isPressed()) {
            areButtonsVisible = !areButtonsVisible;
            if (areButtonsVisible) {
                if (mc.currentScreen == null) {
                    mc.displayGuiScreen(new EmptyScreen());
                }
                if (mc.currentScreen != null) {
                    rebuildOverlayButtons(mc.currentScreen);
                }
            } else {
                if (mc.currentScreen != null) {
                    removeOverlayButtons(mc.currentScreen);
                }
                if (mc.currentScreen instanceof EmptyScreen) {
                    mc.displayGuiScreen(null);
                }
            }
        }

        while (restoreScreenKey.isPressed()) {
            if (SharedVariables.storedScreen != null) {
                mc.displayGuiScreen(SharedVariables.storedScreen);
            }
        }
    }

    @SubscribeEvent
    public void onGuiRender(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (!areButtonsVisible) {
            removeOverlayButtons(event.gui);
            return;
        }

        if (!containsOverlayButtons(event.gui)) {
            rebuildOverlayButtons(event.gui);
        }

        drawPacketList(event.gui);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || mc.thePlayer == null) {
            return;
        }

        boolean shouldPassMovement = areButtonsVisible
            && mc.currentScreen != null
            && !(mc.currentScreen instanceof GuiChat);

        if (shouldPassMovement) {
            movementPassthroughActive = true;
            updateMovementKeyState();
        } else if (movementPassthroughActive) {
            movementPassthroughActive = false;
            releaseMovementKeyState();
        }
    }

    @SubscribeEvent
    public void onButtonPressed(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (!areButtonsVisible || event.button == null) {
            return;
        }

        if (!isOverlayButton(event.button.id)) {
            return;
        }

        // In container screens, button clicks can also trigger slot-click handling.
        SharedVariables.requestSuppressNextWindowClickPacket();

        switch (event.button.id) {
        case ID_CLOSE:
            closeWithoutSending();
            break;
        case ID_DESYNC:
            deSync();
            break;
        case ID_SEND_PACKETS:
            toggleUIPackets();
            break;
        case ID_DELAY_PACKETS:
            toggleDelayPackets();
            break;
        case ID_SEND_DELAYED:
            sendDelayedPackets();
            break;
        case ID_SEND_AND_DISCONNECT:
            sendDelayedPacketsAndDisconnect();
            break;
        case ID_STORE_SCREEN:
            saveGui();
            break;
        case ID_RESTORE_SCREEN:
            restoreGui();
            break;
        case ID_DUMP_PACKETS:
            dumpRecentPackets();
            break;
        case ID_PREV_PACKET:
            movePacketSelectionOlder();
            break;
        case ID_NEXT_PACKET:
            movePacketSelectionNewer();
            break;
        case ID_RESEND_SELECTED_PACKET:
            resendSelectedCapturedPacket();
            break;
        default:
            break;
        }
        rebuildOverlayButtons(event.gui);
        event.setCanceled(true);
    }

    private void toggleUIPackets() {
        Config.setSendUiPackets(!Config.isSendUiPackets());
    }

    private void toggleDelayPackets() {
        Config.setDelayUiPackets(!Config.isDelayUiPackets());
    }

    private void closeWithoutSending() {
        mc.displayGuiScreen(null);
    }

    private void deSync() {
        if (mc.thePlayer != null && mc.getNetHandler() != null) {
            mc.getNetHandler().addToSendQueue(new C0DPacketCloseWindow(mc.thePlayer.openContainer.windowId));
        } else {
            LOGGER.warn("Connection null with de-sync");
        }
    }

    private void sendDelayedPackets() {
        Config.setDelayUiPackets(false);
        if (mc.getNetHandler() != null) {
            for (Packet packet : SharedVariables.delayedUIPackets) {
                mc.getNetHandler().addToSendQueue(packet);
            }
        } else {
            LOGGER.warn("Minecraft network handler was null.");
        }

        SharedVariables.delayedUIPackets.clear();
    }

    private void sendDelayedPacketsAndDisconnect() {
        Config.setDelayUiPackets(false);
        if (mc.getNetHandler() != null) {
            NetworkManager connection = mc.getNetHandler().getNetworkManager();

            for (Packet packet : SharedVariables.delayedUIPackets) {
                mc.getNetHandler().addToSendQueue(packet);
            }

            connection.closeChannel(new ChatComponentText("Disconnecting"));
        } else {
            LOGGER.warn("Minecraft network handler was null.");
        }

        SharedVariables.delayedUIPackets.clear();
    }

    private void saveGui() {
        SharedVariables.storedScreen = mc.currentScreen;
    }

    private void restoreGui() {
        if (SharedVariables.storedScreen != null) {
            mc.displayGuiScreen(SharedVariables.storedScreen);
        }
    }

    private void dumpRecentPackets() {
        List<SharedVariables.PacketCapture> recent = SharedVariables.getRecentCapturedOutgoingPackets(12);
        if (recent.isEmpty()) {
            LOGGER.info("No captured outgoing packets yet.");
            if (mc.thePlayer != null) {
                mc.thePlayer.addChatMessage(new ChatComponentText("[D3AD D3BUG] No captured packets yet."));
            }
            return;
        }

        LOGGER.info("---- Recent outgoing packets ({}) ----", Integer.valueOf(recent.size()));
        for (SharedVariables.PacketCapture capture : recent) {
            LOGGER.info("[{}] {}", Long.valueOf(capture.timestampMs), capture.className);
        }
        if (mc.thePlayer != null) {
            SharedVariables.PacketCapture last = recent.get(recent.size() - 1);
            mc.thePlayer.addChatMessage(new ChatComponentText("[D3AD D3BUG] Logged " + recent.size() + " packets. Last: " + last.className));
        }
    }

    private void movePacketSelectionOlder() {
        int maxOffset = Math.max(0, getSelectablePacketCaptures().size() - 1);
        if (selectedPacketOffsetFromEnd < maxOffset) {
            selectedPacketOffsetFromEnd++;
        }
    }

    private void movePacketSelectionNewer() {
        if (selectedPacketOffsetFromEnd > 0) {
            selectedPacketOffsetFromEnd--;
        }
    }

    private List<SharedVariables.PacketCapture> getSelectablePacketCaptures() {
        List<SharedVariables.PacketCapture> all = SharedVariables.getRecentCapturedOutgoingPackets(256);
        List<SharedVariables.PacketCapture> filtered = new ArrayList<SharedVariables.PacketCapture>();
        for (SharedVariables.PacketCapture capture : all) {
            if (!shouldHidePacketFromList(capture.className)) {
                filtered.add(capture);
            }
        }
        return filtered;
    }

    private boolean shouldHidePacketFromList(String className) {
        // Movement packets are extremely high-frequency noise for this UI.
        return className.contains("C03PacketPlayer")
            || className.contains("C00PacketKeepAlive");
    }

    private SharedVariables.PacketCapture getSelectedPacketCapture() {
        List<SharedVariables.PacketCapture> all = getSelectablePacketCaptures();
        if (all.isEmpty()) {
            return null;
        }

        int index = all.size() - 1 - selectedPacketOffsetFromEnd;
        if (index < 0) {
            index = 0;
            selectedPacketOffsetFromEnd = all.size() - 1;
        }
        return all.get(index);
    }

    private String getSelectedPacketLabel() {
        SharedVariables.PacketCapture capture = getSelectedPacketCapture();
        if (capture == null) {
            return "none";
        }
        String className = capture.className;
        int dot = className.lastIndexOf('.');
        if (dot >= 0 && dot + 1 < className.length()) {
            className = className.substring(dot + 1);
        }
        return className;
    }

    private void drawPacketList(GuiScreen screen) {
        List<SharedVariables.PacketCapture> all = getSelectablePacketCaptures();
        int x = 200;
        int y = 24;
        int lineHeight = 10;
        int maxLines = 12;

        mc.fontRendererObj.drawStringWithShadow("Captured packets (newest first)", x, y, 0xFFFFFF);
        y += lineHeight + 2;

        if (all.isEmpty()) {
            mc.fontRendererObj.drawStringWithShadow("No non-movement packets captured yet.", x, y, 0xAAAAAA);
            return;
        }

        int newestIndex = all.size() - 1;
        int selectedIndex = newestIndex - selectedPacketOffsetFromEnd;

        for (int i = 0; i < maxLines; i++) {
            int index = newestIndex - i;
            if (index < 0) {
                break;
            }

            SharedVariables.PacketCapture capture = all.get(index);
            boolean selected = index == selectedIndex;
            String marker = selected ? ">" : " ";
            String name = simplePacketName(capture.className);
            String line = marker + " " + name;
            int color = selected ? 0x00FFAA : 0xDDDDDD;
            mc.fontRendererObj.drawStringWithShadow(line, x, y, color);
            y += lineHeight;
        }
    }

    private String simplePacketName(String className) {
        int dot = className.lastIndexOf('.');
        String shortName = (dot >= 0 && dot + 1 < className.length()) ? className.substring(dot + 1) : className;
        if (shortName.length() > 38) {
            return shortName.substring(0, 35) + "...";
        }
        return shortName;
    }

    private void resendSelectedCapturedPacket() {
        if (mc.getNetHandler() == null) {
            LOGGER.warn("Cannot resend packet: network handler null.");
            return;
        }

        SharedVariables.PacketCapture capture = getSelectedPacketCapture();
        if (capture == null || capture.packet == null) {
            LOGGER.info("No selected captured packet available for resend.");
            if (mc.thePlayer != null) {
                mc.thePlayer.addChatMessage(new ChatComponentText("[D3AD D3BUG] No packet to resend."));
            }
            return;
        }

        mc.getNetHandler().addToSendQueue(capture.packet);
        LOGGER.info("Re-sent selected packet: {}", capture.className);
        if (mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(new ChatComponentText("[D3AD D3BUG] Re-sent: " + capture.className));
        }
    }

    private void updateMovementKeyState() {
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), Keyboard.isKeyDown(mc.gameSettings.keyBindForward.getKeyCode()));
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindBack.getKeyCode(), Keyboard.isKeyDown(mc.gameSettings.keyBindBack.getKeyCode()));
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindLeft.getKeyCode(), Keyboard.isKeyDown(mc.gameSettings.keyBindLeft.getKeyCode()));
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindRight.getKeyCode(), Keyboard.isKeyDown(mc.gameSettings.keyBindRight.getKeyCode()));
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindJump.getKeyCode(), Keyboard.isKeyDown(mc.gameSettings.keyBindJump.getKeyCode()));
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.getKeyCode(), Keyboard.isKeyDown(mc.gameSettings.keyBindSneak.getKeyCode()));
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindSprint.getKeyCode(), Keyboard.isKeyDown(mc.gameSettings.keyBindSprint.getKeyCode()));
    }

    private void releaseMovementKeyState() {
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), false);
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindBack.getKeyCode(), false);
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindLeft.getKeyCode(), false);
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindRight.getKeyCode(), false);
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindJump.getKeyCode(), false);
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.getKeyCode(), false);
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindSprint.getKeyCode(), false);
    }

    private boolean isOverlayButton(int id) {
        return id >= ID_CLOSE && id <= ID_RESEND_SELECTED_PACKET;
    }

    private boolean containsOverlayButtons(GuiScreen screen) {
        List buttonList = getButtonList(screen);
        for (Object object : buttonList) {
            GuiButton button = (GuiButton) object;
            if (isOverlayButton(button.id)) {
                return true;
            }
        }
        return false;
    }

    private void removeOverlayButtons(GuiScreen screen) {
        if (screen == null) {
            return;
        }

        List buttonList = getButtonList(screen);
        Iterator iterator = buttonList.iterator();
        while (iterator.hasNext()) {
            GuiButton button = (GuiButton) iterator.next();
            if (isOverlayButton(button.id)) {
                iterator.remove();
            }
        }
    }

    private void rebuildOverlayButtons(GuiScreen screen) {
        removeOverlayButtons(screen);
        List buttonList = getButtonList(screen);

        int buttonWidth = 180;
        int buttonHeight = 20;
        int gap = 2;
        int x = 10;
        int y = 20;

        buttonList.add(new GuiButton(ID_CLOSE, x, y, buttonWidth, buttonHeight, "Close without packet"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_DESYNC, x, y, buttonWidth, buttonHeight, "De-sync"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_SEND_PACKETS, x, y, buttonWidth, buttonHeight, "Send packets [" + Config.isSendUiPackets() + "]"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_DELAY_PACKETS, x, y, buttonWidth, buttonHeight, "Delay packets [" + Config.isDelayUiPackets() + "]"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_SEND_DELAYED, x, y, buttonWidth, buttonHeight, "Send delayed packets"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_SEND_AND_DISCONNECT, x, y, buttonWidth, buttonHeight, "Send and disconnect"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_STORE_SCREEN, x, y, buttonWidth, buttonHeight, "Store screen"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_RESTORE_SCREEN, x, y, buttonWidth, buttonHeight, "Restore screen"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_DUMP_PACKETS, x, y, buttonWidth, buttonHeight, "Log recent packets"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_PREV_PACKET, x, y, buttonWidth / 2 - 1, buttonHeight, "< Older"));
        buttonList.add(new GuiButton(ID_NEXT_PACKET, x + buttonWidth / 2 + 1, y, buttonWidth / 2 - 1, buttonHeight, "Newer >"));
        y += buttonHeight + gap;
        buttonList.add(new GuiButton(ID_RESEND_SELECTED_PACKET, x, y, buttonWidth, buttonHeight, "Resend selected [" + getSelectedPacketLabel() + "]"));
    }

    private List getButtonList(GuiScreen screen) {
        return ReflectionHelper.getPrivateValue(GuiScreen.class, screen, "buttonList", "field_146292_n");
    }
}
