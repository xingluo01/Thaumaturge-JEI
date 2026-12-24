package com.xingluo01.thaumaturgejei.client;

import java.util.List;
import mezz.jei.api.gui.drawable.IDrawable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2fStack;

/**
 * 研究页顶部固定标题头（仅客户端）。
 *
 * <p>标题采用加粗 + 底部下划线修饰并相对原版 9px 字体加大 2 个字号（11px，scale = 11/9）；
 * 标题下方的大章来源行采用灰色修饰并减少 1 个字号（8px，scale = 8/9）。
 * 通过 {@link IDrawable} 暴露给 main 源集，保持 main 源集零 {@code net.minecraft.client} 引用。
 */
final class ResearchHeaderDrawable implements IDrawable {
    private static final float BASE_FONT_SIZE = 9.0f;
    private static final float TITLE_SCALE = (BASE_FONT_SIZE + 2.0f) / BASE_FONT_SIZE;
    private static final float CATEGORY_SCALE = (BASE_FONT_SIZE - 1.0f) / BASE_FONT_SIZE;
    /** 标题深炭黑与副标题中深灰，兼顾 JEI 浅灰配方底板的对比度与视觉层级。 */
    private static final int TITLE_COLOR = 0xFF202020;
    private static final int CATEGORY_COLOR = 0xFF666666;
    /** 标题下划线与大章副标题之间的垂直留白，避免下划线紧贴副标题顶部。 */
    private static final int TITLE_CATEGORY_GAP = 2;
    /** 限制标题与副标题最大折行数，避免极端长名挤占下方正文滚动区。 */
    private static final int MAX_TITLE_LINES = 2;
    private static final int MAX_CATEGORY_LINES = 1;

    private final int width;
    private final int height;
    private final int titleLineStep;
    private final int categoryLineStep;
    private final List<FormattedCharSequence> titleLines;
    private final List<FormattedCharSequence> categoryLines;

    private ResearchHeaderDrawable(
            int width,
            int height,
            int titleLineStep,
            int categoryLineStep,
            List<FormattedCharSequence> titleLines,
            List<FormattedCharSequence> categoryLines) {
        this.width = width;
        this.height = height;
        this.titleLineStep = titleLineStep;
        this.categoryLineStep = categoryLineStep;
        this.titleLines = titleLines;
        this.categoryLines = categoryLines;
    }

    /** 基于当前客户端字体预计算折行与高度；字体不可用或宽度非法时返回空占位。 */
    static IDrawable create(int width, Component title, Component categoryLine) {
        Minecraft client = Minecraft.getInstance();
        if (width <= 0 || client == null || client.font == null) {
            return null;
        }
        Font font = client.font;
        Component safeTitle = (title == null ? Component.empty() : title.copy())
                .withStyle(style -> style.withBold(true).withUnderlined(true));
        Component safeCategory = (categoryLine == null ? Component.empty() : categoryLine.copy())
                .withStyle(style -> style.withColor(CATEGORY_COLOR));

        int titleWrapWidth = Math.max(1, (int) Math.floor(width / TITLE_SCALE));
        int categoryWrapWidth = Math.max(1, (int) Math.floor(width / CATEGORY_SCALE));

        List<FormattedCharSequence> wrappedTitle =
                capLines(font.split(safeTitle, titleWrapWidth), MAX_TITLE_LINES);
        List<FormattedCharSequence> wrappedCategory =
                capLines(font.split(safeCategory, categoryWrapWidth), MAX_CATEGORY_LINES);

        int titleStep = Math.round(font.lineHeight * TITLE_SCALE) + 1;
        int categoryStep = Math.max(1, Math.round(font.lineHeight * CATEGORY_SCALE));

        int totalHeight = wrappedTitle.size() * titleStep;
        if (!wrappedCategory.isEmpty()) {
            if (totalHeight > 0) {
                totalHeight += TITLE_CATEGORY_GAP;
            }
            totalHeight += wrappedCategory.size() * categoryStep;
        }

        return new ResearchHeaderDrawable(width, totalHeight, titleStep, categoryStep, wrappedTitle, wrappedCategory);
    }

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public void draw(GuiGraphicsExtractor guiGraphics, int xOffset, int yOffset) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.font == null) {
            return;
        }
        Font font = client.font;
        int cursorY = 0;
        for (FormattedCharSequence line : titleLines) {
            drawScaled(guiGraphics, font, line, xOffset, yOffset + cursorY, TITLE_SCALE, TITLE_COLOR);
            cursorY += titleLineStep;
        }
        if (!categoryLines.isEmpty()) {
            if (cursorY > 0) {
                cursorY += TITLE_CATEGORY_GAP;
            }
            for (FormattedCharSequence line : categoryLines) {
                drawScaled(guiGraphics, font, line, xOffset, yOffset + cursorY, CATEGORY_SCALE, CATEGORY_COLOR);
                cursorY += categoryLineStep;
            }
        }
    }

    private static void drawScaled(
            GuiGraphicsExtractor guiGraphics,
            Font font,
            FormattedCharSequence line,
            int x,
            int y,
            float scale,
            int color) {
        Matrix3x2fStack pose = guiGraphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(x, y);
            pose.scale(scale, scale);
            guiGraphics.text(font, line, 0, 0, color, false);
        } finally {
            pose.popMatrix();
        }
    }

    private static List<FormattedCharSequence> capLines(List<FormattedCharSequence> lines, int maxLines) {
        if (lines.size() <= maxLines) {
            return List.copyOf(lines);
        }
        return List.copyOf(lines.subList(0, maxLines));
    }
}
