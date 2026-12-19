package com.noahazrz.drawanddub.client.sound;

import com.noahazrz.drawanddub.DrawAndDubMod;
import com.noahazrz.drawanddub.lock.LockKey;
import com.noahazrz.drawanddub.lock.LockManager;
import com.noahazrz.drawanddub.util.Sanitize;
import com.noahazrz.drawanddub.util.WavUtil;

import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class CustomSoundManager {
	private CustomSoundManager() {}

	private static final Map<String, Path> CUSTOM = new ConcurrentHashMap<>();

	public static void register(String soundId, Path wavPath) {
		CUSTOM.put(soundId, wavPath);
	}

	/**
	 * Re-registers the recordings stored in this world (they live on disk, the map is only in memory) and
	 * drops entries of the previous world. A sound that is marked unlocked but whose WAV is gone is locked
	 * again so the game asks for a new recording.
	 */
	public static void reload(LockManager mgr) {
		CUSTOM.clear();
		if (mgr == null) return;
		for (String serialized : mgr.unlockedKeys()) {
			LockKey key;
			try {
				key = LockKey.parse(serialized);
			} catch (Exception e) {
				continue; // e.g. the "__ALL__" flag
			}
			if (!key.kind().isSound()) continue;
			Path file = mgr.soundsDir().resolve(Sanitize.fileName(key.id()) + ".wav");
			if (Files.isRegularFile(file)) {
				CUSTOM.put(key.id(), file);
			} else {
				mgr.lock(key);
			}
		}
	}

	public static boolean has(String soundId) {
		return CUSTOM.containsKey(soundId);
	}

	public static Path get(String soundId) {
		return CUSTOM.get(soundId);
	}

	public static void playIfPresent(String soundId) {
		Path p = CUSTOM.get(soundId);
		if (p == null) return;
		try {
			short[] samples = WavUtil.readWavMono(p);
			playPcm(samples, 22050);
		} catch (Exception e) {
			DrawAndDubMod.LOGGER.warn("Failed to play custom sound {}: {}", soundId, e.toString());
		}
	}

	public static void playPcm(short[] samples, int sampleRate) throws Exception {
		if (samples == null || samples.length == 0) return;
		byte[] bytes = WavUtil.toWavBytes(samples, sampleRate);
		AudioInputStream ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(bytes));
		Clip clip = AudioSystem.getClip();
		clip.open(ais);
		// Release the audio line when playback ends (otherwise lines leak and playback eventually stops working).
		clip.addLineListener(ev -> {
			if (ev.getType() == LineEvent.Type.STOP) clip.close();
		});
		clip.start();
	}
}
