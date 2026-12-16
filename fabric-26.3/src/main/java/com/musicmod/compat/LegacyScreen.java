package com.musicmod.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;

/**
 * Compatibility bridge for screens originally written against the 1.20.1
 * {@code Screen} API. 26.3 replaced the old render/input methods with
 * event-object based methods; keeping the old signatures here lets the
 * existing UI code keep its structure while the bridge translates events.
 */
@SuppressWarnings("deprecation")
public abstract class LegacyScreen extends Screen {
    private double legacyMouseX;
    private double legacyMouseY;
    private float legacyPartialTick;

    protected LegacyScreen(Component title) {
        super(title);
    }

    // Rendering bridge
    public void render(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        legacyMouseX = mouseX;
        legacyMouseY = mouseY;
        legacyPartialTick = partialTick;
        render(g, mouseX, mouseY, partialTick);
    }

    public void renderBackground(GuiGraphicsExtractor g) {
        extractBackground(g, (int) legacyMouseX, (int) legacyMouseY, legacyPartialTick);
    }

    // Mouse bridge
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return super.mouseClicked(new MouseButtonEvent(mouseX, mouseY, new MouseButtonInfo(toNewButton(button), 0)), false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return mouseClicked(event.x(), event.y(), toLegacyButton(event.button()));
    }

    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return super.mouseReleased(new MouseButtonEvent(mouseX, mouseY, new MouseButtonInfo(toNewButton(button), 0)));
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return mouseReleased(event.x(), event.y(), toLegacyButton(event.button()));
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return super.mouseDragged(new MouseButtonEvent(mouseX, mouseY, new MouseButtonInfo(toNewButton(button), 0)), dragX, dragY);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return mouseDragged(event.x(), event.y(), toLegacyButton(event.button()), dragX, dragY);
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return super.mouseScrolled(mouseX, mouseY, 0.0D, delta);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        return mouseScrolled(mouseX, mouseY, vertical);
    }

    // Keyboard bridge
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return super.keyPressed(new KeyEvent(keyCode, scanCode, modifiers));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return keyPressed(event.key(), 0, event.modifiers());
    }

    /**
     * 1.20.1/GLFW used 0=左键, 1=右键, 2=中键.
     * Minecraft 26.3 的 MouseButtonInfo 改用 1=左键, 2=中键, 3=右键.
     */
    private static int toLegacyButton(int button) {
        return switch (button) {
            case 1 -> 0;
            case 2 -> 2;
            case 3 -> 1;
            default -> button;
        };
    }

    private static int toNewButton(int button) {
        return switch (button) {
            case 0 -> 1;
            case 1 -> 3;
            case 2 -> 2;
            default -> button;
        };
    }
}
