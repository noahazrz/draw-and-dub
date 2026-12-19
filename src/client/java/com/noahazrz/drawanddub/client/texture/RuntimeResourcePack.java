package com.noahazrz.drawanddub.client.texture;

import com.noahazrz.drawanddub.DrawAndDubMod;
import com.noahazrz.drawanddub.util.Sanitize;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Writes player-created textures into a per-world on-disk folder that can also be
 * exported as a resource pack. For the v0.1 implementation we save PNGs and reload
 * resources; a full dynamic pack provider can be layered later.
 */
public final class RuntimeResourcePack {
	private RuntimeResourcePack() {}

	private static Path worldDir;

	public static void init(Path world) {
		worldDir = world;
		try {
			Files.createDirectories(texturesRoot());
		} catch (IOException e) {
			DrawAndDubMod.LOGGER.warn("Failed to create texture dir: {}", e.toString());
		}
	}

	public static Path texturesRoot() {
		return worldDir.resolve("draw_and_dub").resolve("textures");
	}

	public static Path soundsRoot() {
		return worldDir.resolve("draw_and_dub").resolve("sounds");
	}

	public static Path textureFile(String textureId) {
		// textureId: namespace:textures/block/stone.png
		return texturesRoot().resolve(Sanitize.fileName(textureId) + ".png");
	}

	public static void saveTexture(String textureId, int size, int[] argbPixels) {
		try {
			Path file = textureFile(textureId);
			Files.createDirectories(file.getParent());
			BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
			img.setRGB(0, 0, size, size, argbPixels, 0, size);
			ImageIO.write(img, "PNG", file.toFile());
		} catch (Exception e) {
			DrawAndDubMod.LOGGER.error("Failed to save texture {}: {}", textureId, e.toString());
		}
	}

	public static int[] loadTexture(String textureId, int size) {
		try {
			Path file = textureFile(textureId);
			if (!Files.exists(file)) return null;
			BufferedImage img = ImageIO.read(file.toFile());
			if (img == null) return null;
			BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
			var g = scaled.createGraphics();
			g.drawImage(img, 0, 0, size, size, null);
			g.dispose();
			int[] out = new int[size * size];
			scaled.getRGB(0, 0, size, size, out, 0, size);
			return out;
		} catch (Exception e) {
			DrawAndDubMod.LOGGER.warn("Failed to load texture {}: {}", textureId, e.toString());
			return null;
		}
	}
}
