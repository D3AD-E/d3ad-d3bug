package com.d3ad.deadd3bug.common;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.inventory.Container;
import net.minecraft.network.Packet;

public class SharedVariables {
    public static final List<Packet> delayedUIPackets = Collections.synchronizedList(new ArrayList<Packet>());
    private static final int MAX_CAPTURED_PACKETS = 256;
    private static final ArrayList<PacketCapture> capturedOutgoingPackets = new ArrayList<PacketCapture>();
    private static boolean suppressNextWindowClickPacket = false;
    private static boolean suppressNextCloseWindowPacket = false;
    private static int bypassInterceptorPackets = 0;

    public static GuiScreen storedScreen = null;
    public static Container storedContainer = null;
    public static int storedSpecialGuiId = -1;
    public static int storedSpecialGuiSlot = -1;

    public static class PacketCapture {
        public final long timestampMs;
        public final String className;
        public final Packet packet;

        public PacketCapture(Packet packet) {
            this.timestampMs = System.currentTimeMillis();
            this.className = packet.getClass().getName();
            this.packet = packet;
        }
    }

    public static synchronized void captureOutgoingPacket(Packet packet) {
        capturedOutgoingPackets.add(new PacketCapture(packet));
        if (capturedOutgoingPackets.size() > MAX_CAPTURED_PACKETS) {
            capturedOutgoingPackets.remove(0);
        }
    }

    public static synchronized PacketCapture getLastCapturedOutgoingPacket() {
        if (capturedOutgoingPackets.isEmpty()) {
            return null;
        }
        return capturedOutgoingPackets.get(capturedOutgoingPackets.size() - 1);
    }

    public static synchronized List<PacketCapture> getRecentCapturedOutgoingPackets(int count) {
        int safeCount = Math.max(0, count);
        int start = Math.max(0, capturedOutgoingPackets.size() - safeCount);
        return new ArrayList<PacketCapture>(capturedOutgoingPackets.subList(start, capturedOutgoingPackets.size()));
    }

    public static void clearDelayedPackets() {
        synchronized (delayedUIPackets) {
            delayedUIPackets.clear();
        }
    }

    public static List<Packet> snapshotDelayedPackets() {
        synchronized (delayedUIPackets) {
            return new ArrayList<Packet>(delayedUIPackets);
        }
    }

    public static Packet getDelayedPacketAt(int index) {
        synchronized (delayedUIPackets) {
            if (index < 0 || index >= delayedUIPackets.size()) {
                return null;
            }
            return delayedUIPackets.get(index);
        }
    }

    public static int getDelayedPacketCount() {
        synchronized (delayedUIPackets) {
            return delayedUIPackets.size();
        }
    }

    public static void removeDelayedPacketAt(int index) {
        synchronized (delayedUIPackets) {
            if (index >= 0 && index < delayedUIPackets.size()) {
                delayedUIPackets.remove(index);
            }
        }
    }

    public static void duplicateDelayedPacketAt(int index) {
        synchronized (delayedUIPackets) {
            if (index >= 0 && index < delayedUIPackets.size()) {
                Packet original = delayedUIPackets.get(index);
                delayedUIPackets.add(index + 1, original);
            }
        }
    }

    public static synchronized void requestSuppressNextWindowClickPacket() {
        suppressNextWindowClickPacket = true;
    }

    public static synchronized boolean consumeSuppressNextWindowClickPacket() {
        if (!suppressNextWindowClickPacket) {
            return false;
        }
        suppressNextWindowClickPacket = false;
        return true;
    }

    public static synchronized void requestSuppressNextCloseWindowPacket() {
        suppressNextCloseWindowPacket = true;
    }

    public static synchronized boolean consumeSuppressNextCloseWindowPacket() {
        if (!suppressNextCloseWindowPacket) {
            return false;
        }
        suppressNextCloseWindowPacket = false;
        return true;
    }

    public static synchronized void requestBypassInterceptorPackets(int count) {
        if (count > 0) {
            bypassInterceptorPackets += count;
        }
    }

    public static synchronized boolean consumeBypassInterceptorPacket() {
        if (bypassInterceptorPackets <= 0) {
            return false;
        }
        bypassInterceptorPackets--;
        return true;
    }
}
