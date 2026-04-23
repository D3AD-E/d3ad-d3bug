package com.d3ad.deadd3bug;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

import com.d3ad.deadd3bug.common.ClientPacketInterceptor;
import com.d3ad.deadd3bug.common.PacketInspector;
import com.d3ad.deadd3bug.common.PacketPayloadEditor;
import com.d3ad.deadd3bug.common.SharedVariables;
import com.d3ad.deadd3bug.gui.InjectedControlScreen;
import com.d3ad.deadd3bug.gui.InlineControlsOverlay;
import com.d3ad.deadd3bug.utils.RandUtil;

import io.netty.channel.ChannelPipeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.util.ChatComponentText;

public final class ClientRuntime implements Runnable {
    private static final Logger LOGGER = LogManager.getLogger(ClientRuntime.class);
    private static final String INTERCEPTOR_NAME = "d3ad_d3bug_interceptor";
    private static final int OPEN_UI_KEY = Keyboard.KEY_V;
    private static final int RESTORE_SCREEN_KEY = Keyboard.KEY_X;

    private final AtomicBoolean started = new AtomicBoolean(false);

    private volatile boolean togglePressedLastTick;
    private volatile boolean restorePressedLastTick;
    private volatile boolean movementPassthroughActive;
    private volatile boolean autoRepeatActive;
    private volatile long lastAutoRepeatSendMs;
    private volatile NetworkManager hookedConnection;
    private Thread runtimeThread;
    private int selectedPacketOffsetFromEnd;
    private int selectedDelayedIndex;
    private volatile GuiScreen transientPreviousScreen;
    private volatile GuiScreen lastInlineOverlayScreen;
    private final InlineControlsOverlay inlineControls = new InlineControlsOverlay();

    public void start() {
        if (!started.compareAndSet(false, true)) {
            LOGGER.info("Runtime already started.");
            return;
        }

        runtimeThread = new Thread(this, "D3AD-D3BUG-Runtime");
        runtimeThread.setDaemon(true);
        runtimeThread.start();
    }

    @Override
    public void run() {
        LOGGER.info("Runtime thread started.");
        while (true) {
            try {
                Minecraft minecraft = Minecraft.getMinecraft();
                if (minecraft != null) {
                    ensureConfig(minecraft);
                    ensurePipelineHook(minecraft);
                    handleHotkeys(minecraft);
                    syncInlineOverlayIfNeeded(minecraft);
                    updateMovementPassthrough(minecraft);
                    tickAutoRepeat(minecraft);
                }
            } catch (Throwable throwable) {
                LOGGER.error("Runtime loop failure", throwable);
            }

            sleep(50L);
        }
    }

    private void ensureConfig(Minecraft minecraft) {
        if (Config.isInitialized()) {
            return;
        }
        Config.init(resolveConfigFile(minecraft));
    }

    private File resolveConfigFile(Minecraft minecraft) {
        File gameDir = minecraft.mcDataDir;
        if (gameDir != null) {
            return new File(new File(gameDir, "config"), "deadd3bug.properties");
        }
        return new File(System.getProperty("user.home", "."), ".deadd3bug.properties");
    }

    private void ensurePipelineHook(Minecraft minecraft) {
        NetworkManager currentConnection = null;
        if (minecraft.getNetHandler() != null) {
            currentConnection = minecraft.getNetHandler().getNetworkManager();
        }

        if (currentConnection == null) {
            hookedConnection = null;
            return;
        }

        if (currentConnection == hookedConnection) {
            return;
        }

        ChannelPipeline pipeline = currentConnection.channel() == null ? null : currentConnection.channel().pipeline();
        if (pipeline == null || pipeline.get("packet_handler") == null) {
            return;
        }

        if (!hasInterceptor(pipeline)) {
            pipeline.addBefore("packet_handler", INTERCEPTOR_NAME + "_" + RandUtil.str(), new ClientPacketInterceptor());
            LOGGER.info("Installed packet interceptor into active connection.");
        }
        hookedConnection = currentConnection;
    }

    private boolean hasInterceptor(ChannelPipeline pipeline) {
        List names = pipeline.names();
        for (Object name : names) {
            if (name instanceof String && ((String) name).startsWith(INTERCEPTOR_NAME)) {
                return true;
            }
        }
        return false;
    }

