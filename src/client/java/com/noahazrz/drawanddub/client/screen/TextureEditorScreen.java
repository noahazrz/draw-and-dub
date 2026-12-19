package com.noahazrz.drawanddub.client.screen;

import com.noahazrz.drawanddub.DrawAndDubMod;
import com.noahazrz.drawanddub.client.ClientActions;
import com.noahazrz.drawanddub.client.DrawAndDubClient;
import com.noahazrz.drawanddub.client.editor.PixelCanvas;
import com.noahazrz.drawanddub.client.texture.RuntimeResourcePack;
import com.noahazrz.drawanddub.lock.LockKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

public class TextureEditorScreen extends Screen {
	private enum Tool { PENCIL, ERASER, FILL, LINE, PICKER }

	private final Screen parent;
	private final LockKey key;
	private final String displayId;
	private final PixelCanvas canvas;
	private Tool tool = Tool.PENCIL;
	private int color = 0xFFFFFFFF;
	private boolean showReference = true;
	private int lineStartX = -1, lineStartY = -1;
	private float hue = 0f, sat = 1f, val = 1f;
	private int[] refPixels;
	private int refW, refH;
	private String refNote = "";
	private String lastInput = "(no clicks yet)";

	public TextureEditorScreen(Screen parent, LockKey key, String displayId) {
		super(Component.translatable("screen.draw_and_dub.texture_editor"));
		this.parent = parent;
		this.key = key;
		this.displayId = displayId;
		int size = DrawAndDubMod.config().textureSize;
		this.canvas = new PixelCanvas(size);
		int[] existing = RuntimeResourcePack.loadTexture(key.id(), size);
		if (existing != null) {
			System.arraycopy(existing, 0, canvas.pixels(), 0, Math.min(existing.length, canvas.pixels().length));
		}
		this.showReference = !DrawAndDubMod.config().hideReference;
		loadReference();
	}

	/** Loads the real vanilla texture (first frame if animated) from the resource manager for the reference panel. */
	private void loadReference() {
		refPixels = null;
		try {
			String id = key.id(); // e.g. minecraft:textures/block/short_grass.png
			int c = id.indexOf(':');
			String ns = c < 0 ? "minecraft" : id.substring(0, c);
			String path = c < 0 ? id : id.substring(c + 1);
			List<String> candidates = new ArrayList<>();
			candidates.add(path);
			String base = path.endsWith(".png") ? path.substring(0, path.length() - 4) : path;
			for (String suffix : new String[]{"_top", "_side", "_front", "_0"}) candidates.add(base + suffix + ".png");
			if (path.contains("/block/")) candidates.add(path.replace("/block/", "/item/"));
			if (path.contains("/item/")) candidates.add(path.replace("/item/", "/block/"));
			var rm = Minecraft.getInstance().getResourceManager();
			for (String cand : candidates) {
				var opt = rm.getResource(Identifier.fromNamespaceAndPath(ns, cand));
				if (opt.isEmpty()) continue;
				BufferedImage img;
				try (var in = opt.get().open()) {
					img = ImageIO.read(in);
				}
				if (img == null) continue;
				int w = img.getWidth();
				int h = img.getHeight();
				if (h > w && h % w == 0) h = w; // animated strip: show the first frame only
				refW = w;
				refH = h;
				refPixels = img.getRGB(0, 0, w, h, null, 0, w);
				refNote = "";
				return;
			}
			refNote = "No vanilla texture found for this entry";
		} catch (Throwable t) {
			refNote = "Reference unavailable";
			DrawAndDubMod.LOGGER.warn("Failed to load reference texture for {}: {}", key.id(), t.toString());
		}
	}

