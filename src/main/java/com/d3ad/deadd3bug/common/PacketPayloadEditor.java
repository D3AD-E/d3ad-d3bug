package com.d3ad.deadd3bug.common;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.network.Packet;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class PacketPayloadEditor {
    private static final Logger LOGGER = LogManager.getLogger(PacketPayloadEditor.class);

    private PacketPayloadEditor() {
    }

    public static byte[] extractPayload(Packet packet) {
        if (packet == null) {
            return null;
        }
        PayloadField pf = findPayloadField(packet);
        if (pf == null) {
            return null;
        }
        return pf.readBytes();
    }

    public static String extractPayloadHex(Packet packet) {
        byte[] raw = extractPayload(packet);
        if (raw == null) {
            return null;
        }
        return bytesToHex(raw);
    }

    public static boolean applyPayloadHex(Packet packet, String hexString) {
        if (packet == null || hexString == null) {
            return false;
        }
        byte[] newBytes = hexToBytes(hexString);
        if (newBytes == null) {
            return false;
        }
        PayloadField pf = findPayloadField(packet);
        if (pf == null) {
            return false;
        }
        return pf.writeBytes(newBytes);
    }

    public static String getChannelName(Packet packet) {
        if (packet == null) {
            return null;
        }
        Class<?> current = packet.getClass();
        while (current != null && current != Object.class) {
            for (Field field : current.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                if (field.getType() != String.class) continue;
                try {
                    field.setAccessible(true);
                    Object val = field.get(packet);
                    if (val instanceof String) {
                        String s = (String) val;
                        if (s.length() > 0 && !s.startsWith("/")) {
                            return s;
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
            current = current.getSuperclass();
        }
        return null;
    }

    public static String bytesToHex(byte[] data) {
        if (data == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < data.length; i++) {
            if (i > 0) sb.append(' ');
            int v = data[i] & 0xFF;
            if (v < 16) sb.append('0');
            sb.append(Integer.toHexString(v).toUpperCase());
        }
        return sb.toString();
    }

    public static byte[] hexToBytes(String hex) {
        if (hex == null) return null;
        String cleaned = hex.replaceAll("[^0-9A-Fa-f]", "");
        if (cleaned.length() == 0) return new byte[0];
        if (cleaned.length() % 2 != 0) {
            cleaned = "0" + cleaned;
        }
        byte[] result = new byte[cleaned.length() / 2];
        for (int i = 0; i < result.length; i++) {
            result[i] = (byte) Integer.parseInt(cleaned.substring(i * 2, i * 2 + 2), 16);
        }
        return result;
    }

    private static PayloadField findPayloadField(Packet packet) {
        Class<?> current = packet.getClass();
        PayloadField byteBufField = null;
        PayloadField byteArrayField = null;

        while (current != null && current != Object.class) {
            for (Field field : current.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                try {
                    field.setAccessible(true);
                    if (ByteBuf.class.isAssignableFrom(field.getType())) {
                        if (byteBufField == null) {
                            byteBufField = new ByteBufPayloadField(field, packet);
                        }
                    } else if (field.getType() == byte[].class) {
                        if (byteArrayField == null) {
                            byteArrayField = new ByteArrayPayloadField(field, packet);
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
            current = current.getSuperclass();
        }

        if (byteBufField != null) return byteBufField;
        return byteArrayField;
    }

    private interface PayloadField {
        byte[] readBytes();
        boolean writeBytes(byte[] data);
    }

    private static class ByteBufPayloadField implements PayloadField {
        private final Field field;
        private final Object instance;

        ByteBufPayloadField(Field field, Object instance) {
            this.field = field;
            this.instance = instance;
        }

        @Override
        public byte[] readBytes() {
            try {
                ByteBuf buf = (ByteBuf) field.get(instance);
                if (buf == null) return new byte[0];
                ByteBuf dup = buf.duplicate();
                byte[] data = new byte[dup.readableBytes()];
                dup.getBytes(dup.readerIndex(), data);
                return data;
            } catch (Throwable t) {
                LOGGER.warn("Failed to read ByteBuf payload", t);
                return null;
            }
        }

        @Override
        public boolean writeBytes(byte[] data) {
            try {
                ByteBuf newBuf = Unpooled.wrappedBuffer(data);
                field.set(instance, newBuf);
                return true;
            } catch (Throwable t) {
                LOGGER.warn("Failed to write ByteBuf payload", t);
                return false;
            }
        }
    }

    private static class ByteArrayPayloadField implements PayloadField {
        private final Field field;
        private final Object instance;

        ByteArrayPayloadField(Field field, Object instance) {
            this.field = field;
            this.instance = instance;
        }

        @Override
        public byte[] readBytes() {
            try {
                byte[] data = (byte[]) field.get(instance);
                if (data == null) return new byte[0];
                byte[] copy = new byte[data.length];
                System.arraycopy(data, 0, copy, 0, data.length);
                return copy;
            } catch (Throwable t) {
                LOGGER.warn("Failed to read byte[] payload", t);
                return null;
            }
        }

        @Override
        public boolean writeBytes(byte[] data) {
            try {
                field.set(instance, data);
                return true;
            } catch (Throwable t) {
                LOGGER.warn("Failed to write byte[] payload", t);
                return false;
            }
        }
    }
}
