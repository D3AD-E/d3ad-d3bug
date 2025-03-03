package com.example.uiutils;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import java.util.ArrayList;
// An example config class. This is not required, but it's a good idea to have one to keep your config organized.
// Demonstrates how to use Forge's config APIs
@Mod.EventBusSubscriber(modid = UIUtils.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class Config
{
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static ForgeConfigSpec.BooleanValue SEND_UI_PACKETS =  BUILDER.comment("Whether to send UI-related packets.")
            .define("sendUIPackets", true);
    public static ForgeConfigSpec.BooleanValue DELAY_UI_PACKETS= BUILDER.comment("Whether to delay UI-related packets.")
            .define("delayUIPackets", false);
    public static ForgeConfigSpec.BooleanValue SHOULD_EDIT_SIGN = BUILDER.comment("Whether to allow editing signs.")
            .define("shouldEditSign", true);
    
    static final ForgeConfigSpec SPEC = BUILDER.build();
    public static boolean sendUIPackets = true;
    public static boolean delayUIPackets = false;
    public static boolean shouldEditSign = true;

    public static boolean enabled = true;
    public static boolean isMac = false;
    public static boolean bypassResourcePack = false;
    public static boolean resourcePackForceDeny = false;

    @SubscribeEvent
    static void onLoad(final ModConfigEvent event)
    {
    }
}
