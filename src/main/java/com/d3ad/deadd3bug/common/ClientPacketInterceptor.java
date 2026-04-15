package com.d3ad.deadd3bug.common;

import cpw.mods.fml.common.network.internal.FMLProxyPacket;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C01PacketChatMessage;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.network.play.client.C0FPacketConfirmTransaction;
import net.minecraft.network.play.client.C10PacketCreativeInventoryAction;
import net.minecraft.network.play.client.C11PacketEnchantItem;
import net.minecraft.network.play.client.C17PacketCustomPayload;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.d3ad.deadd3bug.Config;

public class ClientPacketInterceptor extends ChannelOutboundHandlerAdapter {
    private static final Logger LOGGER = LogManager.getLogger("ClientPacketInterceptor");
    private static final String SCRIPT_MONSTERS_CHANNEL = "ScriptMonsters";

    private boolean isGuiPacket(Object msg) {
        return msg instanceof C0EPacketClickWindow
            || msg instanceof C11PacketEnchantItem
            || msg instanceof C0DPacketCloseWindow
            || msg instanceof C0FPacketConfirmTransaction
            || msg instanceof C10PacketCreativeInventoryAction;
    }

    private boolean isForgePacket(Object msg) {
        return msg instanceof C17PacketCustomPayload
            || msg instanceof FMLProxyPacket;
    }

    private boolean isChatPacket(Object msg) {
        return msg instanceof C01PacketChatMessage;
    }

    private boolean shouldManagePacket(Object msg) {
        return isGuiPacket(msg) || isForgePacket(msg) || isChatPacket(msg);
    }

    private boolean isScriptMonstersForgePacket(Object msg) {
        String channelName = resolveForgeChannelName(msg);
        return channelName != null && channelName.contains(SCRIPT_MONSTERS_CHANNEL);
    }

    private String resolveForgeChannelName(Object msg) {
        if (msg instanceof C17PacketCustomPayload) {
            return invokeChannelName(msg, new String[] { "func_149559_c", "getChannelName" });
        }
        if (msg instanceof FMLProxyPacket) {
            return invokeChannelName(msg, new String[] { "channel", "getChannel" });
        }
        return null;
    }

    private String invokeChannelName(Object packet, String[] methodNames) {
        for (int i = 0; i < methodNames.length; i++) {
            try {
                Object result = packet.getClass().getMethod(methodNames[i]).invoke(packet);
                if (result instanceof String) {
                    return (String) result;
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
        if (msg instanceof Packet) {
            if (msg instanceof C0EPacketClickWindow && SharedVariables.consumeSuppressNextWindowClickPacket()) {
                LOGGER.debug("Suppressed synthetic click window packet triggered by overlay button.");
                return;
            }
            if (msg instanceof C0DPacketCloseWindow && SharedVariables.consumeSuppressNextCloseWindowPacket()) {
                LOGGER.debug("Suppressed close window packet triggered by inline close action.");
                return;
            }

            boolean skipScriptMonstersCaptureAndDelay = isScriptMonstersForgePacket(msg);
            if (!skipScriptMonstersCaptureAndDelay) {
                SharedVariables.captureOutgoingPacket((Packet) msg);
            }

            if (SharedVariables.consumeBypassInterceptorPacket()) {
                super.write(ctx, msg, promise);
                return;
            }

            if (shouldManagePacket(msg) && !Config.isSendUiPackets()) {
                LOGGER.info("Blocked managed packet: {}", msg.getClass().getSimpleName());
                return;
            }

            if (shouldManagePacket(msg) && Config.isDelayUiPackets() && !skipScriptMonstersCaptureAndDelay) {
                LOGGER.info("Delayed managed packet: {}", msg.getClass().getSimpleName());
                SharedVariables.delayedUIPackets.add((Packet) msg);
                return;
            }
        }

        super.write(ctx, msg, promise);
    }
}