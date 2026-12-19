package com.noahazrz.drawanddub;

import com.noahazrz.drawanddub.config.DrawAndDubConfig;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DrawAndDubMod implements ModInitializer {
	public static final String MOD_ID = "draw_and_dub";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	private static DrawAndDubConfig config;

	@Override
	public void onInitialize() {
		config = DrawAndDubConfig.load();
		com.noahazrz.drawanddub.command.DrawAndDubCommands.register();
		LOGGER.info("Draw & Dub initialized. Every texture and sound is guilty until proven drawn.");
	}

	public static DrawAndDubConfig config() {
		if (config == null) {
			config = DrawAndDubConfig.load();
		}
		return config;
	}

	public static void reloadConfig() {
		config = DrawAndDubConfig.load();
	}
}
