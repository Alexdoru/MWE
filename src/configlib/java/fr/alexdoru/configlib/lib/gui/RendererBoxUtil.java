package fr.alexdoru.configlib.lib.gui;

import fr.alexdoru.configlib.api.RendererAlignment;
import fr.alexdoru.configlib.api.RendererPositionV2;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.MathHelper;

public final class RendererBoxUtil {

    private static final double SCALE_STEP = 0.1d;
    private static final int ANCHORED_SIDE_COLOR = 0xFFFF0000;
    private static final int SIDE_COLOR = 0xFF555555;

    private RendererBoxUtil() {}

    public static void setRelativeFromPosition(RendererPositionV2 position, ScaledResolution resolution) {
        final RendererAlignment alignment = position.getAlignment();
        final double anchorX = position.getBoxX() + alignment.xFactor * position.getBoxWidth();
        final double anchorY = position.getBoxY() + alignment.yFactor * position.getBoxHeight();
        position.setRelativePosition(anchorX / resolution.getScaledWidth(), anchorY / resolution.getScaledHeight());
    }

    public static void drawBoxOutline(RendererPositionV2 position, ScaledResolution resolution) {
        final int left = Math.max(0, MathHelper.floor_float(position.getBoxX()) - 1);
        final int top = Math.max(0, MathHelper.floor_float(position.getBoxY()) - 1);
        final int right = Math.min(resolution.getScaledWidth(), MathHelper.ceiling_float_int(position.getBoxX() + position.getBoxWidth()) + 1);
        final int bottom = Math.min(resolution.getScaledHeight(), MathHelper.ceiling_float_int(position.getBoxY() + position.getBoxHeight()) + 1);
        final RendererAlignment alignment = position.getAlignment();
        final boolean leftAnchored = alignment.xFactor == 0f;
        final boolean rightAnchored = alignment.xFactor == 1f;
        final boolean topAnchored = alignment.yFactor == 0f;
        final boolean bottomAnchored = alignment.yFactor == 1f;
        // red sides are drawn last so they cover the corner pixels shared with the gray sides
        for (final boolean anchoredPass : new boolean[]{false, true}) {
            final int color = anchoredPass ? ANCHORED_SIDE_COLOR : SIDE_COLOR;
            if (topAnchored == anchoredPass) {
                GuiUtil.drawHorizontalLine(left, right - 1, top, color);
            }
            if (bottomAnchored == anchoredPass) {
                GuiUtil.drawHorizontalLine(left, right - 1, bottom - 1, color);
            }
            if (leftAnchored == anchoredPass) {
                GuiUtil.drawVerticalLine(left, top - 1, bottom - 1, color);
            }
            if (rightAnchored == anchoredPass) {
                GuiUtil.drawVerticalLine(right - 1, top - 1, bottom - 1, color);
            }
        }
    }

    public static void changeScale(RendererPositionV2 position, int direction) {
        final double newScale = Math.round((position.getScale() + direction * SCALE_STEP) * 10d) / 10d;
        position.setScale(newScale);
    }

    public static boolean isMouseOverBox(RendererPositionV2 position, int mouseX, int mouseY) {
        return mouseX >= position.getBoxX() && mouseX < position.getBoxX() + position.getBoxWidth()
                && mouseY >= position.getBoxY() && mouseY < position.getBoxY() + position.getBoxHeight();
    }

}
