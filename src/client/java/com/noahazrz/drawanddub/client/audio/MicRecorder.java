package com.noahazrz.drawanddub.client.audio;

import com.noahazrz.drawanddub.DrawAndDubMod;

import javax.sound.sampled.*;
import java.io.ByteArrayOutputStream;
import java.util.concurrent.atomic.AtomicBoolean;

public class MicRecorder {
	public static final int SAMPLE_RATE = 22050;
	private final AtomicBoolean recording = new AtomicBoolean(false);
	private Thread thread;
	private ByteArrayOutputStream buffer;
	private TargetDataLine line;
	private String error;

	public synchronized void start(String preferredDevice) {
		if (recording.get()) return;
		error = null;
		buffer = new ByteArrayOutputStream();
		AudioFormat fmt = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
		DataLine.Info info = new DataLine.Info(TargetDataLine.class, fmt);
		try {
			line = openLine(preferredDevice, fmt, info);
			if (line == null) {
				error = "No microphone/input line found. Check PipeWire/PulseAudio and mic permissions.";
				return;
			}
			line.open(fmt);
			line.start();
			recording.set(true);
			thread = new Thread(() -> {
				byte[] data = new byte[2048];
				while (recording.get()) {
					int n = line.read(data, 0, data.length);
					if (n > 0) buffer.write(data, 0, n);
				}
			}, "draw-and-dub-mic");
			thread.setDaemon(true);
			thread.start();
		} catch (Exception e) {
			error = "Mic error: " + e.getMessage();
			DrawAndDubMod.LOGGER.warn("Mic start failed", e);
			cleanupLine();
		}
	}

	private TargetDataLine openLine(String preferredDevice, AudioFormat fmt, DataLine.Info info) throws Exception {
		if (preferredDevice != null && !preferredDevice.isBlank()) {
			for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
				if (mi.getName().toLowerCase().contains(preferredDevice.toLowerCase())) {
					Mixer mixer = AudioSystem.getMixer(mi);
					if (mixer.isLineSupported(info)) {
						return (TargetDataLine) mixer.getLine(info);
					}
				}
			}
		}
		if (AudioSystem.isLineSupported(info)) {
			return (TargetDataLine) AudioSystem.getLine(info);
		}
		return null;
	}

	public synchronized short[] stop() {
		recording.set(false);
		if (thread != null) {
			try { thread.join(500); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
			thread = null;
		}
		cleanupLine();
		if (buffer == null) return new short[0];
		byte[] bytes = buffer.toByteArray();
		short[] samples = new short[bytes.length / 2];
		for (int i = 0; i < samples.length; i++) {
			int lo = bytes[i * 2] & 0xFF;
			int hi = bytes[i * 2 + 1];
			samples[i] = (short) ((hi << 8) | lo);
		}
		return samples;
	}

	private void cleanupLine() {
		try { if (line != null) { line.stop(); line.close(); } } catch (Exception ignored) {}
		line = null;
	}

	public boolean isRecording() { return recording.get(); }
	public String getError() { return error; }
}