    private void handleHotkeys(Minecraft minecraft) {
        boolean togglePressed = Keyboard.isKeyDown(OPEN_UI_KEY);
        if (togglePressed && !togglePressedLastTick) {
            runOnClientThread(minecraft, new Runnable() {
                @Override
                public void run() {
                    Minecraft client = Minecraft.getMinecraft();
                    if (client != null && client.currentScreen instanceof GuiContainer && !(client.currentScreen instanceof InjectedControlScreen)) {
                        inlineControls.toggleForCurrentScreen(client, ClientRuntime.this);
                    } else {
                        toggleControlScreen(client);
                    }
                }
            });
        }
        togglePressedLastTick = togglePressed;

        boolean restorePressed = Keyboard.isKeyDown(RESTORE_SCREEN_KEY);
        if (restorePressed && !restorePressedLastTick) {
            runOnClientThread(minecraft, new Runnable() {
                @Override
                public void run() {
                    restoreStoredScreen(Minecraft.getMinecraft());
                }
            });
        }
        restorePressedLastTick = restorePressed;
    }

    private void syncInlineOverlayIfNeeded(final Minecraft minecraft) {
        if (minecraft == null) {
            return;
        }

        GuiScreen currentScreen = minecraft.currentScreen;
        if (currentScreen == lastInlineOverlayScreen) {
            return;
        }
        lastInlineOverlayScreen = currentScreen;

        if (!(currentScreen instanceof GuiContainer) || currentScreen instanceof InjectedControlScreen) {
            return;
        }

        runOnClientThread(minecraft, new Runnable() {
            @Override
            public void run() {
                inlineControls.sync(minecraft, ClientRuntime.this);
            }
        });
    }

    private void toggleControlScreen(Minecraft minecraft) {
        if (minecraft.currentScreen instanceof InjectedControlScreen) {
            closeControlScreen(minecraft);
            return;
        }

        GuiScreen previousScreen = minecraft.currentScreen;
        transientPreviousScreen = previousScreen;
        minecraft.displayGuiScreen(new InjectedControlScreen(this, previousScreen));
    }

    public void closeControlScreen(Minecraft minecraft) {
        minecraft.displayGuiScreen(transientPreviousScreen);
        transientPreviousScreen = null;
    }

    private void restoreStoredScreen(Minecraft minecraft) {
        restoreSavedGuiLikeUiUtils(minecraft);
    }

    private void updateMovementPassthrough(Minecraft minecraft) {
        boolean shouldPassMovement = minecraft.currentScreen instanceof InjectedControlScreen
            && !(minecraft.currentScreen instanceof GuiChat)
            && !((InjectedControlScreen) minecraft.currentScreen).isChatInputFocused()
            && minecraft.thePlayer != null;

        if (shouldPassMovement) {
            movementPassthroughActive = true;
            updateMovementKeyState(minecraft);
        } else if (movementPassthroughActive) {
            movementPassthroughActive = false;
            releaseMovementKeyState(minecraft);
        }
    }

    public void toggleSendUiPackets() {
        Config.setSendUiPackets(!Config.isSendUiPackets());
    }

    public void toggleDelayPackets() {
        Config.setDelayUiPackets(!Config.isDelayUiPackets());
    }

    public void closeWithoutSending() {
        final Minecraft minecraft = Minecraft.getMinecraft();
        runOnClientThread(minecraft, new Runnable() {
            @Override
            public void run() {
                if (minecraft != null) {
                    SharedVariables.requestSuppressNextCloseWindowPacket();
                    minecraft.displayGuiScreen(null);
                }
            }
        });
    }

