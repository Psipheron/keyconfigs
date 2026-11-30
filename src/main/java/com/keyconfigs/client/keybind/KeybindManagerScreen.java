package com.keyconfigs.client.keybind;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The Keybind Manager: a fuzzy-searchable list of every registered keybinding
 * (vanilla and mod-added) with conflict detection.
 *
 * <p>Search matches action names and the keys they are bound to, so typing {@code k}
 * finds everything bound to K, {@code tilde} finds the grave-accent bindings, and a
 * typo like {@code spritn} still finds "Sprint" via Levenshtein distance.
 *
 * <p>Bindings that share a key are grouped under a "Conflicts" header, marked red, and
 * summarised in the footer count.
 */
public final class KeybindManagerScreen extends Screen {
	private static final int HEADER_Y = 6;
	private static final int SEARCH_Y = 30;
	private static final int SEARCH_HEIGHT = 20;
	private static final int FOOTER_HEIGHT = 44;
	private static final long MOUSE_CAPTURE_GUARD_MS = 100L;

	private final Screen parent;

	private String query = "";
	private boolean conflictsOnly;

	private List<KeybindSnapshot> allSnapshots = List.of();
	private List<KeybindSnapshot> visibleSnapshots = List.of();
	private List<KeybindSnapshot.ConflictGroup> conflictGroups = List.of();

	private EditBox searchBox;
	private Checkbox conflictsToggle;
	private KeybindList list;
	private int listTop = SEARCH_Y + SEARCH_HEIGHT + 4;

	/** Binding awaiting a key press, or null when not capturing. */
	private KeybindSnapshot pendingRebind;
	/** Raw (untranslated) mapping name — unique, unlike the display label. */
	private String pendingRebindId;
	private long rebindStartedAt;

