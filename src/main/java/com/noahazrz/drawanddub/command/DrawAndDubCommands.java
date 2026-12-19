package com.noahazrz.drawanddub.command;

import com.mojang.brigadier.CommandDispatcher;
import com.noahazrz.drawanddub.DrawAndDubMod;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class DrawAndDubCommands {
	private DrawAndDubCommands() {}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("draw_and_dub")
			.then(Commands.literal("status").executes(ctx -> {
				ctx.getSource().sendSuccess(() -> Component.literal("Draw & Dub active. Config: textureSize=" + DrawAndDubMod.config().textureSize + ", threshold=" + DrawAndDubMod.config().similarityThreshold), false);
				return 1;
			}))
			.then(Commands.literal("reset").executes(ctx -> {
				ctx.getSource().sendSuccess(() -> Component.literal("Reset: delete <world>/draw_and_dub/locks.json to reset progress (singleplayer state is world-managed)."), false);
				return 1;
			}))
			.then(Commands.literal("export").executes(ctx -> {
				try {
					Path world = ctx.getSource().getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
					Path src = world.resolve("draw_and_dub");
					Path out = world.resolve("draw_and_dub_export.zip");
					exportZip(src, out);
					ctx.getSource().sendSuccess(() -> Component.literal("Exported to " + out), false);
				} catch (Exception e) {
					ctx.getSource().sendFailure(Component.literal("Export failed: " + e.getMessage()));
				}
				return 1;
			}))
		);
	}

	private static void exportZip(Path srcDir, Path outZip) throws IOException {
		Files.createDirectories(outZip.getParent());
		try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(outZip))) {
			if (!Files.exists(srcDir)) return;
			try (Stream<Path> paths = Files.walk(srcDir)) {
				for (Path p : (Iterable<Path>) paths::iterator) {
					if (Files.isDirectory(p)) continue;
					String name = srcDir.relativize(p).toString().replace('\\', '/');
					zos.putNextEntry(new ZipEntry(name));
					Files.copy(p, zos);
					zos.closeEntry();
				}
			}
		}
	}
}
