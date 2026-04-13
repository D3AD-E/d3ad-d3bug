package com.d3ad.deadd3bug.common;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.network.Packet;

public class SharedVariables {
    public static final ArrayList<Packet> delayedUIPackets = new ArrayList<Packet>();
    private static final int MAX_CAPTURED_PACKETS = 256;
    private static final ArrayList<PacketCapture> capturedOutgoingPackets = new ArrayList<PacketCapture>();
    private static boolean suppressNextWindowClickPacket = false;

    public static GuiScreen storedScreen = null;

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
}
