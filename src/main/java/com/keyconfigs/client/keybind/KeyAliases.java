package com.keyconfigs.client.keybind;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Extra searchable names for keys, so typing "tilde" finds the grave-accent key,
 * "esc" finds Escape, "lshift" finds Left Shift, and so on.
 *
 * Keys are the "short" name of an {@code InputConstants.Key} — the part after
 * {@code key.keyboard.} or {@code key.mouse.} (e.g. "grave.accent", "left.shift", "k").
 */
public final class KeyAliases {
	private static final Map<String, List<String>> ALIASES = new HashMap<>();

	static {
		put("grave.accent", "tilde", "backtick", "grave", "`", "~");
		put("escape", "esc");
		put("left.shift", "lshift", "shift");
		put("right.shift", "rshift", "shift");
		put("left.control", "lctrl", "ctrl", "control");
		put("right.control", "rctrl", "ctrl", "control");
		put("left.alt", "lalt", "alt");
		put("right.alt", "ralt", "alt", "altgr");
		put("left.command", "lmeta", "meta", "super");
		put("right.command", "rmeta", "meta", "super");
		put("space", "spacebar");
		put("enter", "return");
		put("enter2", "return");
		put("backspace", "bksp");
		put("delete", "del");
		put("insert", "ins");
		put("page.up", "pgup");
		put("page.down", "pgdn");
		put("num.lock", "numlock");
		put("caps.lock", "capslock");
		put("scroll.lock", "scrolllock");
		put("print.screen", "printscreen", "prtsc");
		put("apostrophe", "quote", "'");
		put("backslash", "\\");
		put("semicolon", ";");
		put("slash", "/");
		put("comma", ",");
		put("period", "dot", "fullstop", ".");
		put("minus", "dash", "-");
		put("equal", "equals", "=");
		put("left.bracket", "bracket", "[");
		put("right.bracket", "bracket", "]");
		put("keypad.enter", "numpadenter", "enter");
		put("keypad.plus", "numpadplus", "plus", "+");
		put("keypad.minus", "numpadminus", "-");
		put("keypad.multiply", "numpadmultiply", "*");
		put("keypad.divide", "numpaddivide", "/");
		put("keypad.decimal", "numpaddecimal", "decimal");
		put("left", "lmb", "leftclick", "mouse1");
		put("right", "rmb", "rightclick", "mouse2");
		put("middle", "mmb", "middleclick", "mouse3");
	}

	private KeyAliases() {
	}

	private static void put(String shortName, String... aliases) {
		List<String> existing = ALIASES.computeIfAbsent(shortName, ignored -> new ArrayList<>());
		for (String alias : aliases) {
			existing.add(alias.toLowerCase(Locale.ROOT));
		}
	}

	/**
	 * Appends every searchable spelling of this key to {@code out}: the short name,
	 * its dot-separated segments, the translated label and any aliases.
	 */
	public static void collect(String keyName, String translatedLabel, List<String> out) {
		String shortName = shorten(keyName);
		addLower(out, shortName);
		if (shortName.contains(".")) {
			for (String segment : shortName.split("\\.")) {
				addLower(out, segment);
			}
		}
		addLower(out, translatedLabel);

		List<String> aliases = ALIASES.get(shortName);
		if (aliases != null) {
			out.addAll(aliases);
		}
	}

	/** "key.keyboard.grave.accent" -> "grave.accent", "key.mouse.left" -> "left". */
	public static String shorten(String keyName) {
		if (keyName.startsWith("key.keyboard.")) {
			return keyName.substring("key.keyboard.".length());
		}
		if (keyName.startsWith("key.mouse.")) {
			return keyName.substring("key.mouse.".length());
		}
		return keyName;
	}

	private static void addLower(List<String> out, String value) {
		if (value == null || value.isEmpty()) {
			return;
		}
		String lower = value.toLowerCase(Locale.ROOT);
		if (!out.contains(lower)) {
			out.add(lower);
		}
	}
}
