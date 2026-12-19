package com.noahazrz.drawanddub.util;

import com.noahazrz.drawanddub.lock.LockKey;
import com.noahazrz.drawanddub.lock.LockKind;

public final class IdUtil {
	private IdUtil() {}

	public static LockKey blockTexture(String blockId) {
		// blockId like minecraft:stone
		String[] parts = split(blockId);
		return new LockKey(LockKind.TEXTURE_BLOCK, parts[0] + ":textures/block/" + parts[1] + ".png");
	}

	public static LockKey itemTexture(String itemId) {
		String[] parts = split(itemId);
		return new LockKey(LockKind.TEXTURE_ITEM, parts[0] + ":textures/item/" + parts[1] + ".png");
	}

	public static LockKey mobTexture(String entityTypeId) {
		String[] parts = split(entityTypeId);
		// common default path; some mobs differ but this is the base case
		return new LockKey(LockKind.TEXTURE_MOB, parts[0] + ":textures/entity/" + parts[1] + ".png");
	}

	public static LockKey sound(LockKind kind, String soundId) {
		return new LockKey(kind, soundId);
	}

	public static String[] split(String id) {
		if (id == null) return new String[]{"minecraft", "unknown"};
		int idx = id.indexOf(':');
		if (idx < 0) return new String[]{"minecraft", id};
		return new String[]{id.substring(0, idx), id.substring(idx + 1)};
	}

	public static String texturePathToAssetPath(String texId) {
		// texId stored as namespace:textures/...
		int idx = texId.indexOf(':');
		if (idx < 0) return "minecraft/" + texId;
		return texId.substring(0, idx) + "/" + texId.substring(idx + 1);
	}
}
