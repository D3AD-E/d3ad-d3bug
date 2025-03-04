package com.d3ad.deadd3bug;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import com.d3ad.deadd3bug.common.ClientPacketInterceptor;
import com.d3ad.deadd3bug.common.SharedVariables;
import com.d3ad.deadd3bug.gui.ButtonElement;
import com.d3ad.deadd3bug.gui.Colors;
import com.d3ad.deadd3bug.gui.EmptyScreen;
import com.d3ad.deadd3bug.utils.RandUtil;
import com.mojang.logging.LogUtils;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;

// The value here should match an entry in the META-INF/mods.toml file
@Mod(DeadDebugMain.MODID)
public class DeadDebugMain
{
    // Define mod id in a common place for everything to reference
    public static final String MODID = "deadd3bug";
    // Directly reference a slf4j logger
    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean areButtonsVisible = false;
    private static KeyMapping openUiScreenKey;
    private static KeyMapping restoreScreenKey;
    public static Minecraft mc = Minecraft.getInstance();
    private static boolean isClickProcessed = false;
    private final List<ButtonElement> buttons = new ArrayList<>();
    private static ButtonElement titleButton = null;
    public DeadDebugMain()
    {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        modEventBus.addListener(this::onRegisterKeyBindings);
        // Register ourselves for server and other game events we are interested in
        MinecraftForge.EVENT_BUS.register(this);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        isClickProcessed = false;
       
    }

    private void onRegisterKeyBindings(RegisterKeyMappingsEvent event) {
    	openUiScreenKey = new KeyMapping("Open UI", GLFW.GLFW_KEY_V, "UI Utils");
        event.register(openUiScreenKey);
        restoreScreenKey = new KeyMapping("Open stored screen", GLFW.GLFW_KEY_X, "Screen");
        event.register(restoreScreenKey);
    }


    @SubscribeEvent
    @OnlyIn(Dist.CLIENT)
    public void onClientConnected(ClientPlayerNetworkEvent.LoggingIn event) {
        // Get the client's connection
        Connection connection = Minecraft.getInstance().getConnection().getConnection();
        if (connection != null) {
            connection.channel().pipeline().addBefore("packet_handler", RandUtil.str(), new ClientPacketInterceptor());
        }
    }

    @SubscribeEvent
    @OnlyIn(Dist.CLIENT)
    public void onKeyPress(InputEvent.Key event) {
    	 if (event.getAction() == GLFW.GLFW_PRESS) {
             if (openUiScreenKey.matches(event.getKey(), event.getScanCode())) {
                 areButtonsVisible = !areButtonsVisible;
                 if (areButtonsVisible) {
                	 if(mc.screen == null)
                		 mc.setScreen(new EmptyScreen());
                	 createButtons();
                 } else {
                	 titleButton = null;
                	 buttons.clear();
                	 if(mc.screen instanceof EmptyScreen)
                		 mc.setScreen(null);
                 }
             }
             else if (restoreScreenKey.matches(event.getKey(), event.getScanCode())) {
            	 mc.setScreen(SharedVariables.storedScreen);
             }
         }
    }



    @SubscribeEvent
    @OnlyIn(Dist.CLIENT)
    public void onGuiRender(ScreenEvent.Render.Post event) {
        if (areButtonsVisible) {
        	titleButton.draw(event.getGuiGraphics());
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
			boolean wasButtonPressed = false;
	    	for (ButtonElement button : buttons) {
	          wasButtonPressed = button.click(event.getButton());
	          if(wasButtonPressed)
	        	  break;
	        }
	    	//we should rerender only the button that was pressed but I am too lazy for that
	    	if(wasButtonPressed)
	    		createButtons();
		}
		else  {
			isClickProcessed = false;
		}
    }

    private void toggleUIPackets(ButtonElement button) {
        boolean currentValue = Config.SEND_UI_PACKETS.get();
        Config.SEND_UI_PACKETS.set(!currentValue); // Toggle the value
    }
    
