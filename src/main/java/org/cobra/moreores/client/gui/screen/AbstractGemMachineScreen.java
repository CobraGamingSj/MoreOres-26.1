package org.cobra.moreores.client.gui.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.CommonColors;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.cobra.moreores.MoreOresModInitializer;
import org.cobra.moreores.client.gui.widget.MachineButton;
import org.cobra.moreores.networking.block.data.MachineStatusDataPayload;
import org.cobra.moreores.world.block.entity.gem.machine.AbstractGemMachineBlockEntity;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.List;

public abstract class AbstractGemMachineScreen<T extends AbstractGemMachineBlockEntity<?>, Menu extends AbstractGemMachineMenu<T>> extends AbstractContainerScreen<Menu> {
    private static final int TEXTURE_WIDTH = 256;
    private static final int TEXTURE_HEIGHT = 256;

    ItemStack previewResultStack = ItemStack.EMPTY;

    protected final Identifier SLOT_HIGHLIGHT_BACK_SPRITE_ = MoreOresModInitializer.id("container/slot_highlight_back");
    protected final Identifier SLOT_HIGHLIGHT_FRONT_SPRITE_ = MoreOresModInitializer.id("container/slot_highlight_front");

    private static final Identifier REI_HELP = MoreOresModInitializer.id("container/rei");

    public AbstractGemMachineScreen(Menu menu, Inventory inventory, Component title, int imageWidth, int imageHeight) {
        super(menu, inventory, title, imageWidth, imageHeight);
    }

    @Override
    protected void init() {
        super.init();
        titleLabelY = 1000;
        inventoryLabelY = 1000;
        
        Button start = this.addButton("gui.button.gp.start", 0, this.leftPos + getStartButtonPosX(), topPos + getStartButtonPosY(), getStartButtonTexture(), menu instanceof GemPurifierMenu ? Component.literal("Start Purification") : Component.literal("Start Crystallization"));
        Button pause = this.addButton("gui.button.gp.pause", 1, leftPos + getPauseButtonPosX(), topPos + getPauseButtonPosY(), getPauseButtonTexture(), menu instanceof GemPurifierMenu ? Component.literal("Pause Purification") : Component.literal("Pause Crystallization"));
        Button resume = this.addButton("gui.button.gp.resume", 2, this.leftPos + getResumeButtonPosX(), this.topPos + getResumeButtonPosY(), getResumeButtonTexture(), menu instanceof GemPurifierMenu ? Component.literal("Resume Purification") : Component.literal("Resume Crystallization"));
        Button stop = this.addButton("gui.button.gp.stop", 3, leftPos + getStopButtonPosX(), topPos + getStopButtonPosY(), getStopButtonTexture(), menu instanceof GemPurifierMenu ? Component.literal("Stop Purification") : Component.literal("Stop Crystallization"));

        start.setVisible(true);
        pause.setVisible(true);
        resume.setVisible(true);
        stop.setVisible(true);
    }

    protected Button addButton(String translation, int buttonIndex, int x, int y, Identifier texture, Component tooltip) {
        Button button = new MachineButton(x, y, Component.translatable(translation), texture, buttonIndex, menu.getBlockPos());
        button.setTooltip(Tooltip.create(tooltip));
        return this.addRenderableWidget(button);
    }

    protected abstract Identifier getBackgroundTexture();
    protected abstract Identifier getStartButtonTexture();
    protected abstract Identifier getPauseButtonTexture();
    protected abstract Identifier getResumeButtonTexture();
    protected abstract Identifier getStopButtonTexture();

    protected abstract int getStartButtonPosX();
    protected abstract int getStartButtonPosY();

    protected abstract int getPauseButtonPosX();
    protected abstract int getPauseButtonPosY();

    protected abstract int getResumeButtonPosX();
    protected abstract int getResumeButtonPosY();

    protected abstract int getStopButtonPosX();
    protected abstract int getStopButtonPosY();

