package com.noahazrz.drawanddub.client.mixin;

import com.noahazrz.drawanddub.DrawAndDubMod;
import com.noahazrz.drawanddub.client.ClientActions;
import com.noahazrz.drawanddub.client.DrawAndDubClient;
import com.noahazrz.drawanddub.client.sound.CustomSoundManager;
import com.noahazrz.drawanddub.lock.LockKey;
import com.noahazrz.drawanddub.lock.LockKind;
import com.noahazrz.drawanddub.lock.LockManager;
import com.noahazrz.drawanddub.lock.LockState;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
public class SoundEngineMixin {
	/**
	 * Gate sound playback. If the sound is locked we cancel playback and open the dub screen.
	 * If unlocked and a custom recording exists, we play it via our custom manager (best-effort)
	 * and still cancel the vanilla instance to avoid double audio.
	 */
	@Inject(method = "play", at = @At("HEAD"), cancellable = true)
	private void drawanddub$gateSound(SoundInstance instance, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
		if (instance == null || instance.getIdentifier() == null) return;
		String soundId = instance.getIdentifier().toString();
		var cfg = DrawAndDubMod.config();
		LockManager mgr = DrawAndDubClient.getLockManager();
		if (mgr == null) return;

		// Heuristic category mapping by path
		LockKind kind = guessKind(soundId);
		if (!LockState.isKindEnabled(cfg, kind)) return;
		LockKey key = new LockKey(kind, soundId);

		if (LockState.isLocked(mgr, cfg, key)) {
			// A Draw & Dub screen is open (or opening): its own button clicks (ui.button.click) are locked sounds
			// too and must not spawn another screen on top of it. Let vanilla play them.
			if (ClientActions.isBusy()) return;
			cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
			ClientActions.openSoundDub(key, soundId);
			return;
		}

		// If unlocked and we have a custom recording, play it instead.
		if (CustomSoundManager.has(soundId)) {
			CustomSoundManager.playIfPresent(soundId);
			cir.setReturnValue(SoundEngine.PlayResult.STARTED);
		}
	}

	private static LockKind guessKind(String soundId) {
		String s = soundId.toLowerCase();
		if (s.contains(".step") || s.contains(".break") || s.contains(".place") || s.contains(".hit") || s.contains("block.")) {
			return LockKind.SOUND_BLOCK;
		}
		if (s.contains("ui.") || s.contains("item.")) {
			return LockKind.SOUND_ITEM_UI;
		}
		// default to mob/entity
		return LockKind.SOUND_MOB;
	}
}
