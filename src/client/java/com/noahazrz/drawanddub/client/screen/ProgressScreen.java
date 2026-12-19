package com.noahazrz.drawanddub.client.screen;

import com.noahazrz.drawanddub.client.DrawAndDubClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ProgressScreen extends Screen {
	private final Screen parent;
	private EditBox search;
	private List<String> entries = new ArrayList<>();
	private List<String> filtered = new ArrayList<>();

	public ProgressScreen(Screen parent) {
		super(Component.translatable("screen.draw_and_dub.progress"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		buildEntries();
		search = new EditBox(this.font, this.width / 2 - 100, 30, 200, 20, Component.literal("Search"));
		search.setResponder(s -> applyFilter());
		addRenderableWidget(search);
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(this.width / 2 - 50, this.height - 30, 100, 20).build());
		applyFilter();
	}

	private void buildEntries() {
		entries.clear();
		BuiltInRegistries.BLOCK.keySet().stream().limit(200).forEach(id -> entries.add("BLOCK " + id));
		BuiltInRegistries.ITEM.keySet().stream().limit(200).forEach(id -> entries.add("ITEM " + id));
		BuiltInRegistries.ENTITY_TYPE.keySet().stream().limit(200).forEach(id -> entries.add("MOB " + id));
		BuiltInRegistries.SOUND_EVENT.keySet().stream().limit(200).forEach(id -> entries.add("SOUND " + id));
	}

	private void applyFilter() {
		String q = search == null ? "" : search.getValue().toLowerCase(Locale.ROOT);
		filtered = new ArrayList<>();
		for (String e : entries) {
			if (q.isEmpty() || e.toLowerCase(Locale.ROOT).contains(q)) filtered.add(e);
		}
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().setScreenAndShow(parent);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
		gui.fill(0, 0, this.width, this.height, 0xAA101010);
		gui.centeredText(this.font, this.title, this.width / 2, 10, 0xFFFFFFFF);
		var mgr = DrawAndDubClient.getLockManager();
		int unlocked = mgr == null ? 0 : mgr.unlockedCount();
		gui.centeredText(this.font, "Unlocked entries: " + unlocked + " (showing common registry entries)", this.width / 2, 55, 0xFFCCCCCC);
		gui.centeredText(this.font, "Tip: locked items block on use/attack; unlock by drawing/dubbing.", this.width / 2, 68, 0xFF999999);

		int y = 85;
		int max = Math.min(filtered.size(), (this.height - 120) / 10);
		for (int i = 0; i < max; i++) {
			String line = filtered.get(i);
			gui.text(this.font, line, this.width / 2 - 150, y + i * 10, 0xFFE0E0E0);
		}
		if (filtered.size() > max) {
			gui.centeredText(this.font, "... " + (filtered.size() - max) + " more (use search)", this.width / 2, y + max * 10 + 5, 0xFF888888);
		}
		super.extractRenderState(gui, mouseX, mouseY, partialTick);
	}
}
