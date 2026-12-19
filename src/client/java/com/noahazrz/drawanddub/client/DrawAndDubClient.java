package com.noahazrz.drawanddub.client;

import com.noahazrz.drawanddub.DrawAndDubMod;
import com.noahazrz.drawanddub.client.screen.ProgressScreen;
import com.noahazrz.drawanddub.client.sound.CustomSoundManager;
import com.noahazrz.drawanddub.lock.LockKey;
import com.noahazrz.drawanddub.lock.LockKind;
import com.noahazrz.drawanddub.lock.LockManager;
import com.noahazrz.drawanddub.lock.LockState;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionResult;

import java.nio.file.Path;

public class DrawAndDubClient implements ClientModInitializer {
	private static KeyMapping progressKey;
	private static LockManager lockManager;
	private static Path worldDir;

	@Override
	public void onInitializeClient() {
		var category = KeyMapping.Category.register(com.noahazrz.drawanddub.DrawAndDubMod.id("keybinds"));
		progressKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.draw_and_dub.progress", InputConstants.Type.KEYBOARD, InputConstants.KEY_K, category));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (progressKey.consumeClick()) {
				if (client.player != null) client.setScreenAndShow(new ProgressScreen(null));
			}
		});

		registerGateCallbacks();
		DrawAndDubMod.LOGGER.info("Draw & Dub client initialized.");
	}

	private void registerGateCallbacks() {
		UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
			if (!world.isClientSide()) return InteractionResult.PASS;
			var cfg = DrawAndDubMod.config();
			LockManager mgr = getLockManager();
			if (mgr == null) return InteractionResult.PASS;
			var block = world.getBlockState(hitResult.getBlockPos()).getBlock();
			String id = BuiltInRegistries.BLOCK.getKey(block).toString();
			LockKey key = new LockKey(LockKind.TEXTURE_BLOCK, toTextureId("block", id));
			if (LockState.isLocked(mgr, cfg, key)) {
				ClientActions.openTextureEditor(key, id);
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});

		AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
			if (!world.isClientSide()) return InteractionResult.PASS;
			var cfg = DrawAndDubMod.config();
			LockManager mgr = getLockManager();
			if (mgr == null) return InteractionResult.PASS;
			var block = world.getBlockState(pos).getBlock();
			String id = BuiltInRegistries.BLOCK.getKey(block).toString();
			LockKey key = new LockKey(LockKind.TEXTURE_BLOCK, toTextureId("block", id));
			if (LockState.isLocked(mgr, cfg, key)) {
				ClientActions.openTextureEditor(key, id);
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});

		// Item use gate: handled conservatively; if API signature differs across 26.x, this is a no-op.
		// (Block/attack gates cover the core challenge loop.)

		AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
			if (!world.isClientSide()) return InteractionResult.PASS;
			var cfg = DrawAndDubMod.config();
			LockManager mgr = getLockManager();
			if (mgr == null) return InteractionResult.PASS;
			String id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
			LockKey key = new LockKey(LockKind.TEXTURE_MOB, toEntityTextureId(id));
			if (LockState.isLocked(mgr, cfg, key)) {
				ClientActions.openTextureEditor(key, id);
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
	}

	public static String toTextureId(String kind, String itemOrBlockId) {
		String[] parts = itemOrBlockId.split(":", 2);
		String ns = parts.length > 1 ? parts[0] : "minecraft";
		String path = parts.length > 1 ? parts[1] : parts[0];
		return ns + ":textures/" + kind + "/" + path + ".png";
	}

	public static String toEntityTextureId(String entityId) {
		String[] parts = entityId.split(":", 2);
		String ns = parts.length > 1 ? parts[0] : "minecraft";
		String path = parts.length > 1 ? parts[1] : parts[0];
		return ns + ":textures/entity/" + path + ".png";
	}

	public static LockManager getLockManager() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getSingleplayerServer() != null) {
			Path save = mc.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
			if (worldDir == null || !worldDir.equals(save)) {
				worldDir = save;
				lockManager = new LockManager(worldDir);
				CustomSoundManager.reload(lockManager);
			}
			return lockManager;
		}
		if (lockManager == null) {
			worldDir = mc.gameDirectory.toPath().resolve("draw_and_dub").resolve("local");
			lockManager = new LockManager(worldDir);
			CustomSoundManager.reload(lockManager);
		}
		return lockManager;
	}

	public static Path getWorldDir() {
		getLockManager();
		return worldDir;
	}
}
