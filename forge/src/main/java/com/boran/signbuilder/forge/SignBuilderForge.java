package com.boran.signbuilder.forge;



import com.boran.signbuilder.SignBuilder;

import com.boran.signbuilder.block.entity.ModBlockEntities;

import com.boran.signbuilder.client.render.BlueprintPreviewRenderer;

import com.boran.signbuilder.client.render.GridPreviewRenderer;
import com.boran.signbuilder.client.render.StorageHighlightRenderer;

import com.boran.signbuilder.client.render.GridSignBlockEntityRenderer;

import com.boran.signbuilder.client.render.LetterBlockEntityRenderer;

import com.boran.signbuilder.client.render.ModColorHandlers;

import com.boran.signbuilder.client.render.SignBuilderBakedModel;

import net.minecraftforge.client.event.ModelEvent;

import dev.architectury.platform.forge.EventBuses;

import net.minecraftforge.api.distmarker.Dist;

import net.minecraftforge.client.event.EntityRenderersEvent;

import net.minecraftforge.client.event.RenderLevelStageEvent;

import net.minecraftforge.common.MinecraftForge;

import net.minecraftforge.eventbus.api.IEventBus;

import net.minecraftforge.fml.DistExecutor;

import net.minecraftforge.fml.common.Mod;

import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;



@Mod("signbuilder")

public class SignBuilderForge {

    public SignBuilderForge() {

        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        EventBuses.registerModEventBus("signbuilder", modEventBus);

        ForgeStorageProvider.register();

        SignBuilder.init();



        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {

            modEventBus.addListener(this::onClientSetup);

            modEventBus.addListener(this::registerRenderers);
            modEventBus.addListener(this::registerSignSprites);

            modEventBus.addListener(this::onModifyBakingResult);

            MinecraftForge.EVENT_BUS.addListener(this::onRenderLevelStage);
            MinecraftForge.EVENT_BUS.addListener(this::onMouseScroll);

        });

    }



    private void registerSignSprites(net.minecraftforge.client.event.TextureStitchEvent.Pre event) {
        if (event.getAtlas().location().equals(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS)) {
            com.boran.signbuilder.client.render.ArchitecturalSignRenderer.registerSprites(event::addSprite);
        }
    }

    private void onClientSetup(FMLClientSetupEvent event) {

        event.enqueueWork(ModColorHandlers::register);

    }



    private void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.FLOOR_GUIDE.get(), com.boran.signbuilder.client.render.FloorGuideRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STOREFRONT_SIGN.get(), com.boran.signbuilder.client.render.StorefrontSignRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.FACILITY_DIRECTORY.get(), com.boran.signbuilder.client.render.FacilityDirectoryRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.WAYFINDING_MAP.get(), com.boran.signbuilder.client.render.FloorPlanRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.LETTER_BLOCK_ENTITY.get(), LetterBlockEntityRenderer::new);

        event.registerBlockEntityRenderer(ModBlockEntities.GRID_SIGN_BLOCK_ENTITY.get(), GridSignBlockEntityRenderer::new);

        event.registerBlockEntityRenderer(ModBlockEntities.LCD_SCREEN_BLOCK_ENTITY.get(), com.boran.signbuilder.client.render.LcdScreenBlockEntityRenderer::new);

    }



    private void onModifyBakingResult(ModelEvent.BakingCompleted event) {

        SignBuilderBakedModel.onModifyBakingResult(event.getModels(), event.getModelBakery());

    }



    private void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            com.boran.signbuilder.client.render.ArchitecturalSignRenderer.renderWorld(level, event.getPoseStack(), event.getCamera(), event.getFrustum());
            com.boran.signbuilder.client.render.CoveredFloorGuideRenderer.render(level, event.getPoseStack(), event.getCamera(), event.getFrustum());
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            BlueprintPreviewRenderer.render(event.getPoseStack());
            GridPreviewRenderer.render(event.getPoseStack());
            StorageHighlightRenderer.render(event.getPoseStack());
        }
    }

    private void onMouseScroll(net.minecraftforge.client.event.InputEvent.MouseScrollingEvent event) {
        if (com.boran.signbuilder.client.ClientModEvents.onMouseScrolled(0.0, event.getScrollDelta())) {
            event.setCanceled(true);
        }
    }

}
