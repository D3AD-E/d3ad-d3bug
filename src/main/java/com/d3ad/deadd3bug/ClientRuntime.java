package com.d3ad.deadd3bug;

import java.io.File;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

import com.d3ad.deadd3bug.common.ClientPacketInterceptor;
import com.d3ad.deadd3bug.common.PacketInspector;
import com.d3ad.deadd3bug.common.SharedVariables;
import com.d3ad.deadd3bug.gui.InjectedControlScreen;
import com.d3ad.deadd3bug.utils.RandUtil;

import io.netty.channel.ChannelPipeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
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
    private volatile NetworkManager hookedConnection;
    private Thread runtimeThread;
    private int selectedPacketOffsetFromEnd;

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
                    updateMovementPassthrough(minecraft);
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
                    toggleControlScreen(Minecraft.getMinecraft());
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

    private void toggleControlScreen(Minecraft minecraft) {
        if (minecraft.currentScreen instanceof InjectedControlScreen) {
            closeControlScreen(minecraft);
            return;
        }

        GuiScreen previousScreen = minecraft.currentScreen;
        if (!(previousScreen instanceof InjectedControlScreen)) {
            SharedVariables.storedScreen = previousScreen;
        }

        minecraft.displayGuiScreen(new InjectedControlScreen(this, previousScreen));
    }

    public void closeControlScreen(Minecraft minecraft) {
        minecraft.displayGuiScreen(SharedVariables.storedScreen);
    }

    private void restoreStoredScreen(Minecraft minecraft) {
        minecraft.displayGuiScreen(SharedVariables.storedScreen);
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
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft != null && minecraft.getNetHandler() != null) {
            List<Packet> packets = SharedVariables.snapshotDelayedPackets();
            Config.setDelayUiPackets(false);
            SharedVariables.requestBypassInterceptorPackets(packets.size());
            for (Packet packet : packets) {
                minecraft.getNetHandler().addToSendQueue(packet);
            }
        } else {
            LOGGER.warn("Minecraft network handler was null.");
        }

        SharedVariables.clearDelayedPackets();
    }

    public void sendDelayedPacketsAndDisconnect() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft != null && minecraft.getNetHandler() != null) {
            NetworkManager connection = minecraft.getNetHandler().getNetworkManager();
            List<Packet> packets = SharedVariables.snapshotDelayedPackets();
            Config.setDelayUiPackets(false);
            SharedVariables.requestBypassInterceptorPackets(packets.size());
            for (Packet packet : packets) {
                minecraft.getNetHandler().addToSendQueue(packet);
            }

            connection.closeChannel(new ChatComponentText("Disconnecting"));
        } else {
            LOGGER.warn("Minecraft network handler was null.");
        }

        SharedVariables.clearDelayedPackets();
    }

    public void saveCurrentScreen(GuiScreen screen) {
        if (!(screen instanceof InjectedControlScreen)) {
            SharedVariables.storedScreen = screen;
        }
    }

    public void restoreGui() {
        final Minecraft minecraft = Minecraft.getMinecraft();
        runOnClientThread(minecraft, new Runnable() {
            @Override
            public void run() {
                if (minecraft != null && SharedVariables.storedScreen != null) {
                    minecraft.displayGuiScreen(SharedVariables.storedScreen);
                }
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
