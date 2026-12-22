package org.cobra.moreores.util;//package org.cobra.moreores.util;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;

public record Skill(Identifier skillId, Component descriptionId, @Nullable Identifier prerequisiteId, Item requiredGem, SkillEffect skillEffect, long skillValidityMs) {
}