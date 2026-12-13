package org.cobra.moreores.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import org.cobra.moreores.client.gui.screen.GemCrystallizerScreen;
import org.cobra.moreores.client.gui.screen.GemPurifierScreen;
import org.cobra.moreores.client.gui.screen.ModMenuType;
import org.cobra.moreores.client.render.block.entity.GemCrystallizerBlockEntityRenderer;
import org.cobra.moreores.client.render.block.entity.GemPurifierBlockEntityRenderer;
import org.cobra.moreores.client.render.item.entity.GemArrowEntityRenderer;
import org.cobra.moreores.client.render.item.model.GemArrowEntityModel;
import org.cobra.moreores.networking.ModS2CNetworkRegistries;
import org.cobra.moreores.world.block.entity.ModBlockEntityType;
import org.cobra.moreores.world.entity.ModEntityType;

public class MoreOresClientModInitializer implements ClientModInitializer {
    
    @Override
    public void onInitializeClient() {

        ModS2CNetworkRegistries.registerClientS2C();
        NotificationClient.initialize();

        MenuScreens.register(ModMenuType.GEM_PURIFIER, GemPurifierScreen::new);
        MenuScreens.register(ModMenuType.GEM_CRYSTALLIZER, GemCrystallizerScreen::new);

        BlockEntityRenderers.register(ModBlockEntityType.GEM_PURIFIER, GemPurifierBlockEntityRenderer::new);
        BlockEntityRenderers.register(ModBlockEntityType.GEM_CRYSTALLIZER, GemCrystallizerBlockEntityRenderer::new);
        ModelLayerRegistry.registerModelLayer(GemArrowEntityModel.ARROW, GemArrowEntityModel::getTexturedModelData);
        EntityRenderers.register(ModEntityType.GEM_ARROW, GemArrowEntityRenderer::new);
    }
}