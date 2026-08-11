package com.keyconfigs.client.profile;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A named set of keybindings. {@code bindings} maps a KeyBinding's translation
 * key (e.g. "key.forward", or a mod's "key.somemod.dash") to the translation key
 * of the physical key/button it should be bound to (e.g. "key.keyboard.w").
 */
public final class KeybindProfile {
	private String name;
	private final Map<String, String> bindings;

	public KeybindProfile(String name) {
		this.name = name;
		this.bindings = new LinkedHashMap<>();
	}

	public KeybindProfile(String name, Map<String, String> bindings) {
		this.name = name;
		this.bindings = new LinkedHashMap<>(bindings);
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public Map<String, String> getBindings() {
		return bindings;
	}

	public void put(String keyBindingId, String boundKeyTranslationKey) {
		bindings.put(keyBindingId, boundKeyTranslationKey);
	}
}
