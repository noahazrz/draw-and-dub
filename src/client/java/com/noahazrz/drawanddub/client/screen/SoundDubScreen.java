package com.noahazrz.drawanddub.client.screen;

import com.noahazrz.drawanddub.DrawAndDubMod;
import com.noahazrz.drawanddub.client.ClientActions;
import com.noahazrz.drawanddub.client.DrawAndDubClient;
import com.noahazrz.drawanddub.client.audio.MicRecorder;
import com.noahazrz.drawanddub.client.sound.CustomSoundManager;
import com.noahazrz.drawanddub.lock.LockKey;
import com.noahazrz.drawanddub.util.WavUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class SoundDubScreen extends Screen {
	private final Screen parent;
	private final LockKey key;
	private final String soundId;
	private final MicRecorder recorder = new MicRecorder();
	private short[] recorded = new short[0];
	private String status = "";

	/** Index 0 is "automatic (system default)"; the rest are the capture devices Java Sound can see. */
	private List<String> devices = new ArrayList<>();
	private int deviceIdx = 0;
	private Button recordButton;
	private Button micButton;

	public SoundDubScreen(Screen parent, LockKey key, String soundId) {
		super(Component.translatable("screen.draw_and_dub.sound_dub"));
		this.parent = parent;
		this.key = key;
		this.soundId = soundId;
		ClientActions.heartbeat();
		loadDevices();
	}

	private void loadDevices() {
		devices = new ArrayList<>();
		devices.add("");
		devices.addAll(MicRecorder.listDevices());
		String saved = DrawAndDubMod.config().micDevice;
		deviceIdx = 0;
		if (saved != null && !saved.isBlank()) {
			int i = devices.indexOf(saved);
			if (i < 0) {
				// older configs stored just a substring of the device name
				for (int k = 1; k < devices.size(); k++) {
					if (devices.get(k).toLowerCase().contains(saved.toLowerCase())) { i = k; break; }
				}
			}
			if (i >= 0) deviceIdx = i;
		}
	}

	private String micLabel() {
		String name = devices.get(deviceIdx);
		if (name.isEmpty()) return "Mic: Automatic (system default)";
		String shown = name.length() > 34 ? name.substring(0, 33) + "…" : name;
		return "Mic: " + shown;
	}

	private int top() {
		return Math.max(6, (this.height - 196) / 2);
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		int top = top();
		int micY = top + 124;
		int recY = top + 148;
		int doneY = top + 176;
		micButton = Button.builder(Component.literal(micLabel()), b -> cycleMic()).bounds(cx - 155, micY, 246, 20).build();
		addRenderableWidget(micButton);
		addRenderableWidget(Button.builder(Component.literal("Refresh"), b -> refreshMics()).bounds(cx + 95, micY, 60, 20).build());

		recordButton = Button.builder(Component.literal(recorder.isRecording() ? "Stop" : "Record"), b -> toggleRecord()).bounds(cx - 155, recY, 100, 20).build();
		addRenderableWidget(recordButton);
		addRenderableWidget(Button.builder(Component.literal("Play mine"), b -> playMine()).bounds(cx - 50, recY, 100, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Replay original"), b -> replayOriginal()).bounds(cx + 55, recY, 100, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> accept()).bounds(cx - 100, doneY, 95, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(cx + 5, doneY, 95, 20).build());
	}

	private void cycleMic() {
		if (recorder.isRecording()) { status = "Stop recording before changing the microphone."; return; }
		deviceIdx = (deviceIdx + 1) % devices.size();
		var cfg = DrawAndDubMod.config();
		cfg.micDevice = devices.get(deviceIdx);
		cfg.save();
		micButton.setMessage(Component.literal(micLabel()));
		status = "Microphone changed. Press Record and check the level bar.";
	}

	private void refreshMics() {
		if (recorder.isRecording()) { status = "Stop recording before refreshing."; return; }
		loadDevices();
		micButton.setMessage(Component.literal(micLabel()));
		status = (devices.size() - 1) + " input device(s) found.";
	}

	private void toggleRecord() {
		if (recorder.isRecording()) {
			recorded = recorder.stop();
			recordButton.setMessage(Component.literal("Record"));
			if (recorder.getError() != null) {
				status = recorder.getError();
			} else {
				status = String.format("Recorded %.1fs", recorded.length / (float) MicRecorder.SAMPLE_RATE);
			}
		} else {
			recorded = new short[0];
			recorder.start(DrawAndDubMod.config().micDevice);
			if (recorder.getError() != null) {
				status = recorder.getError();
			} else {
				status = "Recording... make the sound!";
				recordButton.setMessage(Component.literal("Stop"));
			}
		}
	}

	private void playMine() {
		if (recorder.isRecording()) { status = "Stop recording first."; return; }
		if (recorded.length == 0) { status = "Nothing recorded yet."; return; }
		try {
			CustomSoundManager.playPcm(recorded, MicRecorder.SAMPLE_RATE);
			status = "Playing your take...";
		} catch (Exception e) {
			status = "Playback failed: " + e.getMessage();
		}
	}

	private void replayOriginal() {
		// The sound is locked, but the gate lets sounds through while this screen is open (ClientActions.isBusy).
		try {
			int c = soundId.indexOf(':');
			Identifier id = Identifier.fromNamespaceAndPath(c < 0 ? "minecraft" : soundId.substring(0, c), c < 0 ? soundId : soundId.substring(c + 1));
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(id), 1.0f));
			status = "Playing the original...";
		} catch (Throwable t) {
			status = "Could not play the original: " + t.getMessage();
			DrawAndDubMod.LOGGER.warn("Replay original failed for {}: {}", soundId, t.toString());
		}
	}

	private void accept() {
		if (recorder.isRecording()) {
			recorded = recorder.stop();
			recordButton.setMessage(Component.literal("Record"));
		}
		if (recorded.length == 0) { status = "Record something first."; return; }
		try {
			Path out = DrawAndDubClient.getWorldDir().resolve("draw_and_dub").resolve("sounds").resolve(com.noahazrz.drawanddub.util.Sanitize.fileName(soundId) + ".wav");
			WavUtil.writeWav(out, recorded, MicRecorder.SAMPLE_RATE);
			CustomSoundManager.register(soundId, out);
			DrawAndDubClient.getLockManager().unlock(key);
			closeScreen();
		} catch (Exception e) {
			status = "Save failed: " + e.getMessage();
			DrawAndDubMod.LOGGER.error("Failed to save sound", e);
		}
	}

	private void closeScreen() {
		if (recorder.isRecording()) recorder.stop();
		Minecraft.getInstance().setScreenAndShow(parent);
	}

	/** Cancel / Esc: throw the take away, keep the sound locked and don't reopen right away. */
	@Override
	public void onClose() {
		recorded = new short[0];
		ClientActions.markCancelled(key);
		closeScreen();
	}

	@Override
	public boolean isPauseScreen() {
		return true; // pause in singleplayer while dubbing
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
		ClientActions.heartbeat();
		int top = top();
		int cx = this.width / 2;
		gui.fill(0, 0, this.width, this.height, 0xAA101010);
		gui.centeredText(this.font, this.title, cx, top, 0xFFFFFFFF);
		gui.centeredText(this.font, "Sound: " + soundId, cx, top + 14, 0xFFCCCCCC);
		gui.centeredText(this.font, "Record your own version. The game pauses here in singleplayer.", cx, top + 26, 0xFFAAAAAA);
		gui.centeredText(this.font, status, cx, top + 40, 0xFFFFFFFF);
		gui.centeredText(this.font, recorder.isRecording() ? "● RECORDING" : "Idle", cx, top + 54, recorder.isRecording() ? 0xFFFF5555 : 0xFF88FF88);

		// live input level
		int bw = 160;
		int bx = cx - bw / 2;
		int by = top + 66;
		gui.fill(bx, by, bx + bw, by + 4, 0xFF222222);
		int lw = (int) (recorder.getLevel() * bw);
		if (lw > 0) gui.fill(bx, by, bx + lw, by + 4, lw > bw * 0.85 ? 0xFFFF5555 : 0xFF55FF55);

		drawWaveform(gui, recorded, cx - 160, top + 76, 320, 40);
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
