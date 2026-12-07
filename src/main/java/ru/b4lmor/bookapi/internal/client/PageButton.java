package ru.b4lmor.bookapi.internal.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import ru.b4lmor.bookapi.api.client.InventoryPage;

import java.util.List;

/** Кнопка текущей страницы вместо ванильной: ЛКМ - открыть/закрыть, ПКМ - следующая, Shift+ПКМ - предыдущая. */
final class PageButton extends AbstractWidget {
    private final PageSession session;

    PageButton(PageSession session, int x, int y, int w, int h) {
        super(x, y, w, h, Component.empty());
        this.session = session;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
        session.syncButton(this);
        InventoryPage page = session.active();
        setMessage(page.title());
        g.pose().pushPose();
        g.pose().translate(0, 0, 200); // над панелью (в узком окне они перекрываются)
        page.icon().render(g, getX(), getY(), getWidth(), getHeight(), isHoveredOrFocused());
        g.pose().popPose();
        boolean overButton = mx >= getX() && mx < getX() + getWidth() && my >= getY() && my < getY() + getHeight();
        if (overButton) {
            List<Component> tip = page.buttonTooltip();
            if (tip == null) {
                tip = List.of(
                        page.title(),
                        Component.translatable("bookuiapi.hint.toggle").withStyle(ChatFormatting.GRAY),
                        Component.translatable("bookuiapi.hint.switch").withStyle(ChatFormatting.GRAY));
            }
            if (!tip.isEmpty()) session.tooltip(tip);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!active || !visible || !clicked(mx, my)) return false;
        if (button == 0) session.onLeftClick();
        else if (button == 1) session.onRightClick(Screen.hasShiftDown());
        else return false;
        playDownSound(Minecraft.getInstance().getSoundManager());
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        defaultButtonNarrationText(out);
    }
}
