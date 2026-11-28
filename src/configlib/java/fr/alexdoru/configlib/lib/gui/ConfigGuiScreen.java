package fr.alexdoru.configlib.lib.gui;

import fr.alexdoru.configlib.api.ColorPalette;
import fr.alexdoru.configlib.api.IConfigTitleRenderer;
import fr.alexdoru.configlib.api.IRenderer;
import fr.alexdoru.configlib.api.IRendererV2;
import fr.alexdoru.configlib.lib.ConfigCategoryContainer;
import fr.alexdoru.configlib.lib.ConfigFieldContainer;
import fr.alexdoru.configlib.lib.ConfigHandler;
import fr.alexdoru.configlib.lib.RendererManager;
import fr.alexdoru.configlib.lib.gui.elements.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.*;

public class ConfigGuiScreen extends GuiScreen {

    public static final int PADDING = 6;
    public static final int ELEMENT_GAP = 4;

    static final ResourceLocation BLUR = new ResourceLocation("configlib", "blur.json");

    private final ConfigHandler configHandler;
    private final String configName;
    private final ColorPalette colorPalette;
    private final IConfigTitleRenderer titleRenderer;
    private final Map<String, ConfigCategoryContainer> categoryContainerMap;
    private final List<CategoryGuiButton> categoryElements = new ArrayList<>();
    private final List<ConfigUIElement> configElements = new ArrayList<>();
    private final List<ConfigUIElement> renderedConfigElements = new ArrayList<>();
    private final List<ActionGuiButton> actionButtons = new ArrayList<>();
    @Nullable
    private final ActionGuiButton editHudsButton;
    private GuiTextField searchField;
    private String selectedCategory = "";
    private SliderGuiButton lastInteractedSlider;
    private OverlayConfigGuiButton lastInteractedOverlay;
    private KeybindGuiButton listeningKeybind;

    private final Scrollbar configScrollbar = new Scrollbar();
    private final Scrollbar categoryScrollbar = new Scrollbar();

    private final Box GUI_BORDER = new Box();
    private final Box GUI_INSIDE = new Box();
    private final Box CATEGORY_BOX = new Box();
    private final Box CONFIG_BOX = new Box();
    private final Box SEARCH_BOX = new Box();

    public ConfigGuiScreen(
            ConfigHandler configHandler,
            String configName,
            List<ConfigCategoryContainer> categories,
            List<ConfigFieldContainer> configFields,
            LinkedHashMap<String, LinkedHashMap<String, List<String>>> configStructure,
            List<Method> guiActions,
            @NotNull ColorPalette colorPalette,
            @Nullable IConfigTitleRenderer titleRenderer,
            RendererManager rendererManager) throws IllegalAccessException {
        this.configHandler = configHandler;
        this.configName = configName;
        this.colorPalette = colorPalette;
        this.titleRenderer = titleRenderer;
        this.categoryContainerMap = new HashMap<>();
        for (final ConfigCategoryContainer container : categories) {
            this.categoryContainerMap.put(container.getCategoryName(), container);
        }
        final Map<String, ConfigUIElement> configButtonsMap = new HashMap<>();
        for (final ConfigFieldContainer configField : configFields) {
            final ConfigUIElement guiButton = configField.getConfigButton(this, rendererManager);
            if (guiButton != null) {
                configButtonsMap.put(configField.getKey(), guiButton);
            }
        }
        // sort the category entries in the order they are declared in the config
        // sort the config entries in the order they are declared in the config
        for (final Map.Entry<String, LinkedHashMap<String, List<String>>> entry : configStructure.entrySet()) {
            boolean addedCategory = false;
            final String categoryName = entry.getKey();
            for (final Map.Entry<String, List<String>> subCategoryEntry : entry.getValue().entrySet()) {
                boolean addedSubCategoryTitle = false;
                final String subCategoryName = subCategoryEntry.getKey();
                final List<String> subCatConfigs = subCategoryEntry.getValue();
                for (final String propertyName : subCatConfigs) {
                    final ConfigUIElement guiButton = configButtonsMap.get(categoryName + "$" + propertyName);
                    if (guiButton != null) {
                        if (!addedCategory && !categoryName.isEmpty()) {
                            final ConfigCategoryContainer categoryContainer = this.categoryContainerMap.get(entry.getKey());
                            if (categoryContainer != null) {
                                this.categoryElements.add(categoryContainer.getCategoryButton(this));
                                this.configElements.add(new CategoryHeader(categoryContainer));
                            } else {
                                this.categoryElements.add(new CategoryGuiButton(this, entry.getKey()));
                                this.configElements.add(new CategoryHeader(entry.getKey()));
                            }
                            addedCategory = true;
                        }
                        if (!addedSubCategoryTitle && !subCategoryName.isEmpty()) {
                            this.configElements.add(new SubCategoryHeader(categoryName, subCategoryName));
                            addedSubCategoryTitle = true;
                        }
                        this.configElements.add(guiButton);
                    }
                }
            }
        }
        for (final Method action : guiActions) {
            this.actionButtons.add(new ActionGuiButton(action));
        }
        if (rendererManager.getHudRenderers().isEmpty()) {
            this.editHudsButton = null;
        } else {
            this.editHudsButton = new ActionGuiButton("Edit active HUDs", () -> openAllRenderersEditScreen(rendererManager));
        }
        if (!this.configElements.isEmpty()) {
            this.setFocusedCategory(this.configElements.get(0).getCategory());
        }
    }

