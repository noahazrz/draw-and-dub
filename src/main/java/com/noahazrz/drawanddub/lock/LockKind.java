package com.noahazrz.drawanddub.lock;

public enum LockKind {
	TEXTURE_BLOCK,
	TEXTURE_ITEM,
	TEXTURE_MOB,
	SOUND_MOB,
	SOUND_BLOCK,
	SOUND_ITEM_UI;

	public boolean isTexture() {
		return this == TEXTURE_BLOCK || this == TEXTURE_ITEM || this == TEXTURE_MOB;
	}

	public boolean isSound() {
		return !isTexture();
	}
}