    public void deSync() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft != null && minecraft.thePlayer != null && minecraft.getNetHandler() != null) {
            minecraft.getNetHandler().addToSendQueue(new C0DPacketCloseWindow(minecraft.thePlayer.openContainer.windowId));
        } else {
            LOGGER.warn("Cannot de-sync, client connection unavailable.");
        }
    }

    public void sendDelayedPackets() {
        sendDelayedPacketsRepeated(1, true);
    }

    public void sendDelayedPacketsWithoutClearing() {
        sendDelayedPacketsRepeated(1, false);
    }

    public void sendDelayedPacketsUsingMultiplier() {
        sendDelayedPacketsRepeated(getRepeatMultiplier(), true);
    }

    public void sendDelayedPacketsUsingMultiplierWithoutClearing() {
        sendDelayedPacketsRepeated(getRepeatMultiplier(), false);
    }

    public void sendDelayedPacketsUsingMultiplierAndDisconnect() {
        sendDelayedPacketsRepeatedAndDisconnect(getRepeatMultiplier());
    }

    public void toggleAutoRepeat() {
        autoRepeatActive = !autoRepeatActive;
        if (autoRepeatActive) {
            lastAutoRepeatSendMs = System.currentTimeMillis();
            addClientChat("[D3AD D3BUG] Auto-repeat ON (x" + getRepeatMultiplier() + " every " + getAutoRepeatIntervalMs() + "ms, keep queue)");
        } else {
            addClientChat("[D3AD D3BUG] Auto-repeat OFF");
        }
    }

    public boolean isAutoRepeatActive() {
        return autoRepeatActive;
    }

    public int getAutoRepeatIntervalMs() {
        return Config.getAutoRepeatIntervalMs();
    }

    public void setAutoRepeatIntervalMs(int value) {
        Config.setAutoRepeatIntervalMs(value);
    }

    private void tickAutoRepeat(Minecraft minecraft) {
        if (!autoRepeatActive) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastAutoRepeatSendMs < getAutoRepeatIntervalMs()) {
            return;
        }
        lastAutoRepeatSendMs = now;
        if (minecraft != null && minecraft.getNetHandler() != null) {
            List<Packet> packets = SharedVariables.snapshotDelayedPackets();
            if (packets.isEmpty()) {
                return;
            }
            int repeatCount = getRepeatMultiplier();
            SharedVariables.requestBypassInterceptorPackets(packets.size() * repeatCount);
            for (int repeat = 0; repeat < repeatCount; repeat++) {
                for (Packet packet : packets) {
                    minecraft.getNetHandler().addToSendQueue(packet);
                }
            }
        }
    }

    private void sendDelayedPacketsRepeated(int repeatCount, boolean clearQueueAfterSend) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft != null && minecraft.getNetHandler() != null) {
            List<Packet> packets = SharedVariables.snapshotDelayedPackets();
            Config.setDelayUiPackets(false);
            SharedVariables.requestBypassInterceptorPackets(packets.size() * repeatCount);
            for (int repeat = 0; repeat < repeatCount; repeat++) {
                for (Packet packet : packets) {
                    minecraft.getNetHandler().addToSendQueue(packet);
                }
            }
        } else {
            LOGGER.warn("Minecraft network handler was null.");
        }

        if (clearQueueAfterSend) {
            SharedVariables.clearDelayedPackets();
        }
    }

    public void sendDelayedPacketsAndDisconnect() {
        sendDelayedPacketsRepeatedAndDisconnect(1);
    }

    public void queueDropCurrentHeldItemPacket() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.thePlayer == null || minecraft.getNetHandler() == null) {
            LOGGER.warn("Cannot queue drop packet: client connection unavailable.");
            return;
        }

        Packet dropPacket = new C07PacketPlayerDigging(4, 0, 0, 0, 0);
        SharedVariables.delayedUIPackets.add(dropPacket);
        addClientChat("[D3AD D3BUG] Queued drop-current-slot packet.");
    }

    private void sendDelayedPacketsRepeatedAndDisconnect(int repeatCount) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft != null && minecraft.getNetHandler() != null) {
            NetworkManager connection = minecraft.getNetHandler().getNetworkManager();
            List<Packet> packets = SharedVariables.snapshotDelayedPackets();
            Config.setDelayUiPackets(false);
            SharedVariables.requestBypassInterceptorPackets(packets.size() * repeatCount);
            for (int repeat = 0; repeat < repeatCount; repeat++) {
                for (Packet packet : packets) {
                    minecraft.getNetHandler().addToSendQueue(packet);
                }
            }

            connection.closeChannel(new ChatComponentText("Disconnecting"));
        } else {
            LOGGER.warn("Minecraft network handler was null.");
        }

        SharedVariables.clearDelayedPackets();
    }

    public void saveCurrentScreen(GuiScreen screen) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (screen == null || screen instanceof InjectedControlScreen || minecraft == null || minecraft.thePlayer == null) {
            return;
        }
        storeScreenState(minecraft, screen);
    }

    public void restoreGui() {
        final Minecraft minecraft = Minecraft.getMinecraft();
        runOnClientThread(minecraft, new Runnable() {
            @Override
            public void run() {
                restoreSavedGuiLikeUiUtils(minecraft);
            }
        });
    }

    public void openControlScreenNow() {
        final Minecraft minecraft = Minecraft.getMinecraft();
        runOnClientThread(minecraft, new Runnable() {
            @Override
            public void run() {
                toggleControlScreen(minecraft);
            }
        });
    }

    public void refreshInlineOverlay(final Minecraft minecraft) {
        runOnClientThread(minecraft, new Runnable() {
            @Override
            public void run() {
                if (minecraft != null) {
                    inlineControls.sync(minecraft, ClientRuntime.this);
                }
            }
        });
    }

    public void dumpRecentPackets() {
        Minecraft minecraft = Minecraft.getMinecraft();
        List<SharedVariables.PacketCapture> recent = SharedVariables.getRecentCapturedOutgoingPackets(12);
        if (recent.isEmpty()) {
            LOGGER.info("No captured outgoing packets yet.");
            if (minecraft != null && minecraft.thePlayer != null) {
                minecraft.thePlayer.addChatMessage(new ChatComponentText("[D3AD D3BUG] No captured packets yet."));
            }
            return;
        }

        LOGGER.info("---- Recent outgoing packets ({}) ----", Integer.valueOf(recent.size()));
        for (SharedVariables.PacketCapture capture : recent) {
            LOGGER.info("[{}] {}", Long.valueOf(capture.timestampMs), capture.className);
        }
        if (minecraft != null && minecraft.thePlayer != null) {
            SharedVariables.PacketCapture last = recent.get(recent.size() - 1);
            minecraft.thePlayer.addChatMessage(new ChatComponentText("[D3AD D3BUG] Logged " + recent.size() + " packets. Last: " + last.className));
        }
    }

    public void movePacketSelectionOlder() {
        int maxOffset = Math.max(0, getSelectablePacketCaptures().size() - 1);
        if (selectedPacketOffsetFromEnd < maxOffset) {
            selectedPacketOffsetFromEnd++;
        }
    }

    public void movePacketSelectionNewer() {
        if (selectedPacketOffsetFromEnd > 0) {
            selectedPacketOffsetFromEnd--;
        }
    }

    public List<SharedVariables.PacketCapture> getSelectablePacketCaptures() {
        List<SharedVariables.PacketCapture> all = SharedVariables.getRecentCapturedOutgoingPackets(256);
        java.util.ArrayList<SharedVariables.PacketCapture> filtered = new java.util.ArrayList<SharedVariables.PacketCapture>();
        for (SharedVariables.PacketCapture capture : all) {
            if (!shouldHidePacketFromList(capture.className)) {
                filtered.add(capture);
            }
        }
        return filtered;
    }

    private boolean shouldHidePacketFromList(String className) {
        return className.contains("C03PacketPlayer") || className.contains("C00PacketKeepAlive");
    }

    public SharedVariables.PacketCapture getSelectedPacketCapture() {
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

    public String getSelectedPacketLabel() {
        SharedVariables.PacketCapture capture = getSelectedPacketCapture();
        if (capture == null) {
            return "none";
        }

        return simplePacketName(capture.className);
    }

    public String simplePacketName(String className) {
        return simpleClassName(className);
    }

    private String simpleClassName(String className) {
        int dot = className.lastIndexOf('.');
        String shortName = (dot >= 0 && dot + 1 < className.length()) ? className.substring(dot + 1) : className;
        if (shortName.length() > 38) {
            return shortName.substring(0, 35) + "...";
        }
        return shortName;
    }

    public void resendSelectedCapturedPacket() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.getNetHandler() == null) {
            LOGGER.warn("Cannot resend packet: network handler null.");
            return;
        }

        SharedVariables.PacketCapture capture = getSelectedPacketCapture();
        if (capture == null || capture.packet == null) {
            LOGGER.info("No selected captured packet available for resend.");
            if (minecraft.thePlayer != null) {
                minecraft.thePlayer.addChatMessage(new ChatComponentText("[D3AD D3BUG] No packet to resend."));
            }
            return;
        }

        SharedVariables.requestBypassInterceptorPackets(1);
        minecraft.getNetHandler().addToSendQueue(capture.packet);
        LOGGER.info("Re-sent selected packet: {}", capture.className);
        if (minecraft.thePlayer != null) {
            minecraft.thePlayer.addChatMessage(new ChatComponentText("[D3AD D3BUG] Re-sent: " + capture.className));
        }
    }

    public boolean isSendUiPacketsEnabled() {
        return Config.isSendUiPackets();
    }

    public boolean isDelayUiPacketsEnabled() {
        return Config.isDelayUiPackets();
    }

    public int getRepeatMultiplier() {
        return Config.getRepeatMultiplier();
    }

    public void setRepeatMultiplier(int value) {
        Config.setRepeatMultiplier(value);
    }

    public int getDelayedPacketCount() {
        return SharedVariables.snapshotDelayedPackets().size();
    }

    public List<String> getDelayedPacketLabels() {
        List<Packet> delayed = SharedVariables.snapshotDelayedPackets();
        java.util.ArrayList<String> labels = new java.util.ArrayList<String>();
        if (delayed.isEmpty()) {
            labels.add("Queue is empty.");
            return labels;
        }

        for (int i = 0; i < delayed.size(); i++) {
            Packet packet = delayed.get(i);
            labels.add((i + 1) + ". " + simplePacketName(packet.getClass().getName()));
        }
        return labels;
    }

    public List<String> getSelectedPacketDetails() {
        SharedVariables.PacketCapture capture = getSelectedPacketCapture();
        if (capture == null) {
            java.util.ArrayList<String> lines = new java.util.ArrayList<String>();
            lines.add("No packet selected.");
            return lines;
        }
        return PacketInspector.describePacket(capture.packet);
    }

    public int getSelectedDelayedIndex() {
        int count = SharedVariables.getDelayedPacketCount();
        if (count == 0) return -1;
        if (selectedDelayedIndex >= count) selectedDelayedIndex = count - 1;
        if (selectedDelayedIndex < 0) selectedDelayedIndex = 0;
        return selectedDelayedIndex;
    }

    public void moveDelayedSelectionPrev() {
        if (selectedDelayedIndex > 0) selectedDelayedIndex--;
    }

    public void moveDelayedSelectionNext() {
        int count = SharedVariables.getDelayedPacketCount();
        if (selectedDelayedIndex < count - 1) selectedDelayedIndex++;
    }

    public String getSelectedDelayedLabel() {
        int idx = getSelectedDelayedIndex();
        if (idx < 0) return "empty";
        Packet p = SharedVariables.getDelayedPacketAt(idx);
        if (p == null) return "null";
        String channel = PacketPayloadEditor.getChannelName(p);
        String name = simplePacketName(p.getClass().getName());
        if (channel != null) {
            return (idx + 1) + ". " + name + " [" + channel + "]";
        }
        return (idx + 1) + ". " + name;
    }

    public String getSelectedDelayedHex() {
        int idx = getSelectedDelayedIndex();
        if (idx < 0) return "";
        Packet p = SharedVariables.getDelayedPacketAt(idx);
        if (p == null) return "";
        String hex = PacketPayloadEditor.extractPayloadHex(p);
        return hex != null ? hex : "(no editable payload)";
    }

    public boolean applyDelayedHex(String hexInput) {
        int idx = getSelectedDelayedIndex();
        if (idx < 0) return false;
        Packet p = SharedVariables.getDelayedPacketAt(idx);
        if (p == null) return false;
        boolean ok = PacketPayloadEditor.applyPayloadHex(p, hexInput);
        if (ok) {
            addClientChat("[D3AD D3BUG] Applied hex edit to queued packet #" + (idx + 1));
        } else {
            addClientChat("[D3AD D3BUG] Failed to apply hex (no editable payload in this packet type).");
        }
        return ok;
    }

    public void removeSelectedDelayedPacket() {
        int idx = getSelectedDelayedIndex();
        if (idx < 0) return;
        SharedVariables.removeDelayedPacketAt(idx);
        int count = SharedVariables.getDelayedPacketCount();
        if (selectedDelayedIndex >= count && count > 0) {
            selectedDelayedIndex = count - 1;
        }
        addClientChat("[D3AD D3BUG] Removed queued packet #" + (idx + 1));
    }

    public void duplicateSelectedDelayedPacket() {
        int idx = getSelectedDelayedIndex();
        if (idx < 0) return;
        SharedVariables.duplicateDelayedPacketAt(idx);
        addClientChat("[D3AD D3BUG] Duplicated queued packet #" + (idx + 1));
    }

    private void addClientChat(String message) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft != null && minecraft.thePlayer != null && message != null) {
            minecraft.thePlayer.addChatMessage(new ChatComponentText(message));
        }
    }

    private void updateMovementKeyState(Minecraft minecraft) {
        KeyBinding.setKeyBindState(minecraft.gameSettings.keyBindForward.getKeyCode(), Keyboard.isKeyDown(minecraft.gameSettings.keyBindForward.getKeyCode()));
        KeyBinding.setKeyBindState(minecraft.gameSettings.keyBindBack.getKeyCode(), Keyboard.isKeyDown(minecraft.gameSettings.keyBindBack.getKeyCode()));
        KeyBinding.setKeyBindState(minecraft.gameSettings.keyBindLeft.getKeyCode(), Keyboard.isKeyDown(minecraft.gameSettings.keyBindLeft.getKeyCode()));
        KeyBinding.setKeyBindState(minecraft.gameSettings.keyBindRight.getKeyCode(), Keyboard.isKeyDown(minecraft.gameSettings.keyBindRight.getKeyCode()));
        KeyBinding.setKeyBindState(minecraft.gameSettings.keyBindJump.getKeyCode(), Keyboard.isKeyDown(minecraft.gameSettings.keyBindJump.getKeyCode()));
        KeyBinding.setKeyBindState(minecraft.gameSettings.keyBindSneak.getKeyCode(), Keyboard.isKeyDown(minecraft.gameSettings.keyBindSneak.getKeyCode()));
        KeyBinding.setKeyBindState(minecraft.gameSettings.keyBindSprint.getKeyCode(), Keyboard.isKeyDown(minecraft.gameSettings.keyBindSprint.getKeyCode()));
    }

    private void releaseMovementKeyState(Minecraft minecraft) {
        KeyBinding.setKeyBindState(minecraft.gameSettings.keyBindForward.getKeyCode(), false);
        KeyBinding.setKeyBindState(minecraft.gameSettings.keyBindBack.getKeyCode(), false);
        KeyBinding.setKeyBindState(minecraft.gameSettings.keyBindLeft.getKeyCode(), false);
        KeyBinding.setKeyBindState(minecraft.gameSettings.keyBindRight.getKeyCode(), false);
        KeyBinding.setKeyBindState(minecraft.gameSettings.keyBindJump.getKeyCode(), false);
        KeyBinding.setKeyBindState(minecraft.gameSettings.keyBindSneak.getKeyCode(), false);
        KeyBinding.setKeyBindState(minecraft.gameSettings.keyBindSprint.getKeyCode(), false);
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private void storeScreenState(Minecraft minecraft, GuiScreen screen) {
        SharedVariables.storedScreen = screen;
        if (minecraft != null && minecraft.thePlayer != null) {
            SharedVariables.storedContainer = minecraft.thePlayer.openContainer;
        } else {
            SharedVariables.storedContainer = null;
        }
        SharedVariables.storedSpecialGuiId = resolveSpecialGuiId(screen);
        SharedVariables.storedSpecialGuiSlot = resolveSpecialGuiSlot(screen);
    }

    private void restoreSavedGuiLikeUiUtils(Minecraft minecraft) {
        if (minecraft == null || minecraft.thePlayer == null) {
            return;
        }
        if (tryRestoreSpecialGui(minecraft)) {
            return;
        }
        if (SharedVariables.storedScreen == null || SharedVariables.storedContainer == null) {
            return;
        }

        minecraft.displayGuiScreen(SharedVariables.storedScreen);
        minecraft.thePlayer.openContainer = SharedVariables.storedContainer;
        lastInlineOverlayScreen = minecraft.currentScreen;
        inlineControls.sync(minecraft, this);
    }

    private boolean tryRestoreSpecialGui(Minecraft minecraft) {
        int guiId = SharedVariables.storedSpecialGuiId;
        int slot = SharedVariables.storedSpecialGuiSlot;
        if (guiId < 0 || slot < 0 || minecraft == null || minecraft.thePlayer == null || minecraft.theWorld == null) {
            return false;
        }

        if (!isMetaBackpacksSlotStillValid(minecraft, guiId, slot)) {
            return false;
        }

        try {
            Class backbacksClass = Class.forName("com.dimach.backpacks.Backpacks");
            Field instanceField = backbacksClass.getDeclaredField("instance");
            instanceField.setAccessible(true);
            Object instance = instanceField.get(null);
            if (instance == null) {
                return false;
            }

            minecraft.thePlayer.openGui(instance, guiId, minecraft.theWorld, slot, 0, 0);
            return true;
        } catch (Throwable throwable) {
            LOGGER.warn("Failed to reopen special stored GUI.", throwable);
            return false;
        }
    }

    private boolean isMetaBackpacksSlotStillValid(Minecraft minecraft, int guiId, int slot) {
        if (minecraft == null || minecraft.thePlayer == null || minecraft.thePlayer.inventory == null || minecraft.thePlayer.inventory.mainInventory == null) {
            return false;
        }
        if (slot < 0 || slot >= minecraft.thePlayer.inventory.mainInventory.length) {
            return false;
        }

        net.minecraft.item.ItemStack stack = minecraft.thePlayer.inventory.mainInventory[slot];
        if (stack == null || stack.getItem() == null) {
            return false;
        }

        String itemClassName = stack.getItem().getClass().getName();
        if (guiId == 0) {
            return "com.dimach.backpacks.ItemBackpack".equals(itemClassName);
        }
        if (guiId == 1 || guiId == 2) {
            return "com.dimach.backpacks.ItemSpecialBackpack".equals(itemClassName);
        }
        return false;
    }

    private int resolveSpecialGuiId(GuiScreen screen) {
        if (screen == null) {
            return -1;
        }

        String className = screen.getClass().getName();
        if ("com.dimach.backpacks.gui.GuiBackpack".equals(className)) {
            return 0;
        }
        if ("com.dimach.backpacks.gui.GuiBackpackWorkbench".equals(className)) {
            return 1;
        }
        if ("com.dimach.backpacks.gui.GuiBackpackEnder".equals(className)) {
            return 2;
        }
        return -1;
    }

    private int resolveSpecialGuiSlot(GuiScreen screen) {
        if (screen == null) {
            return -1;
        }

        try {
            Method method = screen.getClass().getMethod("getBackpackSlot");
            Object result = method.invoke(screen);
            return result instanceof Integer ? ((Integer) result).intValue() : -1;
        } catch (Throwable ignored) {
            return -1;
        }
    }

    private void runOnClientThread(Minecraft minecraft, Runnable runnable) {
        if (minecraft == null || runnable == null) {
            return;
        }

        if ("Client thread".equals(Thread.currentThread().getName())) {
            runnable.run();
            return;
        }

        if (invokeClientScheduler(minecraft, "addScheduledTask", runnable)) {
            return;
        }

        if (invokeClientScheduler(minecraft, "func_152344_a", runnable)) {
            return;
        }

        LOGGER.warn("No client-thread scheduler found, running action immediately.");
        runnable.run();
    }

    private boolean invokeClientScheduler(Minecraft minecraft, String methodName, Runnable runnable) {
        try {
            Method method = Minecraft.class.getMethod(methodName, Runnable.class);
            method.invoke(minecraft, runnable);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }
}
