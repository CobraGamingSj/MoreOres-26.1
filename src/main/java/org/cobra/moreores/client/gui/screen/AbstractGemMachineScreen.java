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

    private static final Identifier EMPTY_INGOT_TEXTURE = MoreOresModInitializer.id("container/slot/empty_ingot");
    private static final Identifier EMPTY_BLOCK_TEXTURE = MoreOresModInitializer.id("container/slot/empty_block");
    private static final Identifier ENERGY_INGOT_FADED_TEXTURE = MoreOresModInitializer.id("container/slot/energy_ingot_faded");
    private static final Identifier ENERGY_BLOCK_FADED_TEXTURE = MoreOresModInitializer.id("container/slot/energy_block_faded");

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

    @Override
    protected void updateSlotWidgets() {
        List<SlotWidget> widgets = new ArrayList<>();
        for (Slot slot : this.menu.slots) {
            boolean output = slot instanceof OutputSlot;
            SlotWidget widget = new SlotWidget(slot, this.minecraft, this.imageWidth, this.leftPos, this.topPos, SlotWidget.defaultTooltip(this.minecraft)) {
                @Override
                protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
                    if(!output) {
                        super.extractWidgetRenderState(graphics);
                        return;
                    }
                    if (slot.isActive()) {
                        int itemX = getX() - 3;
                        int itemY = getY() - 3;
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
                        graphics.pose().pushMatrix();
                        graphics.pose().translate(itemX + 7, itemY + 7);
                        graphics.pose().scale(1.5f, 1.5f);
                        if (slot.isFake()) {
                            graphics.fakeItem(itemStackToRender, 0, 0, seed);
                        } else {
                            graphics.item(itemStackToRender, 0, 0, seed);
                        }
                        graphics.itemDecorations(font, itemStackToRender, 0, 0, overrideItemCount);
                        graphics.pose().popMatrix();
                        this.extractSlotHighlight(graphics, SLOT_HIGHLIGHT_FRONT_SPRITE_);
                    }
                }

                @Override
                protected void extractSlotHighlight(final GuiGraphicsExtractor graphics, final Identifier highlightSprite) {
                    boolean keyboardFocused = this.isFocused() && this.minecraft.getLastInputType().isKeyboard();
                    if(output) {
                        if (keyboardFocused || (this.isHovered() && slot.isHighlightable())) {
                            graphics.blitSprite(GuiPipeline.TEXTURED, highlightSprite, getX(), getY(), 32, 32);
                        }
                        return;
                    }
                    super.extractSlotHighlight(graphics, highlightSprite);
                }
            };

            if(output) {
                widget.setSize(28, 28);
                widget.setX(slot.x + this.leftPos - 4);
                widget.setY(slot.y + this.topPos - 4);
            }

            widgets.add(widget);
        }

        this.setSlotWidgets(widgets);
    }

    public boolean isHovering(Slot slot, double xm, double ym) {
        if(slot instanceof OutputSlot) {
            return this.isHovering(slot.x, slot.y, 24, 24, xm, ym);
        }
        return super.isHovering(slot.x, slot.y, 16, 16, xm, ym);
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
    }

    protected List<Identifier> getEnergyIngotSlotTexture() {
        return List.of(EMPTY_INGOT_TEXTURE, ENERGY_INGOT_FADED_TEXTURE, EMPTY_BLOCK_TEXTURE, ENERGY_BLOCK_FADED_TEXTURE);
    }

    public void setPreviewResultStack(ItemStack previewResultStack) {
        this.previewResultStack = previewResultStack;
    }
}