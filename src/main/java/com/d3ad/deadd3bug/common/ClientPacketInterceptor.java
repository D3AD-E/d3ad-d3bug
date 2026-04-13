package com.d3ad.deadd3bug.common;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.network.play.client.C0FPacketConfirmTransaction;
import net.minecraft.network.play.client.C10PacketCreativeInventoryAction;
import net.minecraft.network.play.client.C11PacketEnchantItem;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.d3ad.deadd3bug.Config;

public class ClientPacketInterceptor extends ChannelOutboundHandlerAdapter {
    private static final Logger LOGGER = LogManager.getLogger("ClientPacketInterceptor");

    private boolean isGuiPacket(Object msg) {
        return msg instanceof C0EPacketClickWindow
            || msg instanceof C11PacketEnchantItem
            || msg instanceof C0DPacketCloseWindow
            || msg instanceof C0FPacketConfirmTransaction
            || msg instanceof C10PacketCreativeInventoryAction;
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
        if (msg instanceof Packet) {
            if (msg instanceof C0EPacketClickWindow && SharedVariables.consumeSuppressNextWindowClickPacket()) {
                LOGGER.debug("Suppressed synthetic click window packet triggered by overlay button.");
                return;
            }

            SharedVariables.captureOutgoingPacket((Packet) msg);

            if (isGuiPacket(msg) && !Config.isSendUiPackets()) {
                LOGGER.info("Blocked UI packet: {}", msg.getClass().getSimpleName());
                return;
            }

            if (isGuiPacket(msg) && Config.isDelayUiPackets()) {
                LOGGER.info("Delayed UI packet: {}", msg.getClass().getSimpleName());
                SharedVariables.delayedUIPackets.add((Packet) msg);
                return;
            }
        }

        super.write(ctx, msg, promise);
    }
}