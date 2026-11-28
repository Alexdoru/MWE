package fr.alexdoru.configlib.lib.gui;

import fr.alexdoru.configlib.api.IRenderer;
import fr.alexdoru.configlib.api.IRendererV2;
import fr.alexdoru.configlib.api.RendererPositionV2;
import fr.alexdoru.configlib.lib.ConfigHandler;
import fr.alexdoru.configlib.lib.RendererManager;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AllRenderersEditGuiScreen extends GuiScreen {

    private static final String CONTROLS_HINT = EnumChatFormatting.GRAY + "Drag: move | Right click: alignment | Scroll: size | Middle click: reset";

    private final ConfigHandler configHandler;
    private final RendererManager rendererManager;
    private final ConfigGuiScreen parent;
    /** The box of a position is only valid once it got rendered in this screen */
    private final Set<RendererPositionV2> renderedPositions = new HashSet<>();
    private final Set<RendererPositionV2> editedPositions = new HashSet<>();
    private ScaledResolution resolution;
    private RendererPositionV2 draggedPosition;
    private int prevX, prevY;

    public AllRenderersEditGuiScreen(ConfigHandler configHandler, RendererManager rendererManager, ConfigGuiScreen parent) {
        this.configHandler = configHandler;
        this.rendererManager = rendererManager;
        this.parent = parent;
    }

    @Override
    public void initGui() {
        if (this.resolution != null) {
            this.moveEditedAnchorsToBoxes();
        }
        this.resolution = new ScaledResolution(mc);
        this.mc.entityRenderer.loadShader(ConfigGuiScreen.BLUR);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.renderCrosshair();
        if (this.draggedPosition == null) {
            GuiUtil.drawCenteredString(CONTROLS_HINT, this.width / 2, 4, 0xFFFFFFFF);
        }
        for (final IRenderer renderer : this.rendererManager.getHudRenderers()) {
            if (renderer.getPosition().isEnabled() && renderer instanceof IRendererV2) {
                this.drawEditableHud((IRendererV2) renderer, mouseX, mouseY);
            }
        }
        this.prevX = mouseX;
        this.prevY = mouseY;
    }

    private void drawEditableHud(IRendererV2 renderer, int mouseX, int mouseY) {
        final RendererPositionV2 position = renderer.getPosition();
        final boolean dragged = position == this.draggedPosition;
        if (dragged) {
            position.setRelativePosition(
                    position.getRelativeX() + (double) (mouseX - this.prevX) / this.resolution.getScaledWidth(),
                    position.getRelativeY() + (double) (mouseY - this.prevY) / this.resolution.getScaledHeight()
            );
        }
        GlStateManager.pushMatrix();
        renderer.renderDummy(this.resolution);
        GlStateManager.popMatrix();
        this.renderedPositions.add(position);
        if (dragged) {
            RendererBoxUtil.setRelativeFromPosition(position, this.resolution);
        }
        RendererBoxUtil.drawBoxOutline(position, this.resolution);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (this.draggedPosition != null) return;
        final RendererPositionV2 hovered = this.getHoveredPosition(mouseX, mouseY);
        if (hovered != null) {
            final MouseButton button = MouseButton.from(mouseButton);
            if (button.isLeft()) {
                this.draggedPosition = hovered;
                this.editedPositions.add(hovered);
                return;
            }
            if (button.isRight()) {
                hovered.setAlignment(hovered.getAlignment().cycle(1));
                this.editedPositions.add(hovered);
                RendererBoxUtil.setRelativeFromPosition(hovered, this.resolution);
                GuiUtil.playButtonClickSound();
                return;
            }
            if (button.isMiddle()) {
                hovered.resetToDefault();
                this.editedPositions.remove(hovered);
                return;
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        super.mouseReleased(mouseX, mouseY, mouseButton);
        if (MouseButton.from(mouseButton).isLeft() && this.draggedPosition != null) {
            RendererBoxUtil.setRelativeFromPosition(this.draggedPosition, this.resolution);
            this.draggedPosition = null;
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        final int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            final RendererPositionV2 target;
            if (this.draggedPosition != null) {
                target = this.draggedPosition;
            } else {
                final int mouseX = Mouse.getEventX() * this.width / mc.displayWidth;
                final int mouseY = this.height - Mouse.getEventY() * this.height / mc.displayHeight - 1;
                target = this.getHoveredPosition(mouseX, mouseY);
            }
            if (target != null) {
                RendererBoxUtil.changeScale(target, Integer.signum(wheel));
                this.editedPositions.add(target);
            }
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            this.mc.displayGuiScreen(this.parent);
        }
    }

    @Override
    public void onGuiClosed() {
        this.moveEditedAnchorsToBoxes();
        this.configHandler.saveConfig();
        this.mc.entityRenderer.stopUseShader();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    /**
     * @return the position of the HUD drawn on top under the mouse
     */
    private RendererPositionV2 getHoveredPosition(int mouseX, int mouseY) {
        final List<RendererPositionV2> positions = this.getEditablePositions();
        for (int i = positions.size() - 1; i >= 0; i--) {
            final RendererPositionV2 position = positions.get(i);
            if (RendererBoxUtil.isMouseOverBox(position, mouseX, mouseY)) {
                return position;
            }
        }
        return null;
    }

    private void moveEditedAnchorsToBoxes() {
        for (final RendererPositionV2 position : this.getEditablePositions()) {
            if (this.editedPositions.contains(position)) {
                RendererBoxUtil.setRelativeFromPosition(position, this.resolution);
            }
        }
    }

    private List<RendererPositionV2> getEditablePositions() {
        final List<RendererPositionV2> positions = new ArrayList<>();
        for (final IRenderer renderer : this.rendererManager.getHudRenderers()) {
            if (renderer instanceof IRendererV2 && renderer.getPosition().isEnabled()) {
                final RendererPositionV2 position = ((IRendererV2) renderer).getPosition();
                if (this.renderedPositions.contains(position)) {
                    positions.add(position);
                }
            }
        }
        return positions;
    }

    private void renderCrosshair() {
        mc.getTextureManager().bindTexture(Gui.icons);
        drawTexturedModalRect(this.width / 2 - 7, this.height / 2 - 7, 0, 0, 16, 16);
        GuiUtil.drawHorizontalLine(0, this.width, this.height / 2, 0xFFFFFFFF);
        GuiUtil.drawVerticalLine(this.width / 2, 0, this.height, 0xFFFFFFFF);
    }

}
