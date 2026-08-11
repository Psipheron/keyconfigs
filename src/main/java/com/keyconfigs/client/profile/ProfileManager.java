package com.keyconfigs.client.profile;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Loads/saves named {@link KeybindProfile}s under the config directory and applies
 * a profile's bindings onto {@link Minecraft}'s live KeyMapping registry
 * (which includes every KeyMapping any mod has registered, not just vanilla's).
 */
public final class ProfileManager {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path CONFIG_DIR = FabricLoader.getInstance().getConfigDir().resolve("keyconfigs");
	private static final Path PROFILES_DIR = CONFIG_DIR.resolve("profiles");
	private static final Path STATE_FILE = CONFIG_DIR.resolve("state.json");

	private static final Map<String, KeybindProfile> PROFILES = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
	private static String activeProfileName = null;

	private ProfileManager() {
	}

	public static void load() {
		PROFILES.clear();
		try {
			Files.createDirectories(PROFILES_DIR);
			try (var stream = Files.list(PROFILES_DIR)) {
				stream.filter(p -> p.toString().endsWith(".json")).forEach(ProfileManager::loadProfileFile);
			}
		} catch (IOException e) {
			throw new RuntimeException("Failed to load keyconfigs profiles", e);
		}

		activeProfileName = readState().orElse(null);

		if (PROFILES.isEmpty()) {
			KeybindProfile defaults = captureCurrentBindings("Default");
			save(defaults);
			activeProfileName = "Default";
			writeState();
		}
	}

	private static void loadProfileFile(Path file) {
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			KeybindProfile profile = GSON.fromJson(reader, KeybindProfile.class);
			if (profile != null && profile.getName() != null) {
				PROFILES.put(profile.getName(), profile);
			}
		} catch (IOException e) {
			throw new RuntimeException("Failed to read profile " + file, e);
		}
	}

	public static Map<String, KeybindProfile> getProfiles() {
		return PROFILES;
	}

	public static Optional<String> getActiveProfileName() {
		return Optional.ofNullable(activeProfileName);
	}

	public static void save(KeybindProfile profile) {
		PROFILES.put(profile.getName(), profile);
		Path file = fileFor(profile.getName());
		try {
			Files.createDirectories(PROFILES_DIR);
			try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
				GSON.toJson(profile, writer);
			}
		} catch (IOException e) {
			throw new RuntimeException("Failed to save profile " + profile.getName(), e);
		}
	}

	public static void delete(String name) {
		PROFILES.remove(name);
		try {
			Files.deleteIfExists(fileFor(name));
		} catch (IOException e) {
			throw new RuntimeException("Failed to delete profile " + name, e);
		}
		if (name.equals(activeProfileName)) {
			activeProfileName = null;
			writeState();
		}
	}

	public static void rename(String oldName, String newName) {
		KeybindProfile profile = PROFILES.get(oldName);
		if (profile == null || newName.isBlank() || PROFILES.containsKey(newName)) {
			return;
		}
		delete(oldName);
		profile.setName(newName);
		save(profile);
		if (oldName.equals(activeProfileName)) {
			activeProfileName = newName;
			writeState();
		}
	}

	private static Path fileFor(String name) {
		String sanitized = name.replaceAll("[^a-zA-Z0-9-_ ]", "_").trim();
		return PROFILES_DIR.resolve(sanitized + ".json");
	}

	/** Builds a profile snapshot of every currently bound key, vanilla and mod-registered alike. */
	public static KeybindProfile captureCurrentBindings(String name) {
		KeybindProfile profile = new KeybindProfile(name);
		for (KeyMapping binding : Minecraft.getInstance().options.keyMappings) {
			profile.put(binding.getName(), binding.saveString());
		}
		return profile;
	}

	/** Overwrites (or creates) a profile with the current live keybindings. */
	public static void captureAndSave(String name) {
		save(captureCurrentBindings(name));
	}

	/** Applies a saved profile's bindings onto every registered KeyMapping and persists to options.txt. */
	public static boolean apply(String name) {
		KeybindProfile profile = PROFILES.get(name);
		if (profile == null) {
			return false;
		}

		Map<String, String> bindings = profile.getBindings();
		for (KeyMapping binding : Minecraft.getInstance().options.keyMappings) {
			String boundKey = bindings.get(binding.getName());
			if (boundKey != null) {
				binding.setKey(InputConstants.getKey(boundKey));
			}
		}
		KeyMapping.resetMapping();
		Minecraft.getInstance().options.save();

		activeProfileName = name;
		writeState();
		return true;
	}

	/** Switches to the next saved profile after the currently active one, wrapping around. */
	public static Optional<String> cycleToNext() {
		if (PROFILES.isEmpty()) {
			return Optional.empty();
		}
		var names = PROFILES.keySet().stream().toList();
		int currentIndex = activeProfileName == null ? -1 : names.indexOf(activeProfileName);
		String next = names.get((currentIndex + 1) % names.size());
		apply(next);
		return Optional.of(next);
	}

	private static Optional<String> readState() {
		if (!Files.exists(STATE_FILE)) {
			return Optional.empty();
		}
		try (Reader reader = Files.newBufferedReader(STATE_FILE, StandardCharsets.UTF_8)) {
			Map<String, String> state = GSON.fromJson(reader, new TypeToken<LinkedHashMap<String, String>>() {
			}.getType());
			return Optional.ofNullable(state == null ? null : state.get("activeProfile"));
		} catch (IOException e) {
			return Optional.empty();
		}
	}

	private static void writeState() {
		try {
			Files.createDirectories(CONFIG_DIR);
			try (Writer writer = Files.newBufferedWriter(STATE_FILE, StandardCharsets.UTF_8)) {
				Map<String, String> state = new LinkedHashMap<>();
				if (activeProfileName != null) {
					state.put("activeProfile", activeProfileName);
				}
				GSON.toJson(state, writer);
			}
		} catch (IOException e) {
			throw new RuntimeException("Failed to write keyconfigs state", e);
		}
	}
}
