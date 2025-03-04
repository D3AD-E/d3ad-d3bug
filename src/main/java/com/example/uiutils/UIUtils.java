package com.example.uiutils;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import com.example.uiutils.common.ClientPacketInterceptor;
import com.example.uiutils.gui.ButtonElement;
import com.mojang.logging.LogUtils;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.Connection;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderTooltipEvent.Color;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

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
    private static boolean areButtonsVisible = false;
    public static KeyMapping restoreScreenKey;
    public static Minecraft mc = Minecraft.getInstance();
    private static boolean isClickProcessed = false;
    private final List<ButtonElement> buttons = new ArrayList<>();

    // Create a Deferred Register to hold Blocks which will all be registered under the "examplemod" namespace

    public UIUtils()
    {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::onRegisterKeyBindings);
        // Register ourselves for server and other game events we are interested in
        MinecraftForge.EVENT_BUS.register(this);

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
    public void onKeyPress(InputEvent.Key event) {
    	 if (event.getAction() == GLFW.GLFW_PRESS) {
             if (restoreScreenKey.matches(event.getKey(), event.getScanCode())) {
                 areButtonsVisible = !areButtonsVisible;
                     if (areButtonsVisible) {
                         createButtons();
                     } else {
                         buttons.clear();
                     }

             }
         }
    }



    @SubscribeEvent
    @OnlyIn(Dist.CLIENT)
    public void onGuiRender(ScreenEvent.Render.Post event) {
        if (areButtonsVisible) {
            for (ButtonElement button : buttons) {
                button.draw(event.getGuiGraphics());
            }
        }
    }

    @SubscribeEvent
    @OnlyIn(Dist.CLIENT)
    public void onMouseClick(InputEvent.MouseButton event) {
		if(event.getAction() == GLFW.GLFW_PRESS && !isClickProcessed)
		{
			isClickProcessed = true;
	    	for (ButtonElement button : buttons) {
	          button.click(event.getButton());
	        }
		}
		else if (event.getAction() == GLFW.GLFW_RELEASE) {
			isClickProcessed = false;
		}
    }


    private void createButtons() {
        buttons.clear();
        buttons.add(new ButtonElement("Test"));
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
