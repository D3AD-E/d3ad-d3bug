package com.d3ad.deadd3bug;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

public class Config {
    private static final String CATEGORY = "general";
    private static Configuration configuration;

    private static boolean sendUiPackets = true;
    private static boolean delayUiPackets = false;

    public static void init(File file) {
        configuration = new Configuration(file);
        sync();
    }

    public static void sync() {
        if (configuration == null) {
            return;
        }

        sendUiPackets = configuration.get(CATEGORY, "sendUIPackets", true, "Whether to send UI-related packets.").getBoolean(true);
        delayUiPackets = configuration.get(CATEGORY, "delayUIPackets", false, "Whether to delay UI-related packets.").getBoolean(false);

        if (configuration.hasChanged()) {
            configuration.save();
        }
    }

    public static boolean isSendUiPackets() {
        return sendUiPackets;
    }

    public static void setSendUiPackets(boolean value) {
        sendUiPackets = value;
        if (configuration != null) {
            configuration.get(CATEGORY, "sendUIPackets", true).set(value);
            configuration.save();
        }
    }

    public static boolean isDelayUiPackets() {
        return delayUiPackets;
    }

    public static void setDelayUiPackets(boolean value) {
        delayUiPackets = value;
        if (configuration != null) {
            configuration.get(CATEGORY, "delayUIPackets", false).set(value);
            configuration.save();
        }
    }
}
