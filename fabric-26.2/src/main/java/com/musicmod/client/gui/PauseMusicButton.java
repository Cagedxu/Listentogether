package com.musicmod.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Esc 菜单中的「一起听」快捷入口，唱片像素图标。 */
public class PauseMusicButton extends Button {
    private static final int SIZE = 20;

    private PauseMusicButton(int x, int y) {
        super(x, y, SIZE, SIZE, Component.empty(),
                b -> Minecraft.getInstance().setScreenAndShow(new MusicAppScreen()), DEFAULT_NARRATION);
    }

    /**
     * 放在暂停菜单按钮列右侧，并避开其他模组已经注册的图标/按钮。
     */
    public static PauseMusicButton forScreen(Screen screen) {
        Minecraft mc = Minecraft.getInstance();
        int guiW = mc.getWindow().getGuiScaledWidth();
        int guiH = mc.getWindow().getGuiScaledHeight();
        int centerX = guiW / 2;
        int preferredY = guiH / 4 + 8 + 24;

        List<AbstractWidget> obstacles = new ArrayList<>();
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget widget) {
                obstacles.add(widget);
            }
        }

        Set<Integer> rowSet = new LinkedHashSet<>();
        int[] offsets = {0, -24, 24, -48, 48, -72, 72, -96, 96};
        for (int offset : offsets) {
            int y = preferredY + offset;
            if (y >= 4 && y + SIZE <= guiH - 4) {
                rowSet.add(y);
            }
        }
        for (AbstractWidget widget : obstacles) {
            if (widget.getHeight() == 20 && widget.getWidth() >= 98 && widget.getWidth() <= 200
                    && widget.getX() >= centerX - 110
                    && widget.getX() + widget.getWidth() <= centerX + 110) {
                rowSet.add(widget.getY());
            }
        }
        List<Integer> rows = new ArrayList<>(rowSet);
        rows.sort(Comparator.comparingInt(y -> Math.abs(y - preferredY)));

        int rightBase = centerX + 100 + 8;
        for (int col = 0; col < 6; col++) {
            int x = rightBase + col * 24;
            if (x + SIZE > guiW - 4) break;
            for (int y : rows) {
                if (isFree(x, y, obstacles)) {
                    return new PauseMusicButton(x, y);
                }
            }
        }

        // 右侧确实放不下时再尝试左侧，至少不让图标压在原版按钮上。
        int leftBase = centerX - 100 - 8 - SIZE;
        for (int col = 0; col < 6; col++) {
            int x = leftBase - col * 24;
            if (x < 4) break;
            for (int y : rows) {
                if (isFree(x, y, obstacles)) {
                    return new PauseMusicButton(x, y);
                }
            }
        }

        return new PauseMusicButton(Math.max(4, guiW - SIZE - 4),
                Math.max(4, guiH - SIZE - 4));
    }

    private static boolean isFree(int x, int y, List<AbstractWidget> obstacles) {
        for (AbstractWidget widget : obstacles) {
            if (x < widget.getX() + widget.getWidth() + 2
                    && x + SIZE + 2 > widget.getX()
                    && y < widget.getY() + widget.getHeight() + 2
                    && y + SIZE + 2 > widget.getY()) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        extractDefaultSprite(g);
        drawRecord(g, getX() + 2, getY() + 2);
    }

    /** 原版唱片 16×16 像素轮廓的白色单色版本，透明处保留唱片纹路。 */
    private static final String[] DISC_PIXELS = {
            "................",
            "................",
            "................",
            ".....#####......",
            "..###.....###...",
            ".#...........#..",
            "#.....###.....#.",
            "#....#####....#.",
            "#.....###.....#.",
            "##...........##.",
            ".####.....####..",
            "..###########...",
            ".....#####......",
            "................",
            "................",
            "................"
    };

    private static void drawRecord(GuiGraphicsExtractor g, int x, int y) {
        for (int row = 0; row < DISC_PIXELS.length; row++) {
            String line = DISC_PIXELS[row];
            int start = -1;
            for (int col = 0; col <= line.length(); col++) {
                boolean filled = col < line.length() && line.charAt(col) == '#';
                if (filled) {
                    if (start < 0) start = col;
                } else if (start >= 0) {
                    g.fill(x + start, y + row, x + col, y + row + 1, 0xFFFFFFFF);
                    start = -1;
                }
            }
        }
    }
}
