package com.noahazrz.drawanddub.client;

import com.noahazrz.drawanddub.DrawAndDubMod;
import com.noahazrz.drawanddub.client.screen.SoundDubScreen;
import com.noahazrz.drawanddub.client.screen.TextureEditorScreen;
import com.noahazrz.drawanddub.lock.LockKey;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ClientActions {
	private ClientActions() {}

	/** After cancelling a screen, the same lock won't reopen it for this long. */
	private static final long COOLDOWN_MS = 5000;
	/** After cancelling, no lock at all reopens a screen for this long (lets the player get back in control). */
	private static final long GLOBAL_COOLDOWN_MS = 1500;

	private static final Map<LockKey, Long> COOLDOWNS = new ConcurrentHashMap<>();
	private static volatile long globalCooldownUntil = 0;
	private static volatile long busyUntil = 0;

	/**
	 * Called every frame by our screens while they are open (and when one is being opened).
	 * Locked sounds/actions triggered while a screen is busy (e.g. the UI click of its own buttons)
	 * must not open another screen on top of it.
	 */
	public static void heartbeat() {
		busyUntil = System.currentTimeMillis() + 400;
	}

	public static boolean isBusy() {
		return System.currentTimeMillis() < busyUntil;
	}

	/** Player cancelled the screen for {@code key}: nothing is saved/unlocked and it won't pop up again right away. */
	public static void markCancelled(LockKey key) {
		long now = System.currentTimeMillis();
		COOLDOWNS.put(key, now + COOLDOWN_MS);
		globalCooldownUntil = now + GLOBAL_COOLDOWN_MS;
	}

	public static boolean isCoolingDown(LockKey key) {
		long now = System.currentTimeMillis();
		if (now < globalCooldownUntil) return true;
		Long until = COOLDOWNS.get(key);
		if (until == null) return false;
		if (now >= until) {
			COOLDOWNS.remove(key);
			return false;
		}
		return true;
	}

	private static void markOpening() {
		busyUntil = System.currentTimeMillis() + 1500;
	}

	public static void openTextureEditor(LockKey key, String displayId) {
		if (isBusy() || isCoolingDown(key)) return;
		markOpening();
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> {
			if (mc.player != null) {
				mc.player.sendOverlayMessage(Component.translatable("message.draw_and_dub.locked_texture", displayId));
			}
			mc.setScreenAndShow(new TextureEditorScreen(null, key, displayId));
		});
	}

	public static void openSoundDub(LockKey key, String soundId) {
		Minecraft mc = Minecraft.getInstance();
		var cfg = DrawAndDubMod.config();
		boolean enabled = switch (key.kind()) {
			case SOUND_MOB -> cfg.lockMobSounds;
			case SOUND_BLOCK -> cfg.lockBlockSounds;
			case SOUND_ITEM_UI -> cfg.lockItemUiSounds;
			default -> false;
		};
		if (!enabled) return;
		if (isBusy() || isCoolingDown(key)) return;
		markOpening();
		mc.execute(() -> {
			if (mc.player != null) {
				mc.player.sendOverlayMessage(Component.translatable("message.draw_and_dub.locked_sound", soundId));
			}
			mc.setScreenAndShow(new SoundDubScreen(null, key, soundId));
		});
	}
}
