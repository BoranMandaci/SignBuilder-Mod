package com.boran.signbuilder.fabric;

import com.boran.signbuilder.block.ModBlocks;
import com.boran.signbuilder.block.entity.ModBlockEntities;
import com.boran.signbuilder.client.render.ArchitecturalSignRenderer;
import com.boran.signbuilder.client.render.BlueprintPreviewRenderer;
import com.boran.signbuilder.client.render.GridSignBlockEntityRenderer;
import com.boran.signbuilder.client.render.LetterBlockEntityRenderer;
import com.boran.signbuilder.client.render.ModColorHandlers;
import com.boran.signbuilder.client.render.StorageHighlightRenderer;
import dev.architectury.registry.client.rendering.BlockEntityRendererRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.renderer.RenderType;

public class SignBuilderFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        com.boran.signbuilder.client.ClientModEvents.init();
        ModColorHandlers.register();

        net.minecraft.client.gui.screens.MenuScreens.register(com.boran.signbuilder.menu.ModMenuTypes.SIGN_PRESS_MENU.get(), com.boran.signbuilder.client.screen.SignPressScreen::new);

        BlockEntityRendererRegistry.register(ModBlockEntities.LETTER_BLOCK_ENTITY.get(), LetterBlockEntityRenderer::new);
        BlockEntityRendererRegistry.register(ModBlockEntities.GRID_SIGN_BLOCK_ENTITY.get(), GridSignBlockEntityRenderer::new);
        BlockEntityRendererRegistry.register(ModBlockEntities.FLOOR_GUIDE.get(), com.boran.signbuilder.client.render.FloorGuideRenderer::new);
        BlockEntityRendererRegistry.register(ModBlockEntities.STOREFRONT_SIGN.get(), com.boran.signbuilder.client.render.StorefrontSignRenderer::new);
        BlockEntityRendererRegistry.register(ModBlockEntities.FACILITY_DIRECTORY.get(), com.boran.signbuilder.client.render.FacilityDirectoryRenderer::new);
        BlockEntityRendererRegistry.register(ModBlockEntities.WAYFINDING_MAP.get(), com.boran.signbuilder.client.render.FloorPlanRenderer::new);
        BlockEntityRendererRegistry.register(ModBlockEntities.LCD_SCREEN_BLOCK_ENTITY.get(), com.boran.signbuilder.client.render.LcdScreenBlockEntityRenderer::new);

        for (var blockSupplier : ModBlocks.ALL_SIGN_BLOCKS) {
            BlockRenderLayerMap.INSTANCE.putBlock(blockSupplier.get(), RenderType.cutout());
        }
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.BACKPLATE.get(), RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.GRID_SIGN.get(), RenderType.cutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.LCD_SCREEN.get(), RenderType.cutout());

        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            ArchitecturalSignRenderer.renderWorld(context.world(), context.matrixStack(), context.camera(), context.frustum());
            com.boran.signbuilder.client.render.CoveredFloorGuideRenderer.render(
                    context.world(), context.matrixStack(), context.camera(), context.frustum());
        });
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            BlueprintPreviewRenderer.render(context.matrixStack());
            com.boran.signbuilder.client.render.GridPreviewRenderer.render(context.matrixStack());
            StorageHighlightRenderer.render(context.matrixStack());
        });
    }
}
