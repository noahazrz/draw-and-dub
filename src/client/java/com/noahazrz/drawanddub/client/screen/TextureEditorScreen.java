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
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

public class TextureEditorScreen extends Screen {
	private enum Tool { PENCIL, ERASER, FILL, LINE, PICKER }

	/** What the held left mouse button is currently dragging. */
	private enum Drag { NONE, CANVAS, HUE, SAT, VAL }

	private final Screen parent;
	private final LockKey key;
	private final String displayId;
	private final PixelCanvas canvas;
	private Tool tool = Tool.PENCIL;
	private int color = 0xFFFFFFFF;
	private boolean showReference = true;
	private int lineStartX = -1, lineStartY = -1;
	private float hue = 0f, sat = 0f, val = 1f;
	private Drag drag = Drag.NONE;
	private Button[] toolButtons = new Button[0];
	private int clicksSeen = 0, dragsSeen = 0;
	/** Last mouse position seen by the renderer (GUI coordinates, same space as the hover highlight of the buttons). */
	private int hoverX = -1, hoverY = -1;
	/** True when the current gesture was matched with {@link #hoverX}/{@link #hoverY} instead of the click event coordinates. */
	private boolean useHover = false;
	private int lastCellX = -1, lastCellY = -1;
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
		Tool[] tools = Tool.values();
		toolButtons = new Button[tools.length];
		for (int i = 0; i < tools.length; i++) {
			final Tool t = tools[i];
			toolButtons[i] = addRenderableWidget(Button.builder(Component.literal(toolLabel(t)), b -> selectTool(t))
					.bounds(x, i == 0 ? y : (y += 24), 100, 20).build());
		}
		addRenderableWidget(Button.builder(Component.literal("Undo"), b -> canvas.undo()).bounds(x, y += 24, 48, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Redo"), b -> canvas.redo()).bounds(x + 52, y, 48, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Clear"), b -> canvas.clear()).bounds(x, y += 24, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Ref: " + (showReference ? "ON" : "OFF")), b -> {
			showReference = !showReference;
			b.setMessage(Component.literal("Ref: " + (showReference ? "ON" : "OFF")));
		}).bounds(x, y += 24, 100, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> saveAndClose()).bounds(x, y += 30, 100, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(x, y += 24, 100, 20).build());

		// The canvas is a real (invisible, covered by our drawing) button too: clicks reach it through the same path as the
		// other buttons, and the cell is taken from the mouse position the renderer sees.
		int span = gridSize() * canvas.size();
		addRenderableWidget(Button.builder(Component.literal(""), b -> {
			if (handleCanvasPress(hoverX, hoverY)) useHover = true;
		}).bounds(canvasLeft(), canvasTop(), span, span).build());
		updateToolLabels();

		// Colour controls are ALSO real buttons (hidden under what we draw): they use exactly the same click path as
		// Pencil/Undo/Done, so picking a colour works even if our own hit-testing ever disagrees with the window.
		int[] pal = palette();
		for (int i = 0; i < pal.length; i++) {
			final int c = pal[i];
			addRenderableWidget(Button.builder(Component.literal(""), b -> {
				setColor(c);
				lastInput = String.format("color #%06X (quick)", color & 0xFFFFFF);
			}).bounds(PALETTE_X + i * PALETTE_STEP, paletteY(), 10, 10).build());
		}
		for (Drag kind : new Drag[]{Drag.HUE, Drag.SAT, Drag.VAL}) {
			int by = kind == Drag.HUE ? hueY() : kind == Drag.SAT ? satY() : valY();
			for (int i = 0; i < BAR_SEGMENTS; i++) {
				final float t = i / (float) (BAR_SEGMENTS - 1);
				addRenderableWidget(Button.builder(Component.literal(""), b -> applySliderValue(kind, t))
						.bounds(BAR_X + i * (BAR_W / BAR_SEGMENTS), by, BAR_W / BAR_SEGMENTS, BAR_H).build());
			}
		}
	}

	private static String toolLabel(Tool t) {
		return t.name().charAt(0) + t.name().substring(1).toLowerCase();
	}

	/** Picks the tool and marks it on its button, so it is always visible which one is active. */
	private void selectTool(Tool t) {
		tool = t;
		lineStartX = -1;
		lineStartY = -1;
		updateToolLabels();
	}

	private void updateToolLabels() {
		Tool[] tools = Tool.values();
		for (int i = 0; i < toolButtons.length && i < tools.length; i++) {
			String label = toolLabel(tools[i]);
			toolButtons[i].setMessage(Component.literal(tools[i] == tool ? "> " + label + " <" : label));
		}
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

	// ------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		double mouseX = event.x();
		double mouseY = event.y();
		clicksSeen++;
		lastInput = String.format("click ev=%.0f,%.0f hover=%d,%d win=%dx%d", mouseX, mouseY, hoverX, hoverY, this.width, this.height);
		// every press starts a fresh gesture; stale state from a previous one must never leak in
		drag = Drag.NONE;
		useHover = false;
		lastCellX = -1;
		lastCellY = -1;
		if (event.button() == 0) {
			if (press(mouseX, mouseY)) return true;
			// the event coordinates hit nothing of ours: try where the renderer last saw the mouse
			if (hoverX >= 0 && press(hoverX, hoverY)) {
				useHover = true;
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	private boolean press(double x, double y) {
		return handleCanvasPress(x, y) || handlePaletteClick(x, y) || handleSliderPress(x, y);
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		dragsSeen++;
		if (event.button() == 0) {
			double x = useHover ? hoverX : event.x();
			double y = useHover ? hoverY : event.y();
			switch (drag) {
				case CANVAS -> {
					dragCanvas(x, y);
					return true;
				}
				case HUE, SAT, VAL -> {
					applySlider(drag, x);
					return true;
				}
				default -> { }
			}
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	/** Cell under the mouse as {x, y}, or null when the mouse is outside the canvas. */
	private int[] cellAt(double mouseX, double mouseY) {
		int grid = gridSize();
		int ox = canvasLeft();
		int oy = canvasTop();
		int span = grid * canvas.size();
		if (mouseX < ox || mouseY < oy || mouseX >= ox + span || mouseY >= oy + span) return null;
		int px = Math.min(canvas.size() - 1, (int) ((mouseX - ox) / grid));
		int py = Math.min(canvas.size() - 1, (int) ((mouseY - oy) / grid));
		return new int[]{px, py};
	}

	private boolean handleCanvasPress(double mouseX, double mouseY) {
		int[] cell = cellAt(mouseX, mouseY);
		if (cell == null) return false;
		int px = cell[0];
		int py = cell[1];
		if (tool == Tool.PENCIL || tool == Tool.ERASER) {
			canvas.snapshot(); // one undo step for the whole stroke, not one per mouse-move event
			drag = Drag.CANVAS;
			lastCellX = px;
			lastCellY = py;
			canvas.set(px, py, tool == Tool.ERASER ? 0x00000000 : color);
		} else {
			applyTool(px, py);
		}
		lastInput = String.format("cell %d,%d %s -> %08X", px, py, tool.name(), canvas.get(px, py));
		return true;
	}

	/** Continues a pencil/eraser stroke; joins fast mouse moves with a line so no cells are skipped. */
	private void dragCanvas(double mouseX, double mouseY) {
		int[] cell = cellAt(mouseX, mouseY);
		if (cell == null) {
			lastCellX = -1;
			lastCellY = -1;
			return;
		}
		if (cell[0] == lastCellX && cell[1] == lastCellY) return;
		int argb = tool == Tool.ERASER ? 0x00000000 : color;
		if (lastCellX < 0) canvas.set(cell[0], cell[1], argb);
		else canvas.strokeLine(lastCellX, lastCellY, cell[0], cell[1], argb);
		lastCellX = cell[0];
		lastCellY = cell[1];
		lastInput = String.format("cell %d,%d %s -> %08X", cell[0], cell[1], tool.name(), canvas.get(cell[0], cell[1]));
	}

	private void applyTool(int px, int py) {
		switch (tool) {
			case FILL -> canvas.fill(px, py, color);
			case PICKER -> {
				int c = canvas.get(px, py);
				if ((c >>> 24) != 0) setColor(c);
			}
			case LINE -> {
				if (lineStartX < 0) { lineStartX = px; lineStartY = py; }
				else { canvas.drawLine(lineStartX, lineStartY, px, py, color); lineStartX = -1; lineStartY = -1; }
			}
			default -> { } // PENCIL / ERASER are handled as strokes in handleCanvasPress / dragCanvas
		}
	}

	private boolean handlePaletteClick(double mouseX, double mouseY) {
		int py = paletteY();
		if (mouseY < py - 2 || mouseY >= py + 12) return false;
		int[] palette = palette();
		int i = (int) Math.floor((mouseX - PALETTE_X) / (double) PALETTE_STEP);
		if (mouseX < PALETTE_X || i < 0 || i >= palette.length) return false;
		setColor(palette[i]);
		lastInput = String.format("color #%06X", color & 0xFFFFFF);
		return true;
	}

	private boolean handleSliderPress(double mouseX, double mouseY) {
		if (mouseX < BAR_X - 2 || mouseX >= BAR_X + BAR_W + 2) return false;
		Drag which;
		if (mouseY >= hueY() - 1 && mouseY < hueY() + BAR_H + 1) which = Drag.HUE;
		else if (mouseY >= satY() - 1 && mouseY < satY() + BAR_H + 1) which = Drag.SAT;
		else if (mouseY >= valY() - 1 && mouseY < valY() + BAR_H + 1) which = Drag.VAL;
		else return false;
		drag = which;
		applySlider(which, mouseX);
		return true;
	}

	private void applySlider(Drag which, double mouseX) {
		applySliderValue(which, (float) Math.max(0.0, Math.min(1.0, (mouseX - BAR_X) / (double) (BAR_W - 1))));
	}

	private void applySliderValue(Drag which, float t) {
		switch (which) {
			case HUE -> {
				hue = Math.min(t, 0.9999f);
				// A black/white/grey colour has no visible hue: bring it back to a vivid one so the bar always responds.
				if (val < 0.1f) val = 1f;
				if (sat < 0.1f) sat = 1f;
			}
			case SAT -> sat = t;
			case VAL -> val = t;
			default -> { return; }
		}
		color = hsvToRgb(hue, sat, val) | 0xFF000000;
		lastInput = String.format("color #%06X", color & 0xFFFFFF);
	}

	/** Sets the current colour and keeps the H/S/V bars in sync (the hue is kept for greys, which have none). */
	private void setColor(int argb) {
		color = argb | 0xFF000000;
		int r = (argb >> 16) & 0xFF;
		int g = (argb >> 8) & 0xFF;
		int b = argb & 0xFF;
		int max = Math.max(r, Math.max(g, b));
		int min = Math.min(r, Math.min(g, b));
		float delta = max - min;
		val = max / 255f;
		sat = max == 0 ? 0f : delta / max;
		if (delta > 0f) {
			float h;
			if (max == r) h = ((g - b) / delta) % 6f;
			else if (max == g) h = (b - r) / delta + 2f;
			else h = (r - g) / delta + 4f;
			h /= 6f;
			if (h < 0f) h += 1f;
			hue = Math.min(h, 0.9999f);
		}
	}

	/** HSV (all in 0..1) to opaque-less 0xRRGGBB; own maths so no java.awt classes are needed. */
	private static int hsvToRgb(float h, float s, float v) {
		h = h - (float) Math.floor(h);
		float c = v * s;
		float hh = h * 6f;
		float x = c * (1f - Math.abs(hh % 2f - 1f));
		float m = v - c;
		float r, g, b;
		switch ((int) hh) {
			case 0 -> { r = c; g = x; b = 0; }
			case 1 -> { r = x; g = c; b = 0; }
			case 2 -> { r = 0; g = c; b = x; }
			case 3 -> { r = 0; g = x; b = c; }
			case 4 -> { r = x; g = 0; b = c; }
			default -> { r = c; g = 0; b = x; }
		}
		int ri = Math.round((r + m) * 255f);
		int gi = Math.round((g + m) * 255f);
		int bi = Math.round((b + m) * 255f);
		return (ri << 16) | (gi << 8) | bi;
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

	// ----------------------------------------------------------------- layout

	private static final int PALETTE_X = 20;
	private static final int PALETTE_STEP = 12;
	private static final int BAR_X = 34;
	private static final int BAR_W = 120;
	private static final int BAR_H = 10;
	private static final int BAR_SEGMENTS = 40;

	private int hueY() { return this.height - 64; }
	private int satY() { return this.height - 52; }
	private int valY() { return this.height - 40; }
	private int paletteY() { return this.height - 26; }

	private int canvasLeft() { return 30; }
	private int canvasTop() { return 40; }

	/** Biggest cell size that keeps the canvas (and the reference panel) clear of the button column and the colour controls. */
	private int gridSize() {
		int rightEdge = this.width - 110 - 10;
		int refSpace = 128 + 20; // always reserved, so the canvas never moves when the reference is toggled
		int maxW = rightEdge - canvasLeft() - refSpace;
		int maxH = this.height - canvasTop() - 88;
		return Math.max(4, Math.min(maxW / canvas.size(), maxH / canvas.size()));
	}

	// -------------------------------------------------------------- rendering

	@Override
	public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
		ClientActions.heartbeat();
		hoverX = mouseX;
		hoverY = mouseY;
		// Background (darken/blur) and the buttons go FIRST: anything submitted before this call ends up underneath
		// the menu background and is dimmed/blurred, which made the canvas, palette and colour bars look dead.
		super.extractRenderState(gui, mouseX, mouseY, partialTick);

		gui.centeredText(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);
		gui.text(this.font, "Target: " + displayId, 30, 24, 0xFFCCCCCC);
		gui.text(this.font, "Tool: " + tool.name() + "  Size: " + canvas.size() + "x" + canvas.size() + "  [" + clicksSeen + "/" + dragsSeen + "] Last: " + lastInput, 30, this.height - 78, 0xFFDDDDDD);

		int grid = gridSize();
		int ox = canvasLeft();
		int oy = canvasTop();
		// checkerboard background
		for (int y = 0; y < canvas.size(); y++) {
			for (int x = 0; x < canvas.size(); x++) {
				int bg = ((x + y) % 2 == 0) ? 0xFF777777 : 0xFF999999;
				// One single fill per cell (pixel already composited over the checkerboard).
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

		// colour bars: hue, saturation, brightness (click or drag)
		drawBar(gui, hueY(), "H", hue, i -> hsvToRgb(i, 1f, 1f));
		drawBar(gui, satY(), "S", sat, i -> hsvToRgb(hue, i, val));
		drawBar(gui, valY(), "V", val, i -> hsvToRgb(hue, sat, i));

		// current colour + hex code, to the right of the bars
		int sx = BAR_X + BAR_W + 10;
		gui.fill(sx - 1, hueY() - 2, sx + 29, valY() + 12, 0xFFFFFFFF);
		gui.fill(sx, hueY() - 1, sx + 28, valY() + 11, color | 0xFF000000);
		gui.text(this.font, String.format("#%06X", color & 0xFFFFFF), sx + 36, satY() + 1, 0xFFFFFFFF);

		// quick colours
		int px = PALETTE_X;
		int py = paletteY();
		int[] palette = palette();
		for (int i = 0; i < palette.length; i++) {
			int x = px + i * PALETTE_STEP;
			if ((palette[i] | 0xFF000000) == (color | 0xFF000000)) {
				gui.fill(x - 3, py - 3, x + 13, py + 13, 0xFFFFFF55); // selected marker
			}
			gui.fill(x - 1, py - 1, x + 11, py + 11, 0xFFFFFFFF);
			gui.fill(x, py, x + 10, py + 10, palette[i] | 0xFF000000);
		}
	}

	private interface BarColor { int at(float t); }

	private void drawBar(GuiGraphicsExtractor gui, int by, String label, float value, BarColor colorAt) {
		gui.text(this.font, label, PALETTE_X, by + 1, 0xFFDDDDDD);
		for (int i = 0; i < BAR_W; i += 2) {
			float t = (i + 1) / (float) (BAR_W - 1);
			gui.fill(BAR_X + i, by, BAR_X + Math.min(i + 2, BAR_W), by + BAR_H, colorAt.at(Math.min(t, 1f)) | 0xFF000000);
		}
		int hx = BAR_X + Math.round(value * (BAR_W - 1));
		gui.fill(hx - 1, by - 1, hx + 2, by + BAR_H + 1, 0xFF000000);
		gui.fill(hx, by - 1, hx + 1, by + BAR_H + 1, 0xFFFFFFFF);
	}
}
