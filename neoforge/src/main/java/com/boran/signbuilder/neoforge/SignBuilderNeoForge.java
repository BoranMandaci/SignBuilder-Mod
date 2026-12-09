package com.boran.signbuilder.neoforge;

import com.boran.signbuilder.SignBuilder;
import com.boran.signbuilder.block.entity.ModBlockEntities;
import com.boran.signbuilder.client.render.ArchitecturalSignRenderer;
import com.boran.signbuilder.client.render.BlueprintPreviewRenderer;
import com.boran.signbuilder.client.render.LetterBlockEntityRenderer;
import com.boran.signbuilder.client.render.ModColorHandlers;
import com.boran.signbuilder.client.render.StorageHighlightRenderer;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod("signbuilder")
public class SignBuilderNeoForge {
    public SignBuilderNeoForge(IEventBus modEventBus) {
        com.boran.signbuilder.util.StorageAccess.setPlatformProvider(new NeoForgeStorageProvider());
        SignBuilder.init();

        if (FMLEnvironment.dist == Dist.CLIENT) {
            com.boran.signbuilder.client.ClientModEvents.init();
            modEventBus.addListener(this::onClientSetup);
            modEventBus.addListener(this::registerRenderers);
            modEventBus.addListener(this::registerScreens);
            modEventBus.addListener(this::onModifyBakingResult);
            NeoForge.EVENT_BUS.addListener(this::onRenderLevelStage);
            NeoForge.EVENT_BUS.addListener(this::onMouseScroll);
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
        event.registerBlockEntityRenderer(ModBlockEntities.GRID_SIGN_BLOCK_ENTITY.get(), com.boran.signbuilder.client.render.GridSignBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.LCD_SCREEN_BLOCK_ENTITY.get(), com.boran.signbuilder.client.render.LcdScreenBlockEntityRenderer::new);
    }

    private void registerScreens(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {
        event.register(com.boran.signbuilder.menu.ModMenuTypes.SIGN_PRESS_MENU.get(), com.boran.signbuilder.client.screen.SignPressScreen::new);
    }

    private void onModifyBakingResult(net.neoforged.neoforge.client.event.ModelEvent.ModifyBakingResult event) {
        com.boran.signbuilder.client.render.SignBuilderBakedModel.onModifyBakingResult(event.getModels());
    }

    private void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            ArchitecturalSignRenderer.renderWorld(Minecraft.getInstance().level, event.getPoseStack(),
                    event.getCamera(), event.getFrustum());
            com.boran.signbuilder.client.render.CoveredFloorGuideRenderer.render(Minecraft.getInstance().level,
                    event.getPoseStack(), event.getCamera(), event.getFrustum());
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            BlueprintPreviewRenderer.render(event.getPoseStack());
            com.boran.signbuilder.client.render.GridPreviewRenderer.render(event.getPoseStack());
            StorageHighlightRenderer.render(event.getPoseStack());
        }
    }

    private void onMouseScroll(net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent event) {
        if (com.boran.signbuilder.client.ClientModEvents.onMouseScrolled(event.getScrollDeltaX(), event.getScrollDeltaY())) {
            event.setCanceled(true);
        }
    }
}
