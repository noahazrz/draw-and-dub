package com.noahazrz.drawanddub.client.editor;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

public class PixelCanvas {
	private final int size;
	private final int[] pixels; // ARGB
	private final Deque<int[]> undo = new ArrayDeque<>();
	private final Deque<int[]> redo = new ArrayDeque<>();
	private static final int MAX_HISTORY = 30;

	public PixelCanvas(int size) {
		this.size = size;
		this.pixels = new int[size * size];
		Arrays.fill(this.pixels, 0x00000000);
	}

	public int size() { return size; }
	public int[] pixels() { return pixels; }

	public int get(int x, int y) {
		if (x < 0 || y < 0 || x >= size || y >= size) return 0;
		return pixels[y * size + x];
	}

	public void set(int x, int y, int argb) {
		if (x < 0 || y < 0 || x >= size || y >= size) return;
		pixels[y * size + x] = argb;
	}

	public void snapshot() {
		undo.push(Arrays.copyOf(pixels, pixels.length));
		if (undo.size() > MAX_HISTORY) undo.removeLast();
		redo.clear();
	}

	public void undo() {
		if (undo.isEmpty()) return;
		redo.push(Arrays.copyOf(pixels, pixels.length));
		int[] prev = undo.pop();
		System.arraycopy(prev, 0, pixels, 0, pixels.length);
	}

	public void redo() {
		if (redo.isEmpty()) return;
		undo.push(Arrays.copyOf(pixels, pixels.length));
		int[] next = redo.pop();
		System.arraycopy(next, 0, pixels, 0, pixels.length);
	}

	public void clear() {
		snapshot();
		Arrays.fill(pixels, 0x00000000);
	}

	public void fill(int x, int y, int newColor) {
		int target = get(x, y);
		if (target == newColor) return;
		snapshot();
		flood(x, y, target, newColor);
	}

	private void flood(int x, int y, int target, int newColor) {
		if (x < 0 || y < 0 || x >= size || y >= size) return;
		if (get(x, y) != target) return;
		set(x, y, newColor);
		// iterative would be safer for big canvases, but 64x64 is tiny
		flood(x + 1, y, target, newColor);
		flood(x - 1, y, target, newColor);
		flood(x, y + 1, target, newColor);
		flood(x, y - 1, target, newColor);
	}

	public void drawLine(int x0, int y0, int x1, int y1, int argb) {
		snapshot();
		strokeLine(x0, y0, x1, y1, argb);
	}

	/** Same as {@link #drawLine} but without an undo snapshot: used while dragging, where the stroke was snapshotted once. */
	public void strokeLine(int x0, int y0, int x1, int y1, int argb) {
		int dx = Math.abs(x1 - x0), sx = x0 < x1 ? 1 : -1;
		int dy = -Math.abs(y1 - y0), sy = y0 < y1 ? 1 : -1;
		int err = dx + dy;
		while (true) {
			set(x0, y0, argb);
			if (x0 == x1 && y0 == y1) break;
			int e2 = 2 * err;
			if (e2 >= dy) { err += dy; x0 += sx; }
			if (e2 <= dx) { err += dx; y0 += sy; }
		}
	}
}
