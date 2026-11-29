package com.keyconfigs.client;

import com.keyconfigs.client.gui.ProfileListScreen;
import com.keyconfigs.client.keybind.KeybindManagerScreen;
import com.keyconfigs.client.profile.ProfileManager;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class KeyConfigsClient implements ClientModInitializer {
	public static final String MOD_ID = "keyconfigs";
	private static final KeyMapping.Category CATEGORY =
			KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));

	private static KeyMapping openMenuKey;
	private static KeyMapping cycleProfileKey;
	private static KeyMapping openProfilesKey;

	@Override
	public void onInitializeClient() {
		// Options (and thus the registered KeyMappings) don't exist yet while entrypoints run
		// during Minecraft's own constructor, so defer profile loading until CLIENT_STARTED.
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> ProfileManager.load());

		openMenuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key." + MOD_ID + ".open_menu",
				InputConstants.KEY_K,
				CATEGORY
		));

		openProfilesKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key." + MOD_ID + ".open_profiles",
				InputConstants.UNKNOWN.getValue(),
				CATEGORY
		));

		cycleProfileKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key." + MOD_ID + ".cycle_profile",
				InputConstants.UNKNOWN.getValue(),
				CATEGORY
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openMenuKey.consumeClick()) {
				if (client.gui.screen() == null) {
					client.gui.setScreen(new KeybindManagerScreen(null));
				}
			}
			while (openProfilesKey.consumeClick()) {
				if (client.gui.screen() == null) {
					client.gui.setScreen(new ProfileListScreen(null));
				}
			}
			while (cycleProfileKey.consumeClick()) {
				ProfileManager.cycleToNext().ifPresent(name -> {
					if (client.player != null) {
						client.player.sendOverlayMessage(Component.translatable("keyconfigs.switched", name));
					}
				});
			}
		});
	}
}
