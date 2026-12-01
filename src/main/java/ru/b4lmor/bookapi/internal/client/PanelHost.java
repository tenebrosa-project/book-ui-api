package ru.b4lmor.bookapi.internal.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;

import java.util.List;

/**
 * Постоянный слушатель экрана, делегирующий текущей панели. Панель меняется при переключении страниц,
 * а добавлять слушателей в экран можно только в ScreenEvent.Init.Post, поэтому хост один на экран.
 */
final class PanelHost extends AbstractContainerEventHandler implements Renderable {
    private final PageSession session;

    PanelHost(PageSession session) {
        this.session = session;
    }

    @Override
    public List<? extends GuiEventListener> children() {
        return session.panelVisible() ? List.of(session.panel) : List.of();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (session.panelVisible()) session.panel.render(g, mx, my, pt);
    }

    @Override
    public boolean isMouseOver(double mx, double my) {
        return session.panelVisible() && session.panel.isMouseOver(mx, my);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        setDragging(false);
        return session.panelVisible() && session.panel.mouseReleased(mx, my, button); // и вне панели (конец перетаскивания полосы)
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (!session.panelVisible()) return false;
        if (getFocused() != null && getFocused() != session.panel) setFocused(null); // устаревший фокус после смены панели
        return session.panel.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        return session.panelVisible() && session.panel.charTyped(c, mods);
    }

    void clearFocus() {
        setFocused(null);
        if (session.panel != null) session.panel.setFocused(null);
    }
}
