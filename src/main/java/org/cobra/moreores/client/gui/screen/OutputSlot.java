package org.cobra.moreores.client.gui.screen;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

public class OutputSlot extends Slot {
    public OutputSlot(Container container, int slot, int x, int y, Section section) {
        super(container, slot, x, y, section);
    }
}