    @Override
    public boolean keyPressed(KeyEvent input) {
        if(input.input() == InputConstants.KEY_S) {
            sendPolishControlPacket("start");
            return true;
        }
        if(input.input() == InputConstants.KEY_P) {
            sendPolishControlPacket("pause");
            return true;
        }
        if(input.input() == InputConstants.KEY_R) {
            sendPolishControlPacket("resume");
            return true;
        }
        if(input.input() == InputConstants.KEY_SLASH) {
            sendPolishControlPacket("stop");
            return true;
        }
        return super.keyPressed(input);
    }

    private void sendPolishControlPacket(String action) {
        ClientPlayNetworking.send(new MachineStatusDataPayload(menu.getBlockPos(), action));
    }

    protected abstract void extractEnergyStorage(GuiGraphicsExtractor extractor, int leftPos, int topPos);
    protected abstract void extractProgressArrow(GuiGraphicsExtractor extractor, int leftPos, int topPos);
    protected abstract void extractRedstoneStorage(GuiGraphicsExtractor extractor, int leftPos, int topPos);

    private Slot getOutputSlot() {
        if (this.menu instanceof GemPurifierMenu) {
            return this.menu.getSlot(1);
        }

        if (this.menu instanceof GemCrystallizerMenu) {
            return this.menu.getSlot(2);
        }

        return null;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor extractor) {
        int i = this.leftPos;
        int j = this.topPos;

        extractor.blit(GuiPipeline.TEXTURED, getBackgroundTexture(), i, j, 0f, 0f, this.imageWidth, this.imageHeight, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        extractEnergyStorage(extractor, i, j);
        extractProgressArrow(extractor,i, j);
        extractRedstoneStorage(extractor, i, j);

        ItemStack resultStack = this.previewResultStack;
        Slot outputSlot = getOutputSlot();

        if(outputSlot != null && outputSlot.getItem().isEmpty()) {
            int x = this.leftPos + outputSlot.x;
            int y = this.topPos + outputSlot.y;

            Matrix3x2fStack matrixStack = extractor.pose();
            matrixStack.pushMatrix();
            matrixStack.translate(x, y);
            matrixStack.scale(1.5f, 1.5f);
            extractor.fakeItem(resultStack, 0, 0);
            matrixStack.popMatrix();

            if (isHovering(outputSlot, extractor.mouseX(), extractor.mouseY())) {
                extractor.setTooltipForNextFrame(this.font, Component.literal("Result: " + resultStack.getItemName().getString()), extractor.mouseX(), extractor.mouseY());
            }
        }

        extractor.blitSprite(GuiPipeline.TEXTURED, REI_HELP, i - 30, j, 25, 20);
    }

    private boolean isOutputSlot(Slot slot) {
        return (this.menu instanceof GemPurifierMenu && slot.index == 1) || (this.menu instanceof GemCrystallizerMenu && slot.index == 2);
    }

    @Override
    protected void updateSlotWidgets() {
        List<SlotWidget> widgets = new ArrayList<>();
        for (Slot slot : this.menu.slots) {
            widgets.add(new SlotWidget(slot, this.minecraft, this.imageWidth, this.leftPos, this.topPos, SlotWidget.defaultTooltip(this.minecraft)) {
                @Override
                protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
                    if(menu instanceof AbstractGemMachineMenu<?> && slot instanceof OutputSlot) {
                        if (slot.isActive()) {
                            int itemX = slot.x + 2;
                            int itemY = slot.y + 2;
                            this.extractSlotHighlight(graphics, SLOT_HIGHLIGHT_BACK_SPRITE_);
                            ItemStack itemStackToRender = overrideItemStack != null ? overrideItemStack : slot.getItem();
                            if (itemStackToRender.isEmpty()) {
                                Identifier icon = slot.getNoItemIcon();
                                if (icon != null) {
                                    graphics.blitSprite(GuiPipeline.TEXTURED, icon, itemX, itemY, 24, 24);
                                    this.extractSlotHighlight(graphics, SLOT_HIGHLIGHT_FRONT_SPRITE_);
                                    return;
                                }
                            }

                            if (overrideItemStack != null) {
                                graphics.fill(itemX, itemY, itemX + 24, itemY + 24, -2130706433);
                            }

                            int seed = slot.x + slot.y * containerWidth;
                            if (slot.isFake()) {
                                graphics.fakeItem(itemStackToRender, itemX, itemY, seed);
                            } else {
                                graphics.item(itemStackToRender, itemX, itemY, seed);
                            }

                            graphics.itemDecorations(font, itemStackToRender, itemX, itemY, overrideItemCount);
                            this.extractSlotHighlight(graphics, SLOT_HIGHLIGHT_FRONT_SPRITE_);
                        }
                        return;
                    }
                    super.extractWidgetRenderState(graphics);
                }

                @Override
                protected void extractSlotHighlight(final GuiGraphicsExtractor graphics, final Identifier highlightSprite) {
                    boolean keyboardFocused = this.isFocused() && this.minecraft.getLastInputType().isKeyboard();
                    if (keyboardFocused || this.isHovered() && slot.isHighlightable() && menu instanceof AbstractGemMachineMenu<?> && slot instanceof OutputSlot) {
                        graphics.blitSprite(GuiPipeline.TEXTURED, highlightSprite, slot.x - 4, slot.y - 4, 32, 32);
                        return;
                    }
                    super.extractSlotHighlight(graphics, highlightSprite);
                }
            });
        }

        super.updateSlotWidgets();
    }

