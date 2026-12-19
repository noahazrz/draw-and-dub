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

import java.awt.Color;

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
				float[] hsv = Color.RGBtoHSB((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, null);
				hue = hsv[0]; sat = hsv[1]; val = hsv[2];
				return true;
			}
		}
		return false;
	}

	private boolean handleHueBarClick(double mouseX, double mouseY) {
		int bx = 20;
		int by = this.height - 60;
		int bw = 120;
		int bh = 10;
		if (mouseX >= bx && mouseX < bx + bw && mouseY >= by && mouseY < by + bh) {
			hue = (float) ((mouseX - bx) / (double) bw);
			color = Color.HSBtoRGB(hue, sat, val) | 0xFF000000;
			return true;
		}
		return false;
	}

	private int[] palette() {
		return new int[]{
				0xFF000000, 0xFFFFFFFF, 0xFF808080, 0xFFC0C0C0,
				0xFFFF0000, 0xFFFF8000, 0xFFFFFF00, 0xFF00FF00,
				0xFF00FFFF, 0xFF0000FF, 0xFF8000FF, 0xFFFF00FF,
				0xFF8B4513, 0xFFFFC0CB, 0xFF006400, 0xFF4B3621
		};
	}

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
		gui.text(this.font, "Tool: " + tool.name() + "  Size: " + canvas.size() + "x" + canvas.size(), 30, this.height - 80, 0xFFDDDDDD);

		int grid = gridSize();
		int ox = canvasLeft();
		int oy = canvasTop();
		// checkerboard background
		for (int y = 0; y < canvas.size(); y++) {
			for (int x = 0; x < canvas.size(); x++) {
				int bg = ((x + y) % 2 == 0) ? 0xFF777777 : 0xFF999999;
				gui.fill(ox + x * grid, oy + y * grid, ox + (x + 1) * grid, oy + (y + 1) * grid, bg);
				int c = canvas.get(x, y);
				int a = (c >>> 24) & 0xFF;
				if (a > 0) {
					gui.fill(ox + x * grid, oy + y * grid, ox + (x + 1) * grid, oy + (y + 1) * grid, c);
				}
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
			// Lightweight guide: silhouette/outline placeholder that hints at a full sheet.
			// A full vanilla-texture lookup can be layered via Fabric resource APIs.
			for (int gy = 0; gy < 8; gy++) {
				for (int gx = 0; gx < 8; gx++) {
					int cell = 16;
					if ((gx == 2 || gx == 3 || gx == 5) && gy >= 2 && gy <= 6) {
						gui.fill(rx + gx * cell, ry + gy * cell, rx + (gx + 1) * cell, ry + (gy + 1) * cell, 0xFF555555);
					}
				}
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
			gui.fill(x - 1, py - 1, x + 11, py + 11, 0xFFFFFFFF);
			gui.fill(x, py, x + 10, py + 10, palette[i]);
		}
		// current color
		gui.fill(px, this.height - 58, px + 20, this.height - 46, 0xFFFFFFFF);
		gui.fill(px + 1, this.height - 57, px + 19, this.height - 47, color);

		// hue bar
		int bx = 20;
		int by = this.height - 60;
		int bw = 120;
		for (int i = 0; i < bw; i++) {
			int c = Color.HSBtoRGB(i / (float) bw, 1f, 1f) | 0xFF000000;
			gui.fill(bx + i, by, bx + i + 1, by + 10, c);
		}
		int hx = bx + (int) (hue * bw);
		gui.fill(hx - 1, by - 1, hx + 2, by + 11, 0xFFFFFFFF);

		super.extractRenderState(gui, mouseX, mouseY, partialTick);
	}
}
