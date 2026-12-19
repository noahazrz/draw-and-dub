package com.noahazrz.drawanddub.client;

import com.noahazrz.drawanddub.DrawAndDubMod;
import com.noahazrz.drawanddub.client.screen.SoundDubScreen;
import com.noahazrz.drawanddub.client.screen.TextureEditorScreen;
import com.noahazrz.drawanddub.lock.LockKey;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class ClientActions {
	private ClientActions() {}

	public static void openTextureEditor(LockKey key, String displayId) {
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
		mc.execute(() -> {
			if (mc.player != null) {
				mc.player.sendOverlayMessage(Component.translatable("message.draw_and_dub.locked_sound", soundId));
			}
			mc.setScreenAndShow(new SoundDubScreen(null, key, soundId));
		});
	}
}
