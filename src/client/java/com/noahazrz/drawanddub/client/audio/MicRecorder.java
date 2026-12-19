package com.noahazrz.drawanddub.client.audio;

import com.noahazrz.drawanddub.DrawAndDubMod;
import com.noahazrz.drawanddub.util.PcmUtil;

import javax.sound.sampled.*;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Microphone capture through Java Sound (works with ALSA/PipeWire/PulseAudio on Linux, KDE/Wayland included,
 * and with DirectSound on Windows).
 *
 * Many capture devices refuse 22.05 kHz mono, so we try several native formats (44.1/48/22.05/16 kHz,
 * mono/stereo), and convert whatever we got to mono {@link #SAMPLE_RATE} for storage and playback.
 */
public class MicRecorder {
	public static final int SAMPLE_RATE = PcmUtil.TARGET_RATE;
	/** Below this peak (of 32768) a take is considered silent. */
	private static final int SILENCE_PEAK = 300;

	private final AtomicBoolean recording = new AtomicBoolean(false);
	private Thread thread;
	private ByteArrayOutputStream buffer;
	private TargetDataLine line;
	private AudioFormat format;
	private volatile String error;
	private volatile int level;
	private volatile int peakOverall;

	// ---------------------------------------------------------------- devices

	private static List<AudioFormat> candidateFormats() {
		List<AudioFormat> list = new ArrayList<>();
		for (int rate : new int[]{44100, 48000, 22050, 16000}) {
			for (int ch = 1; ch <= 2; ch++) {
				list.add(new AudioFormat(rate, 16, ch, true, false));
			}
		}
		return list;
	}

	private static boolean supportsCapture(Mixer mixer) {
		for (AudioFormat f : candidateFormats()) {
			try {
				if (mixer.isLineSupported(new DataLine.Info(TargetDataLine.class, f))) return true;
			} catch (Throwable ignored) {}
		}
		return false;
	}

	private static List<Mixer.Info> captureMixers() {
		List<Mixer.Info> out = new ArrayList<>();
		for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
			try {
				if (supportsCapture(AudioSystem.getMixer(mi))) out.add(mi);
			} catch (Throwable ignored) {}
		}
		return out;
	}

	/** Names of the input devices that can capture audio (no leading "automatic" entry). */
	public static List<String> listDevices() {
		List<String> names = new ArrayList<>();
		try {
			for (Mixer.Info mi : captureMixers()) {
				if (!names.contains(mi.getName())) names.add(mi.getName());
			}
		} catch (Throwable t) {
			DrawAndDubMod.LOGGER.warn("Could not list audio input devices: {}", t.toString());
		}
		return names;
	}

	private static int priority(String name) {
		String n = name.toLowerCase(Locale.ROOT);
		if (n.contains("default") || n.contains("pipewire")) return 0;
		if (n.contains("pulse")) return 1;
		if (n.contains("hw:") && !n.contains("plughw")) return 3;
		return 2;
	}

	// ---------------------------------------------------------------- recording

	public synchronized void start(String preferredDevice) {
		if (recording.get()) return;
		error = null;
		level = 0;
		peakOverall = 0;
		buffer = null;
		line = null;
		format = null;

		String want = preferredDevice == null ? "" : preferredDevice.trim();
		List<Mixer> mixers = new ArrayList<>(); // a null entry means "system default"
		try {
			List<Mixer.Info> all = captureMixers();
			if (!want.isEmpty()) {
				for (Mixer.Info mi : all) if (mi.getName().equals(want)) mixers.add(AudioSystem.getMixer(mi));
				if (mixers.isEmpty()) {
					String w = want.toLowerCase(Locale.ROOT);
					for (Mixer.Info mi : all) if (mi.getName().toLowerCase(Locale.ROOT).contains(w)) mixers.add(AudioSystem.getMixer(mi));
				}
				if (mixers.isEmpty()) {
					error = "Microphone \"" + want + "\" not found. Pick another one or press Refresh.";
					return;
				}
			} else {
				mixers.add(null);
				all.sort((a, b) -> Integer.compare(priority(a.getName()), priority(b.getName())));
				for (Mixer.Info mi : all) mixers.add(AudioSystem.getMixer(mi));
			}
		} catch (Throwable t) {
			error = "Audio system error: " + t.getMessage();
			DrawAndDubMod.LOGGER.warn("Mic enumeration failed", t);
			return;
		}

		Exception last = null;
		TargetDataLine opened = null;
		AudioFormat openedFormat = null;
		outer:
		for (Mixer mixer : mixers) {
			for (AudioFormat fmt : candidateFormats()) {
				try {
					DataLine.Info info = new DataLine.Info(TargetDataLine.class, fmt);
					TargetDataLine l;
					if (mixer == null) {
						if (!AudioSystem.isLineSupported(info)) continue;
						l = (TargetDataLine) AudioSystem.getLine(info);
					} else {
						if (!mixer.isLineSupported(info)) continue;
						l = (TargetDataLine) mixer.getLine(info);
					}
					l.open(fmt);
					l.start();
					opened = l;
					openedFormat = fmt;
					break outer;
				} catch (Exception e) {
					last = e;
				}
			}
		}

		if (opened == null) {
			error = "Could not open the microphone" + (last != null ? " (" + last.getMessage() + ")" : "")
					+ ". Choose another device, and check your system's microphone permissions/PipeWire input.";
			DrawAndDubMod.LOGGER.warn("Mic start failed: {}", String.valueOf(last));
			return;
		}

		line = opened;
		format = openedFormat;
		buffer = new ByteArrayOutputStream();
		final TargetDataLine l = opened;
		final ByteArrayOutputStream buf = buffer;
		recording.set(true);
		thread = new Thread(() -> {
			byte[] data = new byte[4096];
			while (recording.get()) {
				int n;
				try {
					n = l.read(data, 0, data.length);
				} catch (Exception e) {
					break;
				}
				if (n > 0) {
					synchronized (buf) { buf.write(data, 0, n); }
					int p = PcmUtil.peak(data, n);
					if (p > peakOverall) peakOverall = p;
					level = Math.max(p, (int) (level * 0.85f));
				} else if (n == 0) {
					try { Thread.sleep(5); } catch (InterruptedException ie) { break; }
				} else {
					break;
				}
			}
		}, "draw-and-dub-mic");
		thread.setDaemon(true);
		thread.start();
	}

	public synchronized short[] stop() {
		recording.set(false);
		TargetDataLine l = line;
		if (l != null) {
			try { l.stop(); } catch (Exception ignored) {}
		}
		if (thread != null) {
			try { thread.join(1000); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
			thread = null;
		}
		cleanupLine();
		level = 0;
		if (buffer == null || format == null) return new short[0];
		byte[] bytes;
		synchronized (buffer) { bytes = buffer.toByteArray(); }
		AudioFormat fmt = format;
		buffer = null;
		short[] samples = PcmUtil.toMono22050(bytes, bytes.length, (int) fmt.getSampleRate(), fmt.getChannels());
		if (samples.length == 0) {
			error = "Nothing was captured. Try another microphone.";
		} else if (peakOverall < SILENCE_PEAK) {
			error = "Recorded silence. Check the selected microphone (and that it isn't muted).";
		}
		return samples;
	}

	private void cleanupLine() {
		try { if (line != null) { line.stop(); line.close(); } } catch (Exception ignored) {}
		line = null;
	}

	public boolean isRecording() { return recording.get(); }
	public String getError() { return error; }
	/** Current input level, 0..1. */
	public float getLevel() { return Math.min(1f, level / 32768f); }
}
