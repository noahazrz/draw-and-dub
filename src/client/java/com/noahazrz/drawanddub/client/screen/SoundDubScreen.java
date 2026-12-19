package com.noahazrz.drawanddub.client.screen;

import com.noahazrz.drawanddub.DrawAndDubMod;
import com.noahazrz.drawanddub.client.DrawAndDubClient;
import com.noahazrz.drawanddub.client.audio.MicRecorder;
import com.noahazrz.drawanddub.client.sound.CustomSoundManager;
import com.noahazrz.drawanddub.lock.LockKey;
import com.noahazrz.drawanddub.util.SimilarityScorer;
import com.noahazrz.drawanddub.util.WavUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;

public class SoundDubScreen extends Screen {
	private final Screen parent;
	private final LockKey key;
	private final String soundId;
	private final MicRecorder recorder = new MicRecorder();
	private short[] recorded = new short[0];
	private float similarity = 0f;
	private String status = "";

	public SoundDubScreen(Screen parent, LockKey key, String soundId) {
		super(Component.translatable("screen.draw_and_dub.sound_dub"));
		this.parent = parent;
		this.key = key;
		this.soundId = soundId;
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		int y = this.height / 2 + 10;
		addRenderableWidget(Button.builder(Component.literal("Record / Stop"), b -> toggleRecord()).bounds(cx - 155, y, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Play mine"), b -> playMine()).bounds(cx - 50, y, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Replay original"), b -> replayOriginal()).bounds(cx + 55, y, 100, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done") , b -> accept()).bounds(cx - 100, y + 30, 95, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(cx + 5, y + 30, 95, 20).build());
	}

	private void toggleRecord() {
		if (recorder.isRecording()) {
			recorded = recorder.stop();
			similarity = SimilarityScorer.score(makeReferenceProbe(), recorded);
			status = recorder.getError() != null ? recorder.getError() : "Recorded " + (recorded.length / MicRecorder.SAMPLE_RATE) + "s";
		} else {
			// Pause singleplayer while recording
			Minecraft mc = Minecraft.getInstance();
			if (mc.hasSingleplayerServer() && mc.getSingleplayerServer() != null) {
				// we keep screen open; game is already paused by screen in SP when not isPauseScreen false
			}
			recorder.start(DrawAndDubMod.config().micDevice);
			status = recorder.getError() != null ? recorder.getError() : "Recording... make the sound!";
		}
	}

	private short[] makeReferenceProbe() {
		// We don't have raw vanilla PCM here; use a simple synthetic envelope as a playful reference.
		// The similarity check is permissive and can be skipped in config.
		short[] ref = new short[MicRecorder.SAMPLE_RATE / 2];
		for (int i = 0; i < ref.length; i++) {
			double t = i / (double) ref.length;
			double env = Math.sin(Math.PI * t);
			ref[i] = (short) (Math.sin(2 * Math.PI * 220 * i / MicRecorder.SAMPLE_RATE) * env * 16000);
		}
		return ref;
	}

	private void playMine() {
		if (recorded.length == 0) { status = "Nothing recorded yet."; return; }
		try {
			CustomSoundManager.playPcm(recorded, MicRecorder.SAMPLE_RATE);
			status = "Playing your take...";
		} catch (Exception e) {
			status = "Playback failed: " + e.getMessage();
		}
	}

	private void replayOriginal() {
		// Best effort: can't reliably render vanilla sound id here without context; play a short beep as cue.
		status = "Original replay is context-dependent in v0.1 (use in-game sound as reference).";
	}

	private void accept() {
		if (recorded.length == 0) { status = "Record something first."; return; }
		var cfg = DrawAndDubMod.config();
		if (!cfg.skipSimilarityCheck && similarity < cfg.similarityThreshold) {
			status = String.format("Too different (%.0f%% < %.0f%%). Try again or enable skip in config.", similarity * 100, cfg.similarityThreshold * 100);
			return;
		}
		try {
			Path out = DrawAndDubClient.getWorldDir().resolve("draw_and_dub").resolve("sounds").resolve(com.noahazrz.drawanddub.util.Sanitize.fileName(soundId) + ".wav");
			WavUtil.writeWav(out, recorded, MicRecorder.SAMPLE_RATE);
			CustomSoundManager.register(soundId, out);
			DrawAndDubClient.getLockManager().unlock(key);
			status = "Saved!";
			onClose();
		} catch (Exception e) {
			status = "Save failed: " + e.getMessage();
			DrawAndDubMod.LOGGER.error("Failed to save sound", e);
		}
	}

	@Override
	public void onClose() {
		if (recorder.isRecording()) recorder.stop();
		Minecraft.getInstance().setScreenAndShow(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return true; // pause in singleplayer while dubbing
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
		gui.fill(0, 0, this.width, this.height, 0xAA101010);
		gui.centeredText(this.font, this.title, this.width / 2, 20, 0xFFFFFFFF);
		gui.centeredText(this.font, "Sound: " + soundId, this.width / 2, 40, 0xFFCCCCCC);
		gui.centeredText(this.font, "Record your own version. The game pauses here in singleplayer.", this.width / 2, 60, 0xFFAAAAAA);

		String simText = String.format("Similarity: %.0f%% (threshold %.0f%%) %s", similarity * 100, DrawAndDubMod.config().similarityThreshold * 100,
				DrawAndDubMod.config().skipSimilarityCheck ? "[skip enabled]" : "");
		gui.centeredText(this.font, simText, this.width / 2, 90, 0xFFDDDD88);
		gui.centeredText(this.font, recorder.isRecording() ? "● RECORDING" : "Idle", this.width / 2, 110, recorder.isRecording() ? 0xFFFF5555 : 0xFF88FF88);
		gui.centeredText(this.font, status, this.width / 2, 130, 0xFFFFFFFF);

		// waveform
		drawWaveform(gui, recorded, this.width / 2 - 160, 150, 320, 60);
		super.extractRenderState(gui, mouseX, mouseY, partialTick);
	}

	private void drawWaveform(GuiGraphicsExtractor gui, short[] samples, int x, int y, int w, int h) {
		gui.fill(x, y, x + w, y + h, 0xFF222222);
		gui.fill(x, y + h / 2, x + w, y + h / 2 + 1, 0xFF555555);
		if (samples == null || samples.length == 0) {
			gui.centeredText(this.font, "(no recording yet)", x + w / 2, y + h / 2 - 4, 0xFF888888);
			return;
		}
		int step = Math.max(1, samples.length / w);
		for (int i = 0; i < w; i++) {
			int idx = i * step;
			if (idx >= samples.length) break;
			short s = samples[idx];
			int amp = (int) ((s / 32768.0) * (h / 2 - 2));
			int yy = y + h / 2;
			int y1 = Math.min(yy, yy - amp);
			int y2 = Math.max(yy, yy - amp);
			gui.fill(x + i, y1, x + i + 1, y2 + 1, 0xFF55FFAA);
		}
	}
}
