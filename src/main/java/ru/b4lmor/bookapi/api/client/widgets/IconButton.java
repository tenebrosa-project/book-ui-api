package ru.b4lmor.bookapi.api.client.widgets;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Кнопка-иконка из GUI-спрайтов (обычный + hovered). */
public class IconButton extends AbstractWidget {
    private final ResourceLocation normal, hovered;
    private final Runnable onPress;

    public IconButton(int x, int y, int w, int h, ResourceLocation normal, ResourceLocation hovered, Component tooltip, Runnable onPress) {
        super(x, y, w, h, tooltip);
        this.normal = normal;
        this.hovered = hovered;
        this.onPress = onPress;
        setTooltip(Tooltip.create(tooltip));
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
        g.blitSprite(isHoveredOrFocused() ? hovered : normal, getX(), getY(), getWidth(), getHeight());
    }

    @Override
    public void onClick(double mx, double my) {
        onPress.run();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        defaultButtonNarrationText(out);
    }
}
