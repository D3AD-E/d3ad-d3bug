package com.example.uiutils;

import com.example.uiutils.common.ClientPacketInterceptor;
import com.example.uiutils.common.GUIScreen;
import com.mojang.logging.LogUtils;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderTooltipEvent.Color;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

// The value here should match an entry in the META-INF/mods.toml file
@Mod(UIUtils.MODID)
public class UIUtils
{
    // Define mod id in a common place for everything to reference
    public static final String MODID = "uiutils";
    // Directly reference a slf4j logger
    private static final Logger LOGGER = LogUtils.getLogger();
    public static Font monospace;
    public static Color darkWhite;

    public static KeyMapping restoreScreenKey;
    public static Minecraft mc = Minecraft.getInstance();
    // Create a Deferred Register to hold Blocks which will all be registered under the "examplemod" namespace

    public UIUtils()
    {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::onRegisterKeyBindings);
        // Register ourselves for server and other game events we are interested in
        MinecraftForge.EVENT_BUS.register(this);

        // Register the item to a creative tab
        modEventBus.addListener(this::addCreative);

        // Register our mod's ForgeConfigSpec so that Forge can create and load the config file for us
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }


    private void onRegisterKeyBindings(RegisterKeyMappingsEvent event) {
        restoreScreenKey = new KeyMapping("Restore Screen", GLFW.GLFW_KEY_V, "UI Utils");
        event.register(restoreScreenKey);
    }
    
    private void commonSetup(final FMLCommonSetupEvent event)
    {
        // Some common setup code
        LOGGER.info("HELLO FROM COMMON SETUP");

    }

    // Add the example block item to the building blocks tab
    private void addCreative(BuildCreativeModeTabContentsEvent event)
    {

    }

    @SubscribeEvent
    @OnlyIn(Dist.CLIENT)
    public void onClientConnected(ClientPlayerNetworkEvent.LoggingIn event) {
        // Get the client's connection
        Connection connection = Minecraft.getInstance().getConnection().getConnection();
        if (connection != null) {
            connection.channel().pipeline().addBefore("packet_handler", "examplemod_packet_interceptor", new ClientPacketInterceptor());
            LOGGER.info("Client packet interceptor added to the pipeline");
        }
    }
    

    @SubscribeEvent
    @OnlyIn(Dist.CLIENT)
    public void onClientTick(ClientTickEvent event) {
//        if (restoreScreenKey.consumeClick() && SharedVariables.storedScreen != null && SharedVariables.storedScreenHandler != null && mc.player != null) {
//            mc.setScreen(SharedVariables.storedScreen);
//            mc.player.containerMenu = SharedVariables.storedScreenHandler;
//        }
    }
    
    @SubscribeEvent
    @OnlyIn(Dist.CLIENT)
    public void onScreenInit(ScreenEvent.Init event) {
        Screen screen = event.getScreen();
        if (screen instanceof GUIScreen) {
            // If the screen is already a CustomScreen, do nothing
            return;
        }

        // Open the custom screen when a specific condition is met
        Minecraft.getInstance().setScreen(new GUIScreen(Component.literal("Custom UI")));
    }
        
    
    // You can use SubscribeEvent and let the Event Bus discover methods to call
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event)
    {
        // Do something when the server starts
        LOGGER.info("HELLO from server starting");
    }

    // You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
    @Mod.EventBusSubscriber(modid = MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientModEvents
    {
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event)
        {
            // Some client setup code
            LOGGER.info("HELLO FROM CLIENT SETUP");
            LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
        }
    }
}