    public boolean isHovering(Slot slot, int xm, int ym) {
        if(slot instanceof OutputSlot) {
            return this.isHovering(slot.x, slot.y, 32, 32, xm, ym);
        }
        return super.isHovering(slot.x, slot.y, 24, 24, xm, ym);
    }

//    protected boolean isHovering(int x, int y, int width, int height, double mouseX, double mouseY) {
//        Slot slot = getHoveredSlot().slot();
//        if(getHoveredSlot() == null && isOutputSlot(getHoveredSlot().slot())) {
//            return this.isHovering(slot.x, slot.y, 24, 24, mouseX, mouseY);
//        }
//        return super.isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY);
//    }

//    @Override
    protected void extractSlot(GuiGraphicsExtractor graphics, Slot slot) {
        if(isOutputSlot(slot)) {
            graphics.pose().pushMatrix();

            int x = menu instanceof GemPurifierMenu ? slot.x + 127 : slot.x + 135;
            int y = menu instanceof GemPurifierMenu ? slot.y + 26 : slot.y + 27;

            graphics.pose().translate(x, y);
            graphics.pose().scale(1.5f, 1.5f);

            if(!slot.getItem().isEmpty()) {
                graphics.item(slot.getItem(), 0, 0);
                int countX = menu instanceof GemPurifierMenu ? slot.x - 75 : slot.x - 64;
                int countY = menu instanceof GemPurifierMenu ? slot.y - 61 : slot.y - 72;
                graphics.itemCount(this.font, slot.getItem(), countX, countY, null);
            }

            graphics.pose().popMatrix();
//            return;
        }
//        super.extractSlot(graphics, slot);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor extractor) {
        super.extractLabels(extractor);
        String name = this.menu.blockEntity.getDisplayName().getString();
        int leftPos = 8;
        int topPos = 8;
        extractor.text(this.font, name, leftPos, topPos, CommonColors.DARK_GRAY, false);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor extractor) {
        extractBackground(extractor);
        super.extractContents(extractor);
//        extractTooltip(extractor);
        extractSlot(extractor, getOutputSlot());
    }

    public void setPreviewResultStack(ItemStack previewResultStack) {
        this.previewResultStack = previewResultStack;
    }
}