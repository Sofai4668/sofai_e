package net._sofai.e;

import net._sofai.e.block.ModBlocks;
import net._sofai.e.gui.ModMenuTypes;
import net._sofai.e.recipe.ModRecipes;
import net._sofai.e.stat.ModStats;
import net.fabricmc.api.ModInitializer;

import net.minecraft.resources.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SofaiSEquipment implements ModInitializer {
	public static final String MOD_ID = "sofai_e";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModBlocks.registerModBlocks();
		ModRecipes.registerModRecipes();
		ModStats.registerStats();
		ModMenuTypes.registerMenuTypes();
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
