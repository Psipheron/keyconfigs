package com.keyconfigs.client.keybind;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * An immutable snapshot of one {@link KeyMapping} plus everything the UI needs to
 * render and search it: translated label, category, bound key and conflict partners.
 *
 * <p>Snapshots are rebuilt after any rebind/reset so the screen never reads stale state.
 */
public final class KeybindSnapshot {
	private final KeyMapping mapping;
	private final String name;
	private final String rawName;
	private final String categoryLabel;
	private final InputConstants.Key key;
	private final String keyLabel;
	private final String keyName;
	private final List<String> searchFields;
	private List<KeybindSnapshot> conflicts = List.of();

	KeybindSnapshot(KeyMapping mapping) {
		this.mapping = mapping;
		this.rawName = mapping.getName();
		this.name = I18n.get(rawName);
		this.categoryLabel = mapping.getCategory().label().getString();
		// KeyMapping has no public getKey() in 26.3; saveString() is the name of the
		// bound key (e.g. "key.keyboard.k"), which getKey() resolves back to the canonical Key.
		this.key = InputConstants.getKey(mapping.saveString());
		this.keyLabel = mapping.getTranslatedKeyMessage().getString();
		this.keyName = key.getName();

		List<String> fields = new ArrayList<>();
		fields.add(name.toLowerCase(java.util.Locale.ROOT));
		for (String word : FuzzyMatcher.words(name)) {
			fields.add(word);
		}
		fields.add(rawName.toLowerCase(java.util.Locale.ROOT));
		fields.add(categoryLabel.toLowerCase(java.util.Locale.ROOT));

		List<String> keyFields = new ArrayList<>();
		if (!mapping.isUnbound()) {
			KeyAliases.collect(keyName, keyLabel, keyFields);
		}
		fields.addAll(keyFields);

		this.searchFields = List.copyOf(fields);
	}

	public KeyMapping mapping() {
		return mapping;
	}

	public String name() {
		return name;
	}

	public String rawName() {
		return rawName;
	}

	public String categoryLabel() {
		return categoryLabel;
	}

	public InputConstants.Key key() {
		return key;
	}

	public String keyLabel() {
		return keyLabel;
	}

	public String keyName() {
		return keyName;
	}

	public boolean isUnbound() {
		return mapping.isUnbound();
	}

	public boolean isDefault() {
		return mapping.isDefault();
	}

	public List<String> searchFields() {
		return searchFields;
	}

	public List<KeybindSnapshot> conflicts() {
		return conflicts;
	}

	void setConflicts(List<KeybindSnapshot> conflicts) {
		this.conflicts = conflicts;
	}

	public boolean hasConflict() {
		return !conflicts.isEmpty();
	}

	/**
	 * Snapshots every registered KeyMapping (vanilla and mod-added) and links each one
	 * to the other bindings sharing the same physical key.
	 */
	public static List<KeybindSnapshot> captureAll() {
		KeyMapping[] mappings = Minecraft.getInstance().options.keyMappings;
		List<KeybindSnapshot> snapshots = new ArrayList<>(mappings.length);
		for (KeyMapping mapping : mappings) {
			snapshots.add(new KeybindSnapshot(mapping));
		}

		// Group bound (non-UNKNOWN) snapshots by their key.
		Map<InputConstants.Key, List<KeybindSnapshot>> byKey = new LinkedHashMap<>();
		for (KeybindSnapshot snapshot : snapshots) {
			if (snapshot.isUnbound()) {
				continue;
			}
			byKey.computeIfAbsent(snapshot.key(), ignored -> new ArrayList<>()).add(snapshot);
		}
		for (List<KeybindSnapshot> group : byKey.values()) {
			if (group.size() < 2) {
				continue;
			}
			for (KeybindSnapshot snapshot : group) {
				List<KeybindSnapshot> others = new ArrayList<>(group);
				others.remove(snapshot);
				snapshot.setConflicts(List.copyOf(others));
			}
		}

		snapshots.sort(Comparator
				.comparing(KeybindSnapshot::hasConflict).reversed()
				.thenComparing(KeybindSnapshot::categoryLabel, String.CASE_INSENSITIVE_ORDER)
				.thenComparing(KeybindSnapshot::name, String.CASE_INSENSITIVE_ORDER));
		return snapshots;
	}

	/** Distinct keys that are bound to more than one action, in display order. */
	public static List<ConflictGroup> conflictGroups(List<KeybindSnapshot> snapshots) {
		Map<InputConstants.Key, List<KeybindSnapshot>> byKey = new LinkedHashMap<>();
		for (KeybindSnapshot snapshot : snapshots) {
			if (snapshot.isUnbound() || !snapshot.hasConflict()) {
				continue;
			}
			byKey.computeIfAbsent(snapshot.key(), ignored -> new ArrayList<>()).add(snapshot);
		}

		List<ConflictGroup> groups = new ArrayList<>();
		for (List<KeybindSnapshot> members : byKey.values()) {
			groups.add(new ConflictGroup(members.get(0).keyLabel(), List.copyOf(members)));
		}
		groups.sort(Comparator.comparing(ConflictGroup::keyLabel, String.CASE_INSENSITIVE_ORDER));
		return groups;
	}

	/** All bindings that share one physical key. */
	public record ConflictGroup(String keyLabel, List<KeybindSnapshot> members) {
	}
}
