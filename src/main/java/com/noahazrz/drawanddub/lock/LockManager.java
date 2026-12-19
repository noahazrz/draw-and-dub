package com.noahazrz.drawanddub.lock;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.noahazrz.drawanddub.DrawAndDubMod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Per-world lock state. Stores which keys have been unlocked.
 * Locked-by-default model: a key is locked unless present in unlocked set.
 */
public class LockManager {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private final Path file;
	private final Set<String> unlocked = new LinkedHashSet<>();

	public LockManager(Path worldDir) {
		this.file = worldDir.resolve("draw_and_dub").resolve("locks.json");
		load();
	}

	public synchronized boolean isUnlocked(LockKey key) {
		return unlocked.contains(key.serialized());
	}

	public synchronized boolean isLocked(LockKey key) {
		return !isUnlocked(key);
	}

	public synchronized void unlock(LockKey key) {
		if (unlocked.add(key.serialized())) {
			save();
		}
	}

	public synchronized void lock(LockKey key) {
		if (unlocked.remove(key.serialized())) {
			save();
		}
	}

	public synchronized void unlockAll() {
		// mark special sentinel not used; instead we clear "locked" concept by tracking all known? 
		// Simpler: keep a flag. But for export/progress we need explicit entries.
		// We'll set a flag via a special key.
		unlocked.add("__ALL__");
		save();
	}

	public synchronized void resetAll() {
		unlocked.clear();
		save();
	}

	public synchronized boolean isAllUnlocked() {
		return unlocked.contains("__ALL__");
	}

	public synchronized Set<String> unlockedKeys() {
		return Collections.unmodifiableSet(new LinkedHashSet<>(unlocked));
	}

	public synchronized int unlockedCount() {
		int c = 0;
		for (String s : unlocked) if (!"__ALL__".equals(s)) c++;
		return c;
	}

	private void load() {
		if (!Files.exists(file)) return;
		try {
			Set<String> data = GSON.fromJson(Files.readString(file), new TypeToken<Set<String>>(){}.getType());
			if (data != null) {
				unlocked.clear();
				unlocked.addAll(data);
			}
		} catch (Exception e) {
			DrawAndDubMod.LOGGER.warn("Failed to load locks: {}", e.toString());
		}
	}

	private synchronized void save() {
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(unlocked));
		} catch (IOException e) {
			DrawAndDubMod.LOGGER.warn("Failed to save locks: {}", e.toString());
		}
	}

	public Path worldDir() {
		return file.getParent().getParent();
	}

	public Path texturesDir() {
		return file.getParent().resolve("textures");
	}

	public Path soundsDir() {
		return file.getParent().resolve("sounds");
	}
}
