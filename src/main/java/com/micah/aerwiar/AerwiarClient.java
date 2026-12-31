package com.micah.aerwiar;

import com.micah.aerwiar.entity.ModEntities;
import com.micah.aerwiar.entity.fang.infantry.FangArrow;
import com.micah.aerwiar.entity.fang.infantry.client.FangInfantryRenderer;
import com.micah.aerwiar.entity.fang.squadronleader.client.FangRenderer;
import com.micah.aerwiar.entity.fang.client.SpearRenderer;
import com.micah.aerwiar.entity.rockroach.client.RockroachRenderer;
import com.micah.aerwiar.entity.ponkfin.client.PonkfinRenderer;
import com.micah.aerwiar.entity.armadiller.client.ArmadillerRenderer;
import com.micah.aerwiar.entity.waxter.client.WaxterRenderer;
import com.micah.aerwiar.entity.chorkney.client.ChorkneyRenderer;
import com.micah.aerwiar.entity.chorkney.client.ChorkneyInput;
import net.neoforged.neoforge.common.NeoForge;
import com.micah.aerwiar.entity.thwap.client.ThwapRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import com.micah.aerwiar.entity.toothycow.client.ToothyCowRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = Aerwiar.MODID, dist = Dist.CLIENT)
// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = Aerwiar.MODID, value = Dist.CLIENT)
public class AerwiarClient {
    public AerwiarClient(ModContainer container) {
        // Allows NeoForge to create a config screen for this mod's configs.
        // The config screen is accessed by going to the Mods screen > clicking on your mod > clicking on config.
        // Do not forget to add translations for your config options to the en_us.json file.
        NeoForge.EVENT_BUS.addListener(ChorkneyInput::update);
        NeoForge.EVENT_BUS.addListener(ChorkneyInput::renderBoost);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.FANG.get(), FangInfantryRenderer::new);
        event.registerEntityRenderer(ModEntities.FANG_SQUADRON_LEADER.get(), FangRenderer::new);
        event.registerEntityRenderer(ModEntities.FANG_ARROW.get(), context -> new ArrowRenderer<FangArrow>(context) {
            @Override public ResourceLocation getTextureLocation(FangArrow arrow) {
                return ResourceLocation.withDefaultNamespace("textures/entity/projectiles/arrow.png");
            }
        });
        event.registerEntityRenderer(ModEntities.FANG_SPEAR.get(), SpearRenderer::new);
        event.registerEntityRenderer(ModEntities.TOOTHY_COW.get(), ToothyCowRenderer::new);
        event.registerEntityRenderer(ModEntities.GARGON_ROCKROACH.get(), RockroachRenderer::new);
        event.registerEntityRenderer(ModEntities.PONKFIN.get(), PonkfinRenderer::new);
        event.registerEntityRenderer(ModEntities.ARMADILLER.get(), ArmadillerRenderer::new);
        event.registerEntityRenderer(ModEntities.WAXTER.get(), WaxterRenderer::new);
        event.registerEntityRenderer(ModEntities.CHORKNEY.get(), ChorkneyRenderer::new);
        event.registerEntityRenderer(ModEntities.GARDEN_THWAP.get(), ThwapRenderer::new);
        event.registerEntityRenderer(ModEntities.THROWN_TOTATO.get(), ThrownItemRenderer::new);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        // Some client setup code
        Aerwiar.LOGGER.info("HELLO FROM CLIENT SETUP");
        Aerwiar.LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
    }
}