    @Override
    public void initGui() {
        final int GUI_WIDTH = Math.min(600, width - 20);
        final int GUI_HEIGHT = Math.min(400, height - 20);

        GUI_BORDER.setDim((width - GUI_WIDTH) / 2, (height - GUI_HEIGHT) / 2, GUI_WIDTH, GUI_HEIGHT);

        GUI_INSIDE.LEFT = GUI_BORDER.LEFT + PADDING;
        GUI_INSIDE.TOP = GUI_BORDER.TOP + PADDING;
        GUI_INSIDE.RIGHT = GUI_BORDER.RIGHT - PADDING;
        GUI_INSIDE.BOTTOM = GUI_BORDER.BOTTOM - PADDING;

        CATEGORY_BOX.LEFT = GUI_INSIDE.LEFT;
        CATEGORY_BOX.TOP = GUI_INSIDE.TOP + fontRendererObj.FONT_HEIGHT + 1 + PADDING;
        CATEGORY_BOX.RIGHT = GUI_INSIDE.LEFT + GUI_WIDTH / 5;
        final int categoryContentHeight = getCategoryContentHeight();
        final int categoryMaxY = CATEGORY_BOX.TOP + categoryContentHeight + 2 * PADDING;
        int actionsHeight = 0;
        for (final ActionGuiButton actionButton : this.actionButtons) {
            actionsHeight += actionButton.getHeight();
        }
        int categoryBottomLimit = GUI_INSIDE.BOTTOM;
        if (!this.actionButtons.isEmpty()) {
            categoryBottomLimit -= actionsHeight + PADDING;
        }
        final int editHudsButtonGap = ELEMENT_GAP / 2;
        if (this.editHudsButton != null) {
            categoryBottomLimit -= editHudsButtonGap + this.editHudsButton.getHeight();
        }
        CATEGORY_BOX.BOTTOM = Math.min(categoryMaxY, categoryBottomLimit);
        if (this.editHudsButton != null) {
            this.editHudsButton.setLayout(CATEGORY_BOX.LEFT, CATEGORY_BOX.BOTTOM + editHudsButtonGap, CATEGORY_BOX.getWidth());
        }
        int buttonY = GUI_INSIDE.BOTTOM - actionsHeight;
        for (final ActionGuiButton actionButton : this.actionButtons) {
            actionButton.setLayout(CATEGORY_BOX.LEFT, buttonY, CATEGORY_BOX.getWidth());
            buttonY += actionButton.getHeight();
        }

        CONFIG_BOX.LEFT = CATEGORY_BOX.RIGHT + PADDING;
        CONFIG_BOX.TOP = GUI_INSIDE.TOP + fontRendererObj.FONT_HEIGHT + 1 + PADDING;
        CONFIG_BOX.RIGHT = GUI_INSIDE.RIGHT;
        CONFIG_BOX.BOTTOM = GUI_INSIDE.BOTTOM;

        final int elementWidth = CONFIG_BOX.getWidth() - 2 * PADDING;
        for (final ConfigUIElement element : this.configElements) {
            element.setReservedWidth(elementWidth);
        }

        final int lastCategoryScroll = this.categoryScrollbar.getScroll();
        final int lastConfigScroll = this.configScrollbar.getScroll();

        final boolean isFirstOpening = searchField == null;
        final String prevSearch = isFirstOpening ? null : searchField.getText();
        final boolean prevFocus = !isFirstOpening && searchField.isFocused();
        final int searchBoxWidth = 55;
        searchField = new GuiTextField(0, mc.fontRendererObj, GUI_INSIDE.RIGHT - searchBoxWidth - PADDING, GUI_INSIDE.TOP, searchBoxWidth, 20);
        searchField.setMaxStringLength(128);
        searchField.setEnableBackgroundDrawing(false);
        searchField.setFocused(prevFocus);
        if (prevSearch != null && !prevSearch.isEmpty()) {
            searchField.setText(prevSearch);
            updateSearch();
        }

        SEARCH_BOX.LEFT = GUI_INSIDE.RIGHT - searchField.width - 8 - 1;
        SEARCH_BOX.TOP = GUI_INSIDE.TOP - 2;
        SEARCH_BOX.RIGHT = GUI_INSIDE.RIGHT;
        SEARCH_BOX.BOTTOM = GUI_INSIDE.TOP + mc.fontRendererObj.FONT_HEIGHT;

        this.categoryScrollbar.init(lastCategoryScroll, categoryContentHeight, CATEGORY_BOX.getHeight());
        this.configScrollbar.init(lastConfigScroll, this.getConfigContentHeight(), CONFIG_BOX.getHeight());

        this.lastInteractedSlider = null;
        this.stopListeningKeybind();
        if (this.lastInteractedOverlay != null) {
            this.lastInteractedOverlay.closeOverlay();
            this.lastInteractedOverlay = null;
        }

        Keyboard.enableRepeatEvents(true);
        this.mc.entityRenderer.loadShader(BLUR);
        super.initGui();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {

        final int categoryContentHeight = this.getCategoryContentHeight();
        final int configContentHeight = this.getConfigContentHeight();

        this.categoryScrollbar.updateScrollPos(categoryContentHeight, CATEGORY_BOX.getHeight());
        this.configScrollbar.updateScrollPos(configContentHeight, CONFIG_BOX.getHeight());

        GuiUtil.drawBoxWithOutline(GUI_BORDER, colorPalette.BACK_GROUND, colorPalette.BACK_GROUND_BORDER);

        if (this.titleRenderer != null) {
            this.titleRenderer.renderTitle(fontRendererObj, colorPalette, GUI_INSIDE.LEFT, GUI_INSIDE.TOP);
        } else {
            fontRendererObj.drawStringWithShadow(configName, GUI_INSIDE.LEFT, GUI_INSIDE.TOP, colorPalette.TITLE_TEXT);
        }

        searchField.xPosition = GUI_INSIDE.RIGHT - Math.min(searchField.width, mc.fontRendererObj.getStringWidth(searchField.getText())) - 8;
        GuiUtil.drawRect(SEARCH_BOX, colorPalette.SEARCH_BOX);
        if (!searchField.isFocused()) {
            final int xSearchText = GUI_INSIDE.RIGHT - mc.fontRendererObj.getStringWidth("Search...") - 8;
            fontRendererObj.drawStringWithShadow("Search...", xSearchText, searchField.yPosition, colorPalette.SEARCH_BOX_TEXT);
        } else {
            searchField.drawTextBox();
        }

        GuiUtil.drawHorizontalLine(GUI_INSIDE.LEFT, GUI_INSIDE.RIGHT - 1, GUI_INSIDE.TOP + fontRendererObj.FONT_HEIGHT + 1, colorPalette.BELOW_TITLE_LINE);
        GuiUtil.drawBoxWithOutline(CATEGORY_BOX, colorPalette.INNER_BACKGROUND, colorPalette.INNER_BACKGROUND_BORDER);
        GuiUtil.drawBoxWithOutline(CONFIG_BOX, colorPalette.INNER_BACKGROUND, colorPalette.INNER_BACKGROUND_BORDER);

        final ScaledResolution res = new ScaledResolution(mc);

        GL11.glEnable(GL11.GL_SCISSOR_TEST);

        CATEGORY_BOX.applyScissors(mc, res, 1);

        final int categoryDrawX = CATEGORY_BOX.LEFT + PADDING;
        forEachVisible(this.categoryElements, CATEGORY_BOX, this.categoryScrollbar.getScroll(), (element, drawY) -> {
            element.draw(colorPalette, categoryDrawX, drawY);
            return false;
        });

        this.categoryScrollbar.drawScrollbar(colorPalette, CATEGORY_BOX, mouseY, categoryContentHeight);

        CONFIG_BOX.applyScissors(mc, res, 1);

        final int configDrawX = CONFIG_BOX.LEFT + PADDING;
        forEachVisible(this.renderedConfigElements, CONFIG_BOX, this.configScrollbar.getScroll(), (element, drawY) -> {
            element.draw(colorPalette, configDrawX, drawY, mouseX, mouseY);
            return false;
        });

        this.configScrollbar.drawScrollbar(colorPalette, CONFIG_BOX, mouseY, configContentHeight);

        GL11.glDisable(GL11.GL_SCISSOR_TEST);

        for (final ActionGuiButton actionButton : this.actionButtons) {
            actionButton.draw(colorPalette, mouseX, mouseY);
        }
        if (this.editHudsButton != null) {
            this.editHudsButton.draw(colorPalette, mouseX, mouseY);
        }

        if (this.lastInteractedOverlay != null) {
            this.lastInteractedOverlay.drawOverlay(colorPalette, mouseX, mouseY);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (listeningKeybind != null) {
            listeningKeybind.setKeyCode(mouseButton - 100);
            listeningKeybind = null;
            return;
        }
        final MouseButton button = MouseButton.from(mouseButton);
        if (lastInteractedOverlay != null) {
            try {
                lastInteractedOverlay.mouseClicked(mouseX, mouseY, button);
            } catch (IllegalAccessException e) {
                throw new RuntimeException("Caught exception running mouse click events!", e);
            }
            if (!lastInteractedOverlay.isOverlayOpen()) {
                lastInteractedOverlay = null;
            }
            return;
        }
        for (final ActionGuiButton actionButton : this.actionButtons) {
            if (actionButton.mouseClicked(mouseX, mouseY, button)) {
                return;
            }
        }
        if (this.editHudsButton != null && this.editHudsButton.mouseClicked(mouseX, mouseY, button)) {
            return;
        }
        if (CATEGORY_BOX.isMouseInBox(mouseX, mouseY)) {
            final boolean consumedClick = forEachVisible(this.categoryElements, CATEGORY_BOX, this.categoryScrollbar.getScroll(), (element, drawY) ->
                    element.mouseClicked(mouseX, mouseY, button)
            );
            if (consumedClick) return;
            if (this.categoryScrollbar.mouseClicked(mouseX, mouseY, button)) {
                return;
            }
        } else if (CONFIG_BOX.isMouseInBox(mouseX, mouseY)) {
            final boolean consumedClick = forEachVisible(this.renderedConfigElements, CONFIG_BOX, this.configScrollbar.getScroll(), (element, drawY) -> {
                try {
                    if (element.mouseClicked(mouseX, mouseY, button)) {
                        if (element instanceof SliderGuiButton) {
                            lastInteractedSlider = ((SliderGuiButton) element);
                        } else if (element instanceof OverlayConfigGuiButton) {
                            final OverlayConfigGuiButton overlay = (OverlayConfigGuiButton) element;
                            if (overlay.isOverlayOpen()) {
                                lastInteractedOverlay = overlay;
                            }
                        } else if (element instanceof KeybindGuiButton) {
                            final KeybindGuiButton keybindButton = (KeybindGuiButton) element;
                            if (keybindButton.isListening()) {
                                listeningKeybind = keybindButton;
                            }
                        }
                        return true;
                    }
                } catch (IllegalAccessException e) {
                    throw new RuntimeException("Caught exception running mouse click events!", e);
                }
                return false;
            });
            if (consumedClick) return;
            if (this.configScrollbar.mouseClicked(mouseX, mouseY, button)) {
                return;
            }
        } else if (button.isLeft() && SEARCH_BOX.isMouseInBox(mouseX, mouseY)) {
            searchField.setFocused(true);
            lastInteractedSlider = null;
            return;
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int mouseButton) {
        final MouseButton button = MouseButton.from(mouseButton);
        for (final ConfigUIElement element : this.renderedConfigElements) {
            if (element.mouseReleased(mouseX, mouseY, button)) {
                return;
            }
        }
        this.configScrollbar.mouseReleased(button);
        this.categoryScrollbar.mouseReleased(button);
        super.mouseReleased(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (listeningKeybind != null) {
            listeningKeybind.onKeyTyped(typedChar, keyCode);
            listeningKeybind = null;
            return;
        }
        if (lastInteractedOverlay != null) {
            final boolean consumed = lastInteractedOverlay.keyTyped(typedChar, keyCode);
            if (!consumed && keyCode == Keyboard.KEY_ESCAPE) {
                lastInteractedOverlay.closeOverlay();
            }
            if (!lastInteractedOverlay.isOverlayOpen()) {
                lastInteractedOverlay = null;
            }
            return;
        }
        if (lastInteractedSlider != null && (keyCode == Keyboard.KEY_LEFT || keyCode == Keyboard.KEY_RIGHT)) {
            lastInteractedSlider.updateSliderFromIncrement(keyCode == Keyboard.KEY_LEFT ? -1 : 1);
            GuiUtil.playButtonClickSound();
            return;
        }
        if (searchField != null) {
            if (keyCode == Keyboard.KEY_ESCAPE && searchField.isFocused()) {
                searchField.setText("");
                updateSearch();
                searchField.setFocused(false);
                return;
            }
            final String search = searchField.getText();
            final boolean wasUnused = !searchField.isFocused() && searchField.getText().isEmpty();
            searchField.setFocused(true);
            final boolean consumed = searchField.textboxKeyTyped(typedChar, keyCode);
            if (!consumed && wasUnused && searchField.getText().isEmpty()) {
                searchField.setFocused(false);
            } else {
                lastInteractedSlider = null;
            }
            if (consumed) {
                if (!search.equals(searchField.getText())) {
                    updateSearch();
                }
                return;
            }
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        final int wheel = Mouse.getEventDWheel();
        if (lastInteractedOverlay != null) {
            if (wheel != 0) {
                final int direction = wheel > 0 ? 1 : -1;
                lastInteractedOverlay.mouseScrolled(direction);
            }
            return;
        }
        if (wheel != 0) {
            final int mouseX = Mouse.getEventX() * width / mc.displayWidth;
            final int mouseY = height - Mouse.getEventY() * height / mc.displayHeight - 1;
            final int direction = wheel > 0 ? 1 : -1;
            final int amount = Math.min(Math.abs(wheel) * 2, Scrollbar.SCROLL_STEP);
            if (CATEGORY_BOX.isMouseInBox(mouseX, mouseY)) {
                this.categoryScrollbar.scheduleScroll(direction, amount);
            } else if (CONFIG_BOX.isMouseInBox(mouseX, mouseY)) {
                this.configScrollbar.scheduleScroll(direction, amount);
            }
        }
    }

    @Override
    public void updateScreen() {
        if (this.searchField != null) {
            this.searchField.updateCursorCounter();
        }
        if (this.lastInteractedOverlay != null) {
            this.lastInteractedOverlay.updateScreen();
        }
        super.updateScreen();
    }

    @Override
    public void onGuiClosed() {
        if (this.lastInteractedOverlay != null) {
            this.lastInteractedOverlay.closeOverlay();
            this.lastInteractedOverlay = null;
        }
        this.configHandler.saveConfig();
        this.mc.entityRenderer.stopUseShader();
        Keyboard.enableRepeatEvents(false);
        super.onGuiClosed();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private void openAllRenderersEditScreen(RendererManager rendererManager) {
        boolean hasEnabledV2Renderer = false;
        for (final IRenderer renderer : rendererManager.getHudRenderers()) {
            if (renderer instanceof IRendererV2 && renderer.getPosition().isEnabled()) {
                hasEnabledV2Renderer = true;
                break;
            }
        }
        final Minecraft mc = Minecraft.getMinecraft();
        if (hasEnabledV2Renderer) {
            mc.displayGuiScreen(new AllRenderersEditGuiScreen(this.configHandler, rendererManager, this));
        } else if (mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(new ChatComponentText(EnumChatFormatting.RED + "No HUD is enabled, enable a HUD first to edit its position"));
        }
    }

    private int getCategoryContentHeight() {
        int height = 0;
        for (final CategoryGuiButton category : this.categoryElements) {
            height += category.getHeight() + ELEMENT_GAP;
        }
        if (!this.categoryElements.isEmpty()) height -= ELEMENT_GAP;
        return height;
    }

    private int getConfigContentHeight() {
        int height = 0;
        for (final ConfigUIElement element : this.renderedConfigElements) {
            height += element.getHeight() + ELEMENT_GAP;
        }
        if (!this.renderedConfigElements.isEmpty()) height -= ELEMENT_GAP;
        return height;
    }

    public void setFocusedCategory(String categoryName) {
        if (categoryName == null) return;
        this.selectedCategory = categoryName;
        if (searchField != null) {
            this.searchField.setText("");
            this.searchField.setFocused(false);
        }
        this.configScrollbar.resetScroll();
        this.lastInteractedSlider = null;
        this.stopListeningKeybind();
        this.rebuildRenderedElementList();
    }

    private void updateSearch() {
        if (searchField.getText().isEmpty()) {
            this.setFocusedCategory(selectedCategory);
            return;
        }
        this.configScrollbar.resetScroll();
        this.lastInteractedSlider = null;
        this.stopListeningKeybind();
        this.rebuildRenderedElementList();
    }

    private void stopListeningKeybind() {
        if (this.listeningKeybind != null) {
            this.listeningKeybind.stopListening();
            this.listeningKeybind = null;
        }
    }

    public void rebuildRenderedElementList() {
        this.renderedConfigElements.clear();
        if (searchField != null && !searchField.getText().isEmpty()) {
            final String search = searchField.getText().toLowerCase();
            String lastKey = null;
            final int elementWidth = CONFIG_BOX.getWidth() - 2 * PADDING;
            for (final ConfigUIElement element : this.configElements) {
                if (element.isVisible() && element.matchSearch(search)) {
                    final String subCategoryKey = element.getCategory() + "$" + element.getSubCategory();
                    if (!Objects.equals(lastKey, subCategoryKey)) {
                        lastKey = subCategoryKey;
                        final ConfigCategoryContainer categoryContainer = this.categoryContainerMap.get(element.getCategory());
                        final String displayText;
                        if (categoryContainer != null) {
                            displayText = categoryContainer.getAnnotation().displayname() + EnumChatFormatting.RESET + (element.getSubCategory().isEmpty() ? "" : " - " + element.getSubCategory());
                        } else {
                            displayText = element.getCategory() + (element.getSubCategory().isEmpty() ? "" : " - " + element.getSubCategory());
                        }
                        final TextLabel textLabel = new TextLabel(displayText);
                        textLabel.setReservedWidth(elementWidth);
                        this.renderedConfigElements.add(textLabel);
                    }
                    this.renderedConfigElements.add(element);
                }
            }
            if (this.renderedConfigElements.isEmpty()) {
                final TextLabel textLabel = new TextLabel("Nothing was found! :(");
                textLabel.setReservedWidth(elementWidth);
                this.renderedConfigElements.add(textLabel);
            }
        } else {
            ConfigUIElement lastHeader = null;
            for (final ConfigUIElement element : this.configElements) {
                if (element.isVisible() && this.selectedCategory.equals(element.getCategory())) {
                    if (element instanceof SubCategoryHeader) {
                        lastHeader = element;
                    } else {
                        if (lastHeader != null && lastHeader.getSubCategory().equals(element.getSubCategory())) {
                            this.renderedConfigElements.add(lastHeader);
                            lastHeader = null;
                        }
                        this.renderedConfigElements.add(element);
                    }
                }
            }
        }
        if (this.lastInteractedSlider != null && !this.renderedConfigElements.contains(this.lastInteractedSlider)) {
            this.lastInteractedSlider = null;
        }
    }

    private static <T extends SizedElement> boolean forEachVisible(List<T> elements, Box box, int scroll, ElementVisitor<T> visitor) {
        int drawY = box.TOP + PADDING - scroll;
        for (final T element : elements) {
            final int elementHeight = element.getHeight();
            if (drawY + elementHeight >= box.TOP && drawY <= box.BOTTOM) {
                if (visitor.visit(element, drawY)) return true;
            }
            drawY += elementHeight + ELEMENT_GAP;
        }
        return false;
    }

    @FunctionalInterface
    interface ElementVisitor<T extends SizedElement> {

        boolean visit(T element, int drawY);

    }

    public ColorPalette getColorPalette() {
        return colorPalette;
    }

    public Box getConfigBoxSize() {
        return CONFIG_BOX;
    }

}
