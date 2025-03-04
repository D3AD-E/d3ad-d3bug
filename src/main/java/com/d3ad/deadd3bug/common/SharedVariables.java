package com.d3ad.deadd3bug.common;

import java.util.ArrayList;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.protocol.Packet;

public class SharedVariables {
    public static ArrayList<Packet<?>> delayedUIPackets = new ArrayList<>();

    public static Screen storedScreen = null;
}
