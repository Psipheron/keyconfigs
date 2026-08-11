package com.keyconfigs.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** Minimal text-entry screen used for naming/renaming a profile. */
public final class NameInputScreen extends Screen {
	private final Screen parent;
	private final String initialValue;
	private final Consumer<String> onConfirm;
	private EditBox nameField;

	public NameInputScreen(Screen parent, Component title, String initialValue, Consumer<String> onConfirm) {
		super(title);
		this.parent = parent;
		this.initialValue = initialValue;
		this.onConfirm = onConfirm;
	}

	@Override
	protected void init() {
		nameField = new EditBox(font, width / 2 - 100, height / 2 - 30, 200, 20, Component.literal("Profile name"));
		nameField.setMaxLength(48);
		nameField.setValue(initialValue);
		addRenderableWidget(nameField);
		setInitialFocus(nameField);

		addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> confirm())
				.bounds(width / 2 - 100, height / 2, 95, 20)
				.build());

		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
				.bounds(width / 2 + 5, height / 2, 95, 20)
				.build());
	}

	private void confirm() {
		String value = nameField.getValue().trim();
		if (!value.isEmpty()) {
			onConfirm.accept(value);
		}
		onClose();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == 257 || event.key() == 335) { // GLFW_KEY_ENTER / KEY_KP_ENTER
			confirm();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(guiGraphicsExtractor, mouseX, mouseY, partialTick);
		guiGraphicsExtractor.centeredText(font, title, width / 2, height / 2 - 45, 0xFFFFFF);
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}
}