	@Override
	protected void init() {
		int y = 20;
		int x = this.width - 110;
		addRenderableWidget(Button.builder(Component.literal("Pencil"), b -> tool = Tool.PENCIL).bounds(x, y, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Eraser"), b -> tool = Tool.ERASER).bounds(x, y += 24, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Fill"), b -> tool = Tool.FILL).bounds(x, y += 24, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Line"), b -> { tool = Tool.LINE; lineStartX = -1; }).bounds(x, y += 24, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Picker"), b -> tool = Tool.PICKER).bounds(x, y += 24, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Undo"), b -> canvas.undo()).bounds(x, y += 24, 48, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Redo"), b -> canvas.redo()).bounds(x + 52, y, 48, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Clear"), b -> canvas.clear()).bounds(x, y += 24, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Ref: " + (showReference ? "ON" : "OFF")), b -> {
			showReference = !showReference;
			b.setMessage(Component.literal("Ref: " + (showReference ? "ON" : "OFF")));
		}).bounds(x, y += 24, 100, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> saveAndClose()).bounds(x, y += 30, 100, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(x, y += 24, 100, 20).build());
	}

	private void saveAndClose() {
		RuntimeResourcePack.init(DrawAndDubClient.getWorldDir());
		RuntimeResourcePack.saveTexture(key.id(), canvas.size(), canvas.pixels());
		DrawAndDubClient.getLockManager().unlock(key);
		// Reload resources to apply texture changes; safe to call on client thread.
		Minecraft.getInstance().reloadResourcePacks();
		closeScreen();
	}

	private void closeScreen() {
		Minecraft.getInstance().setScreenAndShow(parent);
	}

	/** Cancel / Esc: discard the drawing (nothing is saved or unlocked) and don't reopen right away. */
	@Override
	public void onClose() {
		ClientActions.markCancelled(key);
		closeScreen();
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		double mouseX = event.x();
		double mouseY = event.y();
		lastInput = String.format("click %.0f,%.0f button %d", mouseX, mouseY, event.button());
		if (event.button() == 0) {
			if (handleCanvasClick(mouseX, mouseY)) return true;
			if (handlePaletteClick(mouseX, mouseY)) return true;
			if (handleHueBarClick(mouseX, mouseY)) return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		double mouseX = event.x();
		double mouseY = event.y();
		if (event.button() == 0 && (tool == Tool.PENCIL || tool == Tool.ERASER)) {
			if (handleCanvasClick(mouseX, mouseY)) return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	private boolean handleCanvasClick(double mouseX, double mouseY) {
		int grid = gridSize();
		int ox = canvasLeft();
		int oy = canvasTop();
		if (mouseX < ox || mouseY < oy || mouseX >= ox + grid * canvas.size() || mouseY >= oy + grid * canvas.size()) return false;
		int px = (int) ((mouseX - ox) / grid);
		int py = (int) ((mouseY - oy) / grid);
		applyTool(px, py);
		lastInput = String.format("cell %d,%d %s -> %08X", px, py, tool.name(), canvas.get(px, py));
		return true;
	}

	private void applyTool(int px, int py) {
		switch (tool) {
			case PENCIL -> { canvas.snapshot(); canvas.set(px, py, color); }
			case ERASER -> { canvas.snapshot(); canvas.set(px, py, 0x00000000); }
			case FILL -> canvas.fill(px, py, color);
			case PICKER -> {
				int c = canvas.get(px, py);
				if ((c >>> 24) != 0) {
					color = c;
					float[] hsv = Color.RGBtoHSB((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF, null);
					hue = hsv[0]; sat = hsv[1]; val = hsv[2];
				}
			}
			case LINE -> {
				if (lineStartX < 0) { lineStartX = px; lineStartY = py; }
				else { canvas.drawLine(lineStartX, lineStartY, px, py, color); lineStartX = -1; lineStartY = -1; }
			}
		}
	}

	private boolean handlePaletteClick(double mouseX, double mouseY) {
		int px = 20;
		int py = this.height - 40;
		int[] palette = palette();
		for (int i = 0; i < palette.length; i++) {
			int x = px + i * 12;
			if (mouseX >= x && mouseX < x + 10 && mouseY >= py && mouseY < py + 10) {
				color = palette[i];
				lastInput = String.format("color #%06X", color & 0xFFFFFF);
				float[] hsv = Color.RGBtoHSB((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, null);
				hue = hsv[0]; sat = hsv[1]; val = hsv[2];
				return true;
			}
		}
		return false;
	}

	private boolean handleHueBarClick(double mouseX, double mouseY) {
		int bx = HUE_X;
		int by = hueY();
		int bw = HUE_W;
		int bh = 10;
		if (mouseX >= bx && mouseX < bx + bw && mouseY >= by && mouseY < by + bh) {
			hue = (float) ((mouseX - bx) / (double) bw);
			color = Color.HSBtoRGB(hue, sat, val) | 0xFF000000;
			lastInput = String.format("color #%06X", color & 0xFFFFFF);
			return true;
		}
		return false;
	}

	/** Source-over compositing of ARGB {@code src} on opaque {@code dst}; result is opaque. */
	private static int over(int dst, int src) {
		int a = (src >>> 24) & 0xFF;
		if (a == 0) return dst | 0xFF000000;
		if (a == 255) return src | 0xFF000000;
		int r = (((src >> 16) & 0xFF) * a + ((dst >> 16) & 0xFF) * (255 - a)) / 255;
		int g = (((src >> 8) & 0xFF) * a + ((dst >> 8) & 0xFF) * (255 - a)) / 255;
		int b = ((src & 0xFF) * a + (dst & 0xFF) * (255 - a)) / 255;
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	private int[] palette() {
		return new int[]{
				0xFF000000, 0xFFFFFFFF, 0xFF808080, 0xFFC0C0C0,
				0xFFFF0000, 0xFFFF8000, 0xFFFFFF00, 0xFF00FF00,
				0xFF00FFFF, 0xFF0000FF, 0xFF8000FF, 0xFFFF00FF,
				0xFF8B4513, 0xFFFFC0CB, 0xFF006400, 0xFF4B3621
		};
	}

	private static final int HUE_X = 20;
	private static final int HUE_W = 120;

	private int hueY() { return this.height - 66; }

	private int canvasLeft() { return 30; }
	private int canvasTop() { return 40; }
	private int gridSize() {
		int maxW = this.width - 180;
		int maxH = this.height - 120;
		return Math.max(4, Math.min(maxW / canvas.size(), maxH / canvas.size()));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
		ClientActions.heartbeat();
		gui.fill(0, 0, this.width, this.height, 0xAA101010);
		gui.centeredText(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);
		gui.text(this.font, "Target: " + displayId, 30, 24, 0xFFCCCCCC);
		gui.text(this.font, "Tool: " + tool.name() + "  Size: " + canvas.size() + "x" + canvas.size() + "  Last: " + lastInput, 30, this.height - 84, 0xFFDDDDDD);

		int grid = gridSize();
		int ox = canvasLeft();
		int oy = canvasTop();
		// checkerboard background
		for (int y = 0; y < canvas.size(); y++) {
			for (int x = 0; x < canvas.size(); x++) {
				int bg = ((x + y) % 2 == 0) ? 0xFF777777 : 0xFF999999;
				// One single fill per cell (pixel already composited over the checkerboard): stacking two fills with
				// identical bounds is not reliably ordered by the 26.x GUI extractor, which hid the drawn pixels.
				gui.fill(ox + x * grid, oy + y * grid, ox + (x + 1) * grid, oy + (y + 1) * grid, over(bg, canvas.get(x, y)));
			}
		}
		// grid lines
		for (int i = 0; i <= canvas.size(); i++) {
			gui.fill(ox + i * grid, oy, ox + i * grid + 1, oy + canvas.size() * grid, 0x33000000);
			gui.fill(ox, oy + i * grid, ox + canvas.size() * grid, oy + i * grid + 1, 0x33000000);
		}

		// reference panel
		if (showReference) {
			int rx = ox + canvas.size() * grid + 20;
			int ry = oy;
			gui.text(this.font, "Reference (vanilla):", rx, ry - 12, 0xFFAAAAAA);
			gui.fill(rx, ry, rx + 128, ry + 128, 0xFF333333);
			if (refPixels != null) {
				int n = Math.max(refW, refH);
				int step = Math.max(1, n / 64); // keep the number of fills reasonable for big textures
				for (int j = 0; j < refH; j += step) {
					for (int i = 0; i < refW; i += step) {
						int argb = refPixels[j * refW + i];
						if ((argb >>> 24) == 0) continue;
						int x0 = rx + i * 128 / n;
						int x1 = Math.max(x0 + 1, rx + Math.min(n, i + step) * 128 / n);
						int y0 = ry + j * 128 / n;
						int y1 = Math.max(y0 + 1, ry + Math.min(n, j + step) * 128 / n);
						gui.fill(x0, y0, x1, y1, argb);
					}
				}
			} else {
				gui.centeredText(this.font, refNote.isEmpty() ? "No reference" : refNote, rx + 64, ry + 60, 0xFF888888);
			}
			gui.text(this.font, "(toggle with Ref button)", rx, ry + 132, 0xFF888888);
			gui.text(this.font, "Tip: match the original vibe", rx, ry + 144, 0xFF888888);
		}

		// palette
		int px = 20;
		int py = this.height - 40;
		int[] palette = palette();
		for (int i = 0; i < palette.length; i++) {
			int x = px + i * 12;
			if ((palette[i] | 0xFF000000) == (color | 0xFF000000)) {
				gui.fill(x - 3, py - 3, x + 13, py + 13, 0xFFFFFF55); // selected marker
			}
			gui.fill(x - 1, py - 1, x + 11, py + 11, 0xFFFFFFFF);
			gui.fill(x, py, x + 10, py + 10, palette[i] | 0xFF000000);
		}
		// hue bar
		int bx = HUE_X;
		int by = hueY();
		int bw = HUE_W;
		for (int i = 0; i < bw; i++) {
			int c = Color.HSBtoRGB(i / (float) bw, 1f, 1f) | 0xFF000000;
			gui.fill(bx + i, by, bx + i + 1, by + 10, c);
		}
		int hx = bx + (int) (hue * bw);
		gui.fill(hx - 1, by - 1, hx + 2, by + 11, 0xFFFFFFFF);

		// current color (to the right of the hue bar, no longer hidden behind it)
		int sx = bx + bw + 10;
		gui.fill(sx - 1, by - 6, sx + 25, by + 16, 0xFFFFFFFF);
		gui.fill(sx, by - 5, sx + 24, by + 15, color | 0xFF000000);

		super.extractRenderState(gui, mouseX, mouseY, partialTick);
	}
}
