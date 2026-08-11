package com.keyconfigs.client;

import com.keyconfigs.client.gui.ProfileListScreen;
import com.keyconfigs.client.profile.ProfileManager;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class KeyConfigsClient implements ClientModInitializer {
	public static final String MOD_ID = "keyconfigs";
	private static final KeyMapping.Category CATEGORY =
			KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));

	private static KeyMapping openMenuKey;
	private static KeyMapping cycleProfileKey;

	@Override
	public void onInitializeClient() {
		// Options (and thus the registered KeyMappings) don't exist yet while entrypoints run
		// during Minecraft's own constructor, so defer profile loading until CLIENT_STARTED.
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> ProfileManager.load());

		openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key." + MOD_ID + ".open_menu",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_K,
				CATEGORY
		));

		cycleProfileKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key." + MOD_ID + ".cycle_profile",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_UNKNOWN,
				CATEGORY
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openMenuKey.consumeClick()) {
				if (client.screen == null) {
					client.setScreen(new ProfileListScreen(null));
				}
			}
			while (cycleProfileKey.consumeClick()) {
				ProfileManager.cycleToNext().ifPresent(name -> {
					if (client.player != null) {
						client.player.displayClientMessage(Component.translatable("keyconfigs.switched", name), true);
					}
				});
			}
		});
	}
}
