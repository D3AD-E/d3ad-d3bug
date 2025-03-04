package com.d3ad.deadd3bug.common;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket;
import net.minecraft.network.protocol.game.ServerboundSignUpdatePacket;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.d3ad.deadd3bug.Config;

public class ClientPacketInterceptor extends ChannelOutboundHandlerAdapter {
    private static final Logger LOGGER = LogManager.getLogger("ClientPacketInterceptor");

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
        // Intercept outgoing packets (client to server)
        if (msg instanceof Packet<?>) {
//        	LOGGER.info("Intercepted outgoing packet: {}", msg.getClass().getSimpleName(), msg, msg.getClass());

            // Example: Block UI-related packets
            if (!Config.SEND_UI_PACKETS.get() && (msg instanceof ServerboundContainerClickPacket || msg instanceof ServerboundContainerButtonClickPacket)) {
                LOGGER.info("Blocked UI packet: {}", msg.getClass().getSimpleName());
                return; // Block the packet
            }
            // Example: Delay UI-related packets
            if (Config.DELAY_UI_PACKETS.get() && (msg instanceof ServerboundContainerClickPacket || msg instanceof ServerboundContainerButtonClickPacket)) {
                LOGGER.info("Delayed UI packet: {}", msg.getClass().getSimpleName());
                SharedVariables.delayedUIPackets.add((Packet<?>)msg);
                return; // Block the packet
            }
        }

        // Allow the packet to proceed
        super.write(ctx, msg, promise);
    }
}