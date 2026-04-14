package com.d3ad.deadd3bug.common;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.Packet;

public final class PacketInspector {
    private static final int MAX_FIELD_LINES = 18;
    private static final int MAX_BYTES = 48;
    private static final int MAX_VALUE_LENGTH = 88;

    private PacketInspector() {
    }

    public static List<String> describePacket(Packet packet) {
        ArrayList<String> lines = new ArrayList<String>();
        if (packet == null) {
            lines.add("No packet selected.");
            return lines;
        }

        Class packetClass = packet.getClass();
        lines.add("Class: " + packetClass.getName());
        addPacketHints(lines, packet, packetClass);
        collectFields(lines, packet, packetClass);
        if (lines.size() > MAX_FIELD_LINES) {
            lines = new ArrayList<String>(lines.subList(0, MAX_FIELD_LINES));
            lines.add("... more fields omitted");
        }
        return lines;
    }

    private static void addPacketHints(List<String> lines, Object instance, Class type) {
        String channel = null;
        String commandText = null;
        Integer payloadLength = null;

        Class current = type;
        while (current != null && current != Object.class) {
            Field[] fields = current.getDeclaredFields();
            for (int i = 0; i < fields.length; i++) {
                Field field = fields[i];
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }

                try {
                    field.setAccessible(true);
                    Object value = field.get(instance);
                    if (channel == null && value instanceof String) {
                        String text = (String) value;
                        if (text.startsWith("/")) {
                            commandText = text;
                        } else {
                            channel = text;
                        }
                    }
                    if (payloadLength == null && value instanceof ByteBuf) {
                        payloadLength = Integer.valueOf(((ByteBuf) value).readableBytes());
                    }
                    if (payloadLength == null && value instanceof byte[]) {
                        payloadLength = Integer.valueOf(((byte[]) value).length);
                    }
                } catch (Throwable ignored) {
                }
            }
            current = current.getSuperclass();
        }

        if (channel != null && channel.length() > 0) {
            lines.add("Channel: " + truncate(channel));
        }
        if (commandText != null && commandText.length() > 0) {
            lines.add("Command/chat: " + truncate(commandText));
        }
        if (payloadLength != null) {
            lines.add("Payload bytes: " + payloadLength);
        }
    }

    private static void collectFields(List<String> lines, Object instance, Class type) {
        Class current = type;
        while (current != null && current != Object.class) {
            Field[] fields = current.getDeclaredFields();
            for (int i = 0; i < fields.length; i++) {
                Field field = fields[i];
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }

                try {
                    field.setAccessible(true);
                    Object value = field.get(instance);
                    lines.add(field.getName() + ": " + formatValue(value));
                } catch (Throwable throwable) {
                    lines.add(field.getName() + ": <error " + throwable.getClass().getSimpleName() + ">");
                }
            }
            current = current.getSuperclass();
        }
    }

    private static String formatValue(Object value) {
        if (value == null) {
            return "null";
        }

        if (value instanceof String || value instanceof Number || value instanceof Boolean || value instanceof Character) {
            return truncate(String.valueOf(value));
        }

        if (value instanceof ByteBuf) {
            return describeByteBuf((ByteBuf) value);
        }

        if (value instanceof byte[]) {
            return describeByteArray((byte[]) value);
        }

        Class valueClass = value.getClass();
        if (valueClass.isArray()) {
            return describeArray(value);
        }

        return truncate(String.valueOf(value) + " [" + valueClass.getSimpleName() + "]");
    }

    private static String describeByteBuf(ByteBuf buffer) {
        ByteBuf copy = buffer.duplicate();
        int readable = copy.readableBytes();
        int previewLength = Math.min(readable, MAX_BYTES);
        byte[] preview = new byte[previewLength];
        copy.getBytes(copy.readerIndex(), preview);
        return "ByteBuf len=" + readable + " hex=" + toHex(preview, readable > previewLength);
    }

    private static String describeByteArray(byte[] data) {
        int previewLength = Math.min(data.length, MAX_BYTES);
        byte[] preview = new byte[previewLength];
        System.arraycopy(data, 0, preview, 0, previewLength);
        return "byte[" + data.length + "] hex=" + toHex(preview, data.length > previewLength);
    }

    private static String describeArray(Object array) {
        int length = Array.getLength(array);
        ArrayList<String> values = new ArrayList<String>();
        int limit = Math.min(length, 4);
        for (int i = 0; i < limit; i++) {
            values.add(String.valueOf(Array.get(array, i)));
        }
        String suffix = length > limit ? ", ..." : "";
        return truncate("array[" + length + "] " + values.toString() + suffix);
    }

    private static String toHex(byte[] data, boolean truncated) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < data.length; i++) {
            if (i > 0) {
                builder.append(' ');
            }
            int value = data[i] & 0xFF;
            if (value < 16) {
                builder.append('0');
            }
            builder.append(Integer.toHexString(value).toUpperCase());
        }
        if (truncated) {
            builder.append(" ...");
        }
        return truncate(builder.toString());
    }

    private static String truncate(String input) {
        if (input == null || input.length() <= MAX_VALUE_LENGTH) {
            return input;
        }
        return input.substring(0, MAX_VALUE_LENGTH - 3) + "...";
    }
}
