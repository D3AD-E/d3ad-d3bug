package com.d3ad.deadd3bug;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class Config {
    private static final Logger LOGGER = LogManager.getLogger(Config.class);
    private static final String KEY_SEND_UI_PACKETS = "sendUiPackets";
    private static final String KEY_DELAY_UI_PACKETS = "delayUiPackets";
    private static final String KEY_REPEAT_MULTIPLIER = "repeatMultiplier";

    private static final Properties PROPERTIES = new Properties();

    private static File configFile;
    private static boolean sendUiPackets = true;
    private static boolean delayUiPackets = false;
    private static int repeatMultiplier = 5;

    private Config() {
    }

    public static synchronized void init(File file) {
        configFile = file;
        load();
        save();
    }

    public static synchronized boolean isInitialized() {
        return configFile != null;
    }

    private static void load() {
        PROPERTIES.clear();
        if (configFile == null || !configFile.isFile()) {
            return;
        }

        FileInputStream input = null;
        try {
            input = new FileInputStream(configFile);
            PROPERTIES.load(input);
            sendUiPackets = Boolean.parseBoolean(PROPERTIES.getProperty(KEY_SEND_UI_PACKETS, Boolean.TRUE.toString()));
            delayUiPackets = Boolean.parseBoolean(PROPERTIES.getProperty(KEY_DELAY_UI_PACKETS, Boolean.FALSE.toString()));
            repeatMultiplier = parseRepeatMultiplier(PROPERTIES.getProperty(KEY_REPEAT_MULTIPLIER, Integer.toString(repeatMultiplier)));
        } catch (IOException exception) {
            LOGGER.warn("Failed to load config from {}", configFile, exception);
        } finally {
            if (input != null) {
                try {
                    input.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    private static void save() {
        if (configFile == null) {
            return;
        }

        File parent = configFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            LOGGER.warn("Failed to create config directory {}", parent);
            return;
        }

        PROPERTIES.setProperty(KEY_SEND_UI_PACKETS, Boolean.toString(sendUiPackets));
        PROPERTIES.setProperty(KEY_DELAY_UI_PACKETS, Boolean.toString(delayUiPackets));
        PROPERTIES.setProperty(KEY_REPEAT_MULTIPLIER, Integer.toString(repeatMultiplier));

        FileOutputStream output = null;
        try {
            output = new FileOutputStream(configFile);
            PROPERTIES.store(output, "D3AD D3BUG runtime settings");
        } catch (IOException exception) {
            LOGGER.warn("Failed to save config to {}", configFile, exception);
        } finally {
            if (output != null) {
                try {
                    output.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    public static synchronized boolean isSendUiPackets() {
        return sendUiPackets;
    }

    public static synchronized void setSendUiPackets(boolean value) {
        sendUiPackets = value;
        save();
    }

    public static synchronized boolean isDelayUiPackets() {
        return delayUiPackets;
    }

    public static synchronized void setDelayUiPackets(boolean value) {
        delayUiPackets = value;
        save();
    }

    public static synchronized int getRepeatMultiplier() {
        return repeatMultiplier;
    }

    public static synchronized void setRepeatMultiplier(int value) {
        repeatMultiplier = clampRepeatMultiplier(value);
        save();
    }

    private static int parseRepeatMultiplier(String rawValue) {
        try {
            return clampRepeatMultiplier(Integer.parseInt(rawValue));
        } catch (NumberFormatException ignored) {
            return 5;
        }
    }

    private static int clampRepeatMultiplier(int value) {
        if (value < 1) {
            return 1;
        }
        if (value > 100) {
            return 100;
        }
        return value;
    }
}
