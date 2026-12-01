package ru.b4lmor.bookapi.api.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import org.jetbrains.annotations.ApiStatus;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Базовый класс панели PANEL-страницы. Ядро берёт на себя типичные ловушки:
 * <ul>
 *   <li>клик внутри панели поглощается (иначе предмет с курсора выпадет как "клик вне окна");</li>
 *   <li>пока {@link #capturesKeyboard()} = true, клавиши (E, цифры хотбара) не доходят до экрана, кроме Esc;</li>
 *   <li>фокус на уже убранном виджете сбрасывается перед нажатием клавиши;</li>
 *   <li>список детей заменяется новым, а не изменяется (безопасно менять из обработчика клика).</li>
 * </ul>
 * Панель создаётся заново при каждом пересоздании экрана; долгоживущее состояние держи в {@link PageContext#state}.
 */
public abstract class PagePanel extends AbstractContainerEventHandler implements Renderable, NarratableEntry {
    private PageContext ctx;
    private List<GuiEventListener> children = List.of();

    // ---- для ядра ----
    @ApiStatus.Internal
    public final void bind(PageContext ctx) {
        this.ctx = ctx;
        init();
    }

    @ApiStatus.Internal public final void fireShown() { onShown(); }
    @ApiStatus.Internal public final void fireHidden() { setFocused(null); onHidden(); }
    @ApiStatus.Internal public final boolean wantsKeyboard() { return capturesKeyboard(); }

    // ---- для авторов ----
    protected final PageContext ctx() { return ctx; }

    /** Создать виджеты ({@link #addChild}). Вызывается при создании панели. */
    protected void init() {}

    /** Нарисовать содержимое поверх фона (фон и дочерние виджеты рисуются ядром). */
    protected void renderContent(GuiGraphics g, int mouseX, int mouseY, float partialTick) {}

    protected void onShown() {}
    protected void onHidden() {}

    /** Рисовать ли фон в стиле книги рецептов. */
    protected boolean drawsBackground() { return true; }

    /** true, если панель забирает клавиатуру (по умолчанию: сфокусировано поле ввода). Esc не перехватывается никогда. */
    protected boolean capturesKeyboard() {
        return getFocused() instanceof EditBox box && box.isFocused() && children.contains(box);
    }

    protected final <T extends GuiEventListener> T addChild(T widget) {
        List<GuiEventListener> next = new ArrayList<>(children);
        next.add(widget);
        children = List.copyOf(next); // новый список: итерация, идущая по старому, не ломается
        return widget;
    }

    protected final void clearChildren() {
        children = List.of();
        setFocused(null);
    }

    @Override
    public final List<? extends GuiEventListener> children() { return children; }

    @Override
    public final void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 100);
        if (drawsBackground()) ru.b4lmor.bookapi.api.client.widgets.BookBackground.render(g, ctx.x(), ctx.y());
        renderContent(g, mouseX, mouseY, partialTick);
        for (GuiEventListener c : children) {
            if (c instanceof Renderable r) r.render(g, mouseX, mouseY, partialTick);
        }
        g.pose().popPose();
    }

    @Override
    public boolean isMouseOver(double mx, double my) {
        return mx >= ctx.x() && mx < ctx.x() + ctx.width() && my >= ctx.y() && my < ctx.y() + ctx.height();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        return super.mouseClicked(mx, my, button) || isMouseOver(mx, my); // поглощаем клик внутри панели
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (!isMouseOver(mx, my)) return false;
        super.mouseScrolled(mx, my, sx, sy);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (getFocused() != null && !children.contains(getFocused())) setFocused(null); // устаревший фокус
        if (super.keyPressed(key, scan, mods)) return true;
        return capturesKeyboard() && key != GLFW.GLFW_KEY_ESCAPE;
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (getFocused() != null && !children.contains(getFocused())) setFocused(null);
        return super.charTyped(c, mods);
    }

    @Override public NarrationPriority narrationPriority() { return NarrationPriority.NONE; }
    @Override public void updateNarration(NarrationElementOutput out) {}
}
