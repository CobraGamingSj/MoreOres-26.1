package org.cobra.moreores.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.RecipeBookMenu;
import org.cobra.moreores.client.gui.widget.SkillButtonWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractRecipeBookScreen.class)
public abstract class InventoryScreenMixin<T extends RecipeBookMenu> extends AbstractContainerScreen<T> {
    public InventoryScreenMixin(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void addButtonWidget(CallbackInfo ci) {
        if ((Object) this instanceof InventoryScreen) {
            this.addRenderableWidget(new SkillButtonWidget(leftPos + 154, topPos + 60));
        }
    }
}