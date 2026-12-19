package com.noahazrz.drawanddub.lock;

import com.noahazrz.drawanddub.config.DrawAndDubConfig;

/** Runtime helper to decide if a kind is currently enforced. */
public final class LockState {
	private LockState() {}

	public static boolean isKindEnabled(DrawAndDubConfig cfg, LockKind kind) {
		return switch (kind) {
			case TEXTURE_BLOCK -> cfg.lockBlocks;
			case TEXTURE_ITEM -> cfg.lockItems;
			case TEXTURE_MOB -> cfg.lockMobs;
			case SOUND_MOB -> cfg.lockMobSounds;
			case SOUND_BLOCK -> cfg.lockBlockSounds;
			case SOUND_ITEM_UI -> cfg.lockItemUiSounds;
		};
	}

	public static boolean isLocked(LockManager manager, DrawAndDubConfig cfg, LockKey key) {
		if (manager == null) return false;
		if (!isKindEnabled(cfg, key.kind())) return false;
		if (manager.isAllUnlocked()) return false;
		return manager.isLocked(key);
	}
}