    private void toggleDelayPackets(ButtonElement button) {
        boolean currentValue = Config.DELAY_UI_PACKETS.get();
        Config.DELAY_UI_PACKETS.set(!currentValue); // Toggle the value
    }
    
    private void closeWithoutSending(ButtonElement button) {
    	 mc.setScreen(null);;
    }
    
    private void deSync(ButtonElement button) {
    	 if (mc.getConnection() != null && mc.player != null) {
             mc.getConnection().send(new ServerboundContainerClosePacket(mc.player.containerMenu.containerId));
         } else {
             LOGGER.warn("Connection null with de-sync");
         }
    }
    
    private void sendDelayedPackets(ButtonElement button) {
    	Minecraft mc = Minecraft.getInstance();
    	Config.DELAY_UI_PACKETS.set(false);
        if (mc.getConnection() != null) {
            Connection connection = mc.getConnection().getConnection();
            
            for (Packet<?> packet : SharedVariables.delayedUIPackets) {
                connection.send(packet);
            }
        } else {
            LOGGER.warn("Minecraft network handler was null.");
        }
        
        SharedVariables.delayedUIPackets.clear();
    }
    
    private void sendDelayedPacketsAndDisconnect(ButtonElement button) {
    	Minecraft mc = Minecraft.getInstance();
    	Config.DELAY_UI_PACKETS.set(false);
        if (mc.getConnection() != null) {
            Connection connection = mc.getConnection().getConnection();
            
            for (Packet<?> packet : SharedVariables.delayedUIPackets) {
                connection.send(packet);
            }

            // Disconnect the client with a message
            connection.disconnect(Component.literal("Disconnecting"));
        } else {
            LOGGER.warn("Minecraft network handler was null.");
        }
        
        SharedVariables.delayedUIPackets.clear();
    }
    
    private void saveGui(ButtonElement button) {
    	SharedVariables.storedScreen = mc.screen;
    }
    
    private void restoreGui(ButtonElement button) {
    	mc.setScreen(SharedVariables.storedScreen);
    }
    
    private void createButtons() {
    	if(titleButton == null)
    		titleButton = new ButtonElement("D3AD D3BUG", Colors.DARK_BLUE, Colors.DARK_BLUE, Colors.DARK_BLUE, Colors.BRIGHT_CYAN, Colors.BRIGHT_CYAN, Colors.BRIGHT_CYAN,  (button)-> closeWithoutSending(button));
        buttons.clear();
        buttons.add(new ButtonElement("Close without packet",  (button)-> closeWithoutSending(button)));
        buttons.add(new ButtonElement("De-sync",  (button)-> deSync(button)));
        buttons.add(new ButtonElement("Send packets [" + Config.SEND_UI_PACKETS.get() + "]",  (button)-> toggleUIPackets(button)));
        buttons.add(new ButtonElement("Delay packets [" + Config.DELAY_UI_PACKETS.get()+ "]",  (button)-> toggleDelayPackets(button)));
        buttons.add(new ButtonElement("Send delayed packets",  (button)-> sendDelayedPackets(button)));
        buttons.add(new ButtonElement("Send and disconnect",  (button)-> sendDelayedPacketsAndDisconnect(button)));
        buttons.add(new ButtonElement("Store screen",  (button)-> saveGui(button)));
        buttons.add(new ButtonElement("Restore screen",  (button)-> restoreGui(button)));
        adjustListButtonPos();
    }
    
    private void adjustListButtonPos() {
    	int lastBottomPos = 0;
    	int displayGapSize = 2;
    	int titleGap = 20;
    	for (ButtonElement button : buttons) {
    		if(lastBottomPos != 0)
    		{
    			button.setY(displayGapSize + lastBottomPos);
    		}
    		else
    		{
    			button.setY(titleButton.getMaxY() + titleGap);
    		}
	        lastBottomPos = button.getMaxY();
	    }
    }

    // You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
    @Mod.EventBusSubscriber(modid = MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientModEvents
    {
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event)
        {
            LOGGER.info("HELLO FROM CLIENT SETUP");
            LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
        }
    }
}