	public KeybindManagerScreen(Screen parent) {
		super(Component.translatable("keyconfigs.keybinds.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		allSnapshots = KeybindSnapshot.captureAll();

		addSearchBox();
		addConflictsToggle();
		addList();
		addFooterButtons();

		refreshResults();

		if (pendingRebind == null) {
			setInitialFocus(searchBox);
		} else {
			setInitialFocus(list);
		}
	}

	private void addSearchBox() {
		int available = Math.max(140, width - 40);
		int searchWidth = Math.min(240, available * 2 / 3);
		int x = width / 2 - searchWidth / 2 + 12;
		searchBox = new EditBox(font, x, SEARCH_Y, searchWidth, SEARCH_HEIGHT,
				Component.translatable("keyconfigs.keybinds.search"));
		searchBox.setMaxLength(64);
		searchBox.setHint(Component.translatable("keyconfigs.keybinds.search_hint")
				.withStyle(ChatFormatting.DARK_GRAY));
		searchBox.setValue(query);
		searchBox.setResponder(value -> {
			query = value;
			refreshResults();
		});
		addRenderableWidget(searchBox);
	}

	private void addConflictsToggle() {
		// Sits to the right of the search box, sharing the same row.
		int x = searchBox.getX() + searchBox.getWidth() + 8;
		int maxWidth = Math.max(60, width - x - 8);
		conflictsToggle = Checkbox.builder(Component.translatable("keyconfigs.keybinds.conflicts_only"), font)
				.pos(x, SEARCH_Y + 3)
				.maxWidth(maxWidth)
				.selected(conflictsOnly)
				.onValueChange((checkbox, selected) -> {
					conflictsOnly = selected;
					refreshResults();
				})
				.build();
		addRenderableWidget(conflictsToggle);
		listTop = SEARCH_Y + SEARCH_HEIGHT + 6;
	}

	private void addList() {
		int listHeight = Math.max(40, height - listTop - FOOTER_HEIGHT);
		list = new KeybindList(minecraft, width, listHeight, listTop,
				this::beginRebind, this::resetToDefault);
		addRenderableWidget(list);
	}

	private void addFooterButtons() {
		int y = height - FOOTER_HEIGHT + 12;
		int buttonWidth = 120;
		int gap = 8;
		int totalWidth = buttonWidth * 2 + gap;
		int x = width / 2 - totalWidth / 2;

		addRenderableWidget(Button.builder(Component.translatable("keyconfigs.keybinds.profiles"),
						button -> minecraft.gui.setScreen(new com.keyconfigs.client.gui.ProfileListScreen(this)))
				.bounds(x, y, buttonWidth, 20)
				.build());

		addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
				.bounds(x + buttonWidth + gap, y, buttonWidth, 20)
				.build());
	}

	// ---------------------------------------------------------------- filtering

	private void refreshResults() {
		if (list == null) {
			return;
		}

		conflictGroups = KeybindSnapshot.conflictGroups(allSnapshots);
		FuzzyMatcher.Query compiled = new FuzzyMatcher.Query(query);

		List<Scored> scored = new ArrayList<>();
		for (KeybindSnapshot snapshot : allSnapshots) {
			if (conflictsOnly && !snapshot.hasConflict()) {
				continue;
			}
			int score = compiled.scoreFields(snapshot.searchFields().toArray(new String[0]));
			if (score == FuzzyMatcher.NO_MATCH) {
				continue;
			}
			scored.add(new Scored(snapshot, score));
		}

		scored.sort(Comparator
				.comparingInt(Scored::score)
				.thenComparing(scoredEntry -> scoredEntry.snapshot().hasConflict() ? 0 : 1)
				.thenComparing(entry -> entry.snapshot().categoryLabel(), String.CASE_INSENSITIVE_ORDER)
				.thenComparing(entry -> entry.snapshot().name(), String.CASE_INSENSITIVE_ORDER));

		visibleSnapshots = scored.stream().map(Scored::snapshot).toList();

		rebuildRows(compiled.isEmpty());
	}

	private void rebuildRows(boolean unfiltered) {
		list.clearRows();
		list.setPendingRebind(pendingRebindId);

		if (unfiltered && !conflictsOnly) {
			if (!conflictGroups.isEmpty()) {
				list.addHeader(Component.translatable("keyconfigs.keybinds.conflicts_header", conflictGroups.size()));
				for (KeybindSnapshot.ConflictGroup group : conflictGroups) {
					list.addHeader(Component.literal("• " + group.keyLabel() + " — "
							+ group.members().size() + " bindings"));
					for (KeybindSnapshot member : group.members()) {
						list.addBinding(member);
					}
				}
				// Everything below this caption is non-conflicting.
				int cleanCount = allSnapshots.size() - conflictMemberCount();
				list.addHeader(Component.translatable("keyconfigs.keybinds.all_header", cleanCount));
			}
			// Non-conflicting rows only, since conflicts were already listed above.
			for (KeybindSnapshot snapshot : visibleSnapshots) {
				if (!snapshot.hasConflict()) {
					list.addBinding(snapshot);
				}
			}
			return;
		}

		if (conflictsOnly) {
			for (KeybindSnapshot.ConflictGroup group : conflictGroups) {
				List<KeybindSnapshot> matching = new ArrayList<>();
				for (KeybindSnapshot member : group.members()) {
					if (visibleSnapshots.contains(member)) {
						matching.add(member);
					}
				}
				if (matching.isEmpty()) {
					continue;
				}
				list.addHeader(Component.literal("• " + group.keyLabel() + " — "
						+ group.members().size() + " bindings"));
				for (KeybindSnapshot member : matching) {
					list.addBinding(member);
				}
			}
			if (list.children().isEmpty()) {
				list.addHeader(Component.translatable("keyconfigs.keybinds.no_conflicts")
						.withStyle(ChatFormatting.GREEN));
			}
			return;
		}

		if (visibleSnapshots.isEmpty()) {
			list.addHeader(Component.translatable("keyconfigs.keybinds.no_results")
					.withStyle(ChatFormatting.GRAY));
			return;
		}
		for (KeybindSnapshot snapshot : visibleSnapshots) {
			list.addBinding(snapshot);
		}
	}

	// ----------------------------------------------------------------- rebinding

	private void beginRebind(KeybindSnapshot snapshot) {
		pendingRebind = snapshot;
		pendingRebindId = snapshot.rawName();
		rebindStartedAt = Util.getMillis();
		clearFocus();
		list.setPendingRebind(pendingRebindId);
	}

	private void cancelRebind() {
		pendingRebind = null;
		pendingRebindId = null;
		list.setPendingRebind(null);
		setFocused(searchBox);
	}

	private void resetToDefault(KeybindSnapshot snapshot) {
		KeyMapping mapping = snapshot.mapping();
		mapping.setKey(mapping.getDefaultKey());
		persistBindings();
		reloadAfterChange();
	}

	private void applyCapturedKey(InputConstants.Key key) {
		KeybindSnapshot snapshot = pendingRebind;
		if (snapshot == null) {
			return;
		}
		snapshot.mapping().setKey(key);
		pendingRebind = null;
		pendingRebindId = null;
		persistBindings();
		reloadAfterChange();
	}

	private void persistBindings() {
		KeyMapping.resetMapping();
		minecraft.options.save();
	}

	private void reloadAfterChange() {
		allSnapshots = KeybindSnapshot.captureAll();
		list.setPendingRebind(null);
		refreshResults();
		setFocused(searchBox);
	}

	/** How many bindings participate in at least one conflict. */
	private int conflictMemberCount() {
		int count = 0;
		for (KeybindSnapshot.ConflictGroup group : conflictGroups) {
			count += group.members().size();
		}
		return count;
	}

	// -------------------------------------------------------------------- input

	@Override
	public boolean shouldCloseOnEsc() {
		// Esc cancels an in-progress capture instead of closing the screen.
		return pendingRebind == null;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (pendingRebind != null) {
			if (event.isEscape()) {
				cancelRebind();
			} else {
				applyCapturedKey(InputConstants.getKey(event));
			}
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (pendingRebind != null) {
			// Ignore the very click that started the capture.
			if (Util.getMillis() - rebindStartedAt <= MOUSE_CAPTURE_GUARD_MS) {
				return true;
			}
			// A click inside the list binds that mouse button; anywhere else cancels the
			// capture without also activating the widget underneath.
			if (list != null && list.isMouseOver(event.x(), event.y())) {
				applyCapturedKey(InputConstants.Type.MOUSE.getOrCreate(event.button()));
			} else {
				cancelRebind();
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	// ----------------------------------------------------------------- render

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		drawPanel(graphics);
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);

		graphics.centeredText(font, title, width / 2, HEADER_Y, 0xFFFFFFFF);

		Component summary = summaryText();
		graphics.centeredText(font, summary, width / 2, HEADER_Y + 12, summaryColor());

		if (pendingRebind != null) {
			Component prompt = Component.translatable("keyconfigs.keybinds.press_key", pendingRebind.name())
					.withStyle(ChatFormatting.YELLOW);
			graphics.centeredText(font, prompt, width / 2, height - FOOTER_HEIGHT + 2, 0xFFFFE070);
		}
	}

	/** Translucent card behind the scrollable list so rows stay readable over the world. */
	private void drawPanel(GuiGraphicsExtractor graphics) {
		int left = width / 2 - Math.min(560, width - 40) / 2 - 6;
		int right = width / 2 + Math.min(560, width - 40) / 2 + 6;
		int bottom = height - FOOTER_HEIGHT - 2;
		graphics.fill(left, listTop - 4, right, bottom, 0x90000000);
	}

	private Component summaryText() {
		int conflictCount = conflictGroups.size();
		if (query.isEmpty()) {
			return Component.translatable("keyconfigs.keybinds.summary", allSnapshots.size(), conflictCount);
		}
		return Component.translatable("keyconfigs.keybinds.summary_filtered",
				visibleSnapshots.size(), allSnapshots.size(), conflictCount);
	}

	private int summaryColor() {
		return conflictGroups.isEmpty() ? 0xFF55FF55 : 0xFFFF8080;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private record Scored(KeybindSnapshot snapshot, int score) {
	}
}
