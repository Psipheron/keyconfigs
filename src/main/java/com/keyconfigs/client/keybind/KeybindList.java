package com.keyconfigs.client.keybind;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Scrollable list of keybind rows. Rows come in two flavours:
 * <ul>
 *     <li>{@link HeaderRow} — a section or conflict-group caption</li>
 *     <li>{@link BindRow} — an action, its category, and a clickable key box</li>
 * </ul>
 *
 * <p>Left-clicking a key box starts a rebind; right-clicking it resets that binding to
 * its default. Bindings whose key is shared with other actions get a red outline and a
 * "!" marker, with a tooltip listing the other actions.
 */
public class KeybindList extends AbstractSelectionList<KeybindList.Row> {
	private static final int BIND_ROW_HEIGHT = 24;
	private static final int HEADER_ROW_HEIGHT = 20;
	private static final int KEY_BOX_WIDTH = 80;

	private final Consumer<KeybindSnapshot> onRebind;
	private final Consumer<KeybindSnapshot> onReset;

	private String pendingRebindName;

	public KeybindList(Minecraft minecraft, int width, int height, int y,
					   Consumer<KeybindSnapshot> onRebind, Consumer<KeybindSnapshot> onReset) {
		super(minecraft, width, height, y, BIND_ROW_HEIGHT);
		this.onRebind = onRebind;
		this.onReset = onReset;
	}

	/** Raw name of the binding currently waiting for a key press, or null. */
	public void setPendingRebind(String rawName) {
		this.pendingRebindName = rawName;
	}

	public void addHeader(Component text) {
		addEntry(new HeaderRow(text), HEADER_ROW_HEIGHT);
	}

	public void addBinding(KeybindSnapshot snapshot) {
		addEntry(new BindRow(snapshot), BIND_ROW_HEIGHT);
	}

	public void clearRows() {
		clearEntries();
		setScrollAmount(0);
	}

	@Override
	public int getRowWidth() {
		return Math.min(560, getWidth() - 40);
	}

	@Override
	protected void extractListBackground(GuiGraphicsExtractor graphics) {
		// The screen paints its own panel behind the list.
	}

	/** Rows are never "selected"; the key box handles interaction. */
	@Override
	protected boolean entriesCanBeSelected() {
		return false;
	}

	@Override
	public void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, Component.translatable("keyconfigs.keybinds.title"));
		output.add(NarratedElementType.USAGE, Component.translatable("keyconfigs.keybinds.list_usage"));
	}

	/** Base type so the list can hold both headers and bindings. */
	public abstract static class Row extends AbstractSelectionList.Entry<Row> {
	}

	/** A section caption, e.g. "Conflicts" or "Key K — 3 bindings". */
	public static final class HeaderRow extends Row {
		private final Component text;

		private HeaderRow(Component text) {
			this.text = text;
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
			Minecraft mc = Minecraft.getInstance();
			int y = getContentYMiddle() - mc.font.lineHeight / 2;
			graphics.text(mc.font, text, getContentX(), y, 0xFFFFD24A);
			graphics.fill(getContentX(), getContentBottom() - 1, getContentRight(), getContentBottom(), 0x40FFD24A);
		}

		@Override
		public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
			return false;
		}
	}

	/** One action and its bound key. */
	public final class BindRow extends Row {
		private final KeybindSnapshot snapshot;

		private BindRow(KeybindSnapshot snapshot) {
			this.snapshot = snapshot;
		}

		private boolean awaitingRebind() {
			return snapshot.rawName().equals(pendingRebindName);
		}

		private int keyBoxX() {
			return getContentRight() - KEY_BOX_WIDTH;
		}

		private int keyBoxY() {
			return getY() + 2;
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
			Minecraft mc = Minecraft.getInstance();
			int boxHeight = BIND_ROW_HEIGHT - 4;
			int textY = getContentYMiddle() - mc.font.lineHeight / 2;

			boolean keyHovered = mouseX >= keyBoxX() && mouseX < keyBoxX() + KEY_BOX_WIDTH
					&& mouseY >= keyBoxY() && mouseY < keyBoxY() + boxHeight;

			int nameColor = snapshot.hasConflict() ? 0xFFFF8080 : 0xFFFFFFFF;
			graphics.text(mc.font, Component.literal(snapshot.name()), getContentX(), textY, nameColor);

			Component category = Component.literal(snapshot.categoryLabel()).withStyle(ChatFormatting.DARK_GRAY);
			graphics.text(mc.font, category, getContentX(), textY + mc.font.lineHeight + 1, 0xFF555555);

			if (snapshot.hasConflict()) {
				graphics.text(mc.font, Component.literal("!").withStyle(ChatFormatting.RED),
						getContentRight() - KEY_BOX_WIDTH - 9, textY, 0xFFFF5555);
			}

			drawKeyBox(graphics, keyHovered || awaitingRebind(), boxHeight);

			if (keyHovered) {
				List<Component> tooltip = new ArrayList<>();
				if (snapshot.hasConflict()) {
					tooltip.add(Component.literal("Also bound to " + snapshot.keyLabel() + ":")
							.withStyle(ChatFormatting.RED));
					for (KeybindSnapshot other : snapshot.conflicts()) {
						tooltip.add(Component.literal("• " + other.name()).withStyle(ChatFormatting.RED));
					}
				}
				tooltip.add(Component.literal("Left-click to rebind, right-click to reset")
						.withStyle(ChatFormatting.GRAY));
				graphics.setComponentTooltipForNextFrame(mc.font, tooltip, mouseX, mouseY);
			}
		}

		private void drawKeyBox(GuiGraphicsExtractor graphics, boolean highlight, int boxHeight) {
			Minecraft mc = Minecraft.getInstance();
			int border;
			if (awaitingRebind()) {
				border = 0xFFFFFF55;
			} else if (snapshot.hasConflict()) {
				border = 0xFFB02020;
			} else if (highlight) {
				border = 0xFFFFFFFF;
			} else {
				border = 0xFF6A6A6A;
			}
			int fill = highlight ? 0xFF303030 : 0xFF1A1A1A;
			int x = keyBoxX();
			int y = keyBoxY();
			int right = x + KEY_BOX_WIDTH;
			int bottom = y + boxHeight;

			graphics.fill(x, y, right, bottom, fill);
			graphics.fill(x, y, right, y + 1, border);
			graphics.fill(x, bottom - 1, right, bottom, border);
			graphics.fill(x, y, x + 1, bottom, border);
			graphics.fill(right - 1, y, right, bottom, border);

			String text;
			int color;
			if (awaitingRebind()) {
				text = "> ? <";
				color = 0xFFFFE070;
			} else if (snapshot.isUnbound()) {
				text = "Unbound";
				color = 0xFF777777;
			} else {
				text = snapshot.keyLabel();
				color = 0xFFFFFFFF;
			}
			int textX = x + (KEY_BOX_WIDTH - mc.font.width(text)) / 2;
			int textY = y + (boxHeight - mc.font.lineHeight) / 2;
			graphics.text(mc.font, Component.literal(text), textX, textY, color);
		}

		@Override
		public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
			boolean insideKeyBox = event.x() >= keyBoxX() && event.x() < keyBoxX() + KEY_BOX_WIDTH
					&& event.y() >= keyBoxY() && event.y() < keyBoxY() + BIND_ROW_HEIGHT - 4;
			if (!insideKeyBox) {
				return false;
			}
			if (event.button() == 1) {
				onReset.accept(snapshot);
			} else if (event.button() == 0) {
				onRebind.accept(snapshot);
			}
			return true;
		}
	}
}
