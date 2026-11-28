package fr.alexdoru.configlib.lib;

import fr.alexdoru.configlib.api.IRenderer;
import fr.alexdoru.configlib.api.IRendererManager;
import fr.alexdoru.configlib.api.IRendererV2;
import fr.alexdoru.configlib.api.RendererPosition;
import fr.alexdoru.configlib.lib.gui.AbstractRendererEditGuiScreen;
import fr.alexdoru.configlib.lib.gui.AllRenderersEditGuiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class RendererManager implements IRendererManager {

    private final String debugName;
    private final List<IRenderer> allRenderers = new ArrayList<>();
    private final List<IRenderer> hudRenderers = new ArrayList<>();
    private final List<IRenderer> hudRenderersView = Collections.unmodifiableList(hudRenderers);

    public RendererManager(String configName) {
        this.debugName = configName + " HUD";
    }

    @Override
    public void registerHUDRenderer(@NotNull IRenderer renderer) {
        Objects.requireNonNull(renderer);
        if (hudRenderers.isEmpty()) {
            MinecraftForge.EVENT_BUS.register(this);
        }
        allRenderers.add(renderer);
        hudRenderers.add(renderer);
    }

    @Override
    public void registerRenderer(@NotNull IRenderer renderer) {
        Objects.requireNonNull(renderer);
        allRenderers.add(renderer);
    }

    @SubscribeEvent
    public void onRenderGUI(RenderGameOverlayEvent.Post event) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (event.type == RenderGameOverlayEvent.ElementType.TEXT
                && !(mc.currentScreen instanceof AbstractRendererEditGuiScreen)
                && !(mc.currentScreen instanceof AllRenderersEditGuiScreen)) {
            final long time = System.currentTimeMillis();
            mc.mcProfiler.startSection(this.debugName);
            for (final IRenderer renderer : hudRenderers) {
                if (renderer.isEnabled(time)) {
                    GlStateManager.pushMatrix();
                    renderer.render(event.resolution);
                    GlStateManager.popMatrix();
                }
            }
            mc.mcProfiler.endSection();
        }
    }

    public IRenderer getRendererFromPosition(RendererPosition rendererPosition) {
        Objects.requireNonNull(rendererPosition);
        for (final IRenderer renderer : allRenderers) {
            if (rendererPosition == renderer.getPosition()) {
                return renderer;
            }
        }
        return null;
    }

    public void renderEditScreenBackground(IRenderer editedRenderer) {
        final ScaledResolution resolution = new ScaledResolution(Minecraft.getMinecraft());
        for (final IRenderer renderer : hudRenderers) {
            if (renderer != editedRenderer && renderer.getPosition().isEnabled()) {
                GlStateManager.pushMatrix();
                if (renderer instanceof IRendererV2) {
                    ((IRendererV2) renderer).renderDummy(resolution);
                } else {
                    renderer.getPosition().updateAbsolutePosition(resolution);
                    renderer.renderDummy();
                }
                GlStateManager.popMatrix();
            }
        }
    }

    public List<IRenderer> getHudRenderers() {
        return hudRenderersView;
    }

}
