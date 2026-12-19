package com.noahazrz.drawanddub.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.noahazrz.drawanddub.DrawAndDubMod;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class DrawAndDubConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("draw_and_dub.json");

	public int textureSize = 16; // 16, 32, 64
	public boolean hideReference = false;
	public float similarityThreshold = 0.30f; // 0..1
	public boolean skipSimilarityCheck = false;
	public String micDevice = ""; // empty = system default
	public boolean lockBlocks = true;
	public boolean lockItems = true;
	public boolean lockMobs = true;
	public boolean lockMobSounds = true;
	public boolean lockBlockSounds = true;
	public boolean lockItemUiSounds = true;

	public static DrawAndDubConfig load() {
		if (Files.exists(PATH)) {
			try {
				DrawAndDubConfig cfg = GSON.fromJson(Files.readString(PATH), DrawAndDubConfig.class);
				if (cfg == null) cfg = new DrawAndDubConfig();
				cfg.sanitize();
				return cfg;
			} catch (Exception e) {
				DrawAndDubMod.LOGGER.warn("Failed to load config, using defaults: {}", e.toString());
			}
		}
		DrawAndDubConfig cfg = new DrawAndDubConfig();
		cfg.save();
		return cfg;
	}

	public void save() {
		try {
			Files.createDirectories(PATH.getParent());
			Files.writeString(PATH, GSON.toJson(this));
		} catch (IOException e) {
			DrawAndDubMod.LOGGER.warn("Failed to save config: {}", e.toString());
		}
	}

	public void sanitize() {
		if (textureSize != 16 && textureSize != 32 && textureSize != 64) textureSize = 16;
		if (similarityThreshold < 0) similarityThreshold = 0;
		if (similarityThreshold > 1) similarityThreshold = 1;
		if (micDevice == null) micDevice = "";
	}
}
