package com.musicmod.client.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.MultilineTextField;
import net.minecraft.client.gui.components.Whence;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * 主题化多行歌词输入框（26.3 兼容版）。
 * 26.3 移除了 AbstractScrollWidget，这里用 AbstractWidget 手动处理滚动、光标与拖动。
 */
public class ThemedMultiLineEditBox extends AbstractWidget {
    private static final int PADDING = 3;
    private final Font font;
    private final MultilineTextField textField;
    private final Component placeholder;
    private boolean dragging;
    private double dragStartY;
    private double dragStartScroll;
    private double scroll;

    public ThemedMultiLineEditBox(Font font, int x, int y, int width, int height, Component placeholder) {
        super(x, y, width, height, Component.empty());
        this.font = font;
        this.placeholder = placeholder;
        this.textField = new MultilineTextField(font, width - 8);
        this.textField.setCursorListener(this::scrollToCursor);
    }

    public void setCharacterLimit(int limit) {
        this.textField.setCharacterLimit(limit);
    }

    public void setValue(String value) {
        this.textField.setValue(value == null ? "" : value);
        this.scroll = 0.0D;
    }

    public String getValue() {
        return this.textField.value();
    }

    private int visibleHeight() {
        return Math.max(1, this.height - PADDING * 2);
    }

    private int lineCount() {
        return this.textField.value().split("\n", -1).length;
    }

    private double maxScroll() {
        return Math.max(0.0D, lineCount() * 9.0D - visibleHeight());
    }

    private double scrollAmount() {
        return this.scroll;
    }

    private void setScrollAmount(double value) {
        this.scroll = Mth.clamp(value, 0.0D, maxScroll());
    }

    private void scrollToCursor() {
        int line = this.textField.getLineAtCursor();
        double y = line * 9.0D;
        if (y < this.scroll) {
            this.setScrollAmount(y);
        } else if (y + 9.0D > this.scroll + visibleHeight()) {
            this.setScrollAmount(y + 9.0D - visibleHeight());
        }
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        int x = this.getX(), y = this.getY();
        g.fill(x - 1, y - 1, x + this.width + 1, y + this.height + 1, Theme.c(0xFF4A4A60));
        g.fill(x, y, x + this.width, y + this.height, Theme.listBg());

        String value = this.textField.value();
        if (value.isEmpty() && !this.isFocused()) {
            g.textWithWordWrap(this.font, this.placeholder, x + PADDING, y + PADDING,
                    this.width - PADDING * 2, Theme.c(0xAAAAAA));
            return;
        }

        g.enableScissor(x + 1, y + 1, x + this.width - 1, y + this.height - 1);
        String[] lines = value.split("\n", -1);
        int cursor = this.textField.cursor();
        int cursorLine = 0, cursorCol = 0, consumed = 0;
        for (int i = 0; i < lines.length; i++) {
            if (cursor <= consumed + lines[i].length()) {
                cursorLine = i;
                cursorCol = Math.max(0, cursor - consumed);
                break;
            }
            consumed += lines[i].length() + 1;
        }
        for (int i = 0; i < lines.length; i++) {
            int ty = (int) (y + PADDING + i * 9 - this.scroll);
            if (ty + 9 < y || ty > y + this.height) continue;
            g.text(this.font, lines[i], x + PADDING, ty, Theme.c(0xFFFFFF), false);
        }
        if (this.isFocused() && (System.currentTimeMillis() / 500L) % 2L == 0L) {
            int line = Math.min(cursorLine, lines.length - 1);
            int ty = (int) (y + PADDING + line * 9 - this.scroll);
            String text = lines[line].substring(0, Math.min(cursorCol, lines[line].length()));
            int cx = x + PADDING + this.font.width(text);
            g.fill(cx, ty - 1, cx + 1, ty + 9, Theme.isLight() ? 0xFFB4551E : 0xFFB9A7D8);
        }
        g.disableScissor();
    }

    @Override
    public void updateWidgetNarration(NarrationElementOutput out) {
        out.add(NarratedElementType.TITLE, this.placeholder);
    }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        // 26.3 hooks SDL text input through Minecraft.onTextInputFocusChange.
        // AbstractWidget.setFocused alone never starts platform text input, so
        // the editor renders and accepts clicks but no characters arrive.
        Minecraft.getInstance().onTextInputFocusChange(this, focused);
    }

    @Override
    public boolean capturesInput() {
        return this.visible && this.isFocused();
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        return this.isFocused();
    }

    private boolean withinContentAreaPoint(double mouseX, double mouseY) {
        return mouseX >= this.getX() && mouseX < this.getX() + this.width
                && mouseY >= this.getY() && mouseY < this.getY() + this.height;
    }

    private boolean mouseClickedLegacy(double mouseX, double mouseY, int button) {
        if (button != 0 || !withinContentAreaPoint(mouseX, mouseY)) return false;
        this.setFocused(true);
        this.dragging = true;
        this.dragStartY = mouseY;
        this.dragStartScroll = this.scrollAmount();

        int line = Mth.clamp((int) ((mouseY - this.getY() - PADDING + this.scroll) / 9.0D),
                0, this.lineCount() - 1);
        String[] lines = this.textField.value().split("\n", -1);
        int start = 0;
        for (int i = 0; i < line && i < lines.length; i++) start += lines[i].length() + 1;
        String lineText = line < lines.length ? lines[line] : "";
        int col = Math.min(lineText.length(),
                this.font.plainSubstrByWidth(lineText, (int) Math.max(0, mouseX - this.getX() - PADDING)).length());
        this.textField.seekCursor(Whence.ABSOLUTE, start + col);
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return mouseClickedLegacy(event.x(), event.y(), toLegacyButton(event.button()));
    }

    private boolean mouseDraggedLegacy(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!this.dragging) return false;
        this.setScrollAmount(this.dragStartScroll - (mouseY - this.dragStartY));
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return mouseDraggedLegacy(event.x(), event.y(), toLegacyButton(event.button()), dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.dragging = false;
        return super.mouseReleased(event);
    }

    private boolean mouseScrolledLegacy(double mouseX, double mouseY, double delta) {
        if (!withinContentAreaPoint(mouseX, mouseY)) return false;
        this.setScrollAmount(this.scrollAmount() - delta * 18.0D);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        return mouseScrolledLegacy(mouseX, mouseY, vertical);
    }

    private static int toLegacyButton(int button) {
        return switch (button) {
            case 1 -> 0;
            case 3 -> 1;
            default -> button;
        };
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!this.isFocused()) return false;
        if (this.textField.keyPressed(event)) {
            this.scrollToCursor();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        if (!this.isFocused() || !event.isAllowedChatCharacter()) return false;
        this.textField.insertText(event.codepointAsString());
        this.scrollToCursor();
        return true;
    }
}
