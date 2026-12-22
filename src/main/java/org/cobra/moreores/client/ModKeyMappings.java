package org.cobra.moreores.client;//package org.cobra.moreores.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

public class ModKeyMappings {

    public static final KeyMapping SKILL_TREE_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.talents", InputConstants.KEY_M, KeyMapping.Category.GAMEPLAY));

    public static void register() {

    }
}