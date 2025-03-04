package com.d3ad.deadd3bug;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
// An example config class. This is not required, but it's a good idea to have one to keep your config organized.
// Demonstrates how to use Forge's config APIs
@Mod.EventBusSubscriber(modid = DeadDebugMain.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class Config
{
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static ForgeConfigSpec.BooleanValue SEND_UI_PACKETS =  BUILDER.comment("Whether to send UI-related packets.")
            .define("sendUIPackets", true);
    public static ForgeConfigSpec.BooleanValue DELAY_UI_PACKETS= BUILDER.comment("Whether to delay UI-related packets.")
            .define("delayUIPackets", false);

    static final ForgeConfigSpec SPEC = BUILDER.build();

    @SubscribeEvent
    static void onLoad(final ModConfigEvent event)
    {
    }
}
