package com.keyconfigs.client.gui;

import com.keyconfigs.client.profile.ProfileManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Lists saved keybind profiles and lets the player activate, rename, duplicate-capture, or delete them. */
public final class ProfileListScreen extends Screen {
	private static final int ROW_HEIGHT = 24;

	private final Screen parent;

	public ProfileListScreen(Screen parent) {
		super(Component.translatable("keyconfigs.screen.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		List<String> names = ProfileManager.getProfiles().keySet().stream().toList();
		String active = ProfileManager.getActiveProfileName().orElse(null);

		int top = 40;
		int listWidth = 280;
		int left = width / 2 - listWidth / 2;

		for (int i = 0; i < names.size(); i++) {
			String name = names.get(i);
			int y = top + i * ROW_HEIGHT;
			boolean isActive = name.equals(active);

			Component label = isActive
					? Component.literal("> " + name + " <")
					: Component.literal(name);

			addRenderableWidget(Button.builder(label, button -> {
						ProfileManager.apply(name);
						reload();
					})
					.bounds(left, y, 180, 20)
					.build());

			addRenderableWidget(Button.builder(Component.literal("Rename"), button -> {
						minecraft.setScreen(new NameInputScreen(this, Component.translatable("keyconfigs.screen.rename"), name,
								newName -> ProfileManager.rename(name, newName)));
					})
					.bounds(left + 184, y, 55, 20)
					.build());

			addRenderableWidget(Button.builder(Component.literal("Delete"), button -> {
						minecraft.setScreen(new ConfirmScreen(
								confirmed -> {
									if (confirmed) {
										ProfileManager.delete(name);
									}
									reload();
								},
								Component.translatable("keyconfigs.screen.delete_title"),
								Component.translatable("keyconfigs.screen.delete_message", name)));
					})
					.bounds(left + 242, y, 55, 20)
					.build());
		}

		int bottom = top + Math.max(names.size(), 1) * ROW_HEIGHT + 16;

		addRenderableWidget(Button.builder(Component.translatable("keyconfigs.screen.save_current"), button -> {
					minecraft.setScreen(new NameInputScreen(this, Component.translatable("keyconfigs.screen.save_current"), "",
							newName -> ProfileManager.captureAndSave(newName)));
				})
				.bounds(left, bottom, listWidth, 20)
				.build());

		addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
				.bounds(left, bottom + 28, listWidth, 20)
				.build());
	}

	private void reload() {
		minecraft.setScreen(new ProfileListScreen(parent));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(guiGraphicsExtractor, mouseX, mouseY, partialTick);
		guiGraphicsExtractor.centeredText(font, title, width / 2, 15, 0xFFFFFF);
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}
}
