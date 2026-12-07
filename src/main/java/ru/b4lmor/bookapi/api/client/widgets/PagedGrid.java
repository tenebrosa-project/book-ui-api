package ru.b4lmor.bookapi.api.client.widgets;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import ru.b4lmor.bookapi.api.client.PageContext;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Постраничная сетка ячеек со слотами как в книге рецептов, кнопками "назад/вперёд", колесом мыши и тултипом ячейки.
 * Не виджет: панель вызывает {@link #render}, {@link #mouseClicked}, {@link #mouseScrolled}.
 */
public final class PagedGrid<T> {
    private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("recipe_book/slot_craftable");
    private static final ResourceLocation BACK = ResourceLocation.withDefaultNamespace("recipe_book/page_backward");
    private static final ResourceLocation BACK_H = ResourceLocation.withDefaultNamespace("recipe_book/page_backward_highlighted");
    private static final ResourceLocation FWD = ResourceLocation.withDefaultNamespace("recipe_book/page_forward");
    private static final ResourceLocation FWD_H = ResourceLocation.withDefaultNamespace("recipe_book/page_forward_highlighted");

    /** Отрисовка содержимого ячейки (фон-слот и подсветка рисуются сеткой). */
    public interface CellRenderer<T> {
        void render(GuiGraphics g, T item, int x, int y, int size);
    }

    private final int x, y, cols, rows, cell;
    private final CellRenderer<T> renderer;
    private final Consumer<T> onClick;
    private final Function<T, List<Component>> tooltip; // может вернуть null/пусто
    private final PageContext ctx;
    private List<T> items = List.of();
    private int page;

    public PagedGrid(PageContext ctx, int x, int y, int cols, int rows, int cell,
                     CellRenderer<T> renderer, Consumer<T> onClick, Function<T, List<Component>> tooltip) {
        this.ctx = ctx; this.x = x; this.y = y; this.cols = cols; this.rows = rows; this.cell = cell;
        this.renderer = renderer; this.onClick = onClick; this.tooltip = tooltip;
    }

    public void setItems(List<T> items) { this.items = items; setPage(page); }
    public int page() { return page; }
    public void setPage(int p) { page = Mth.clamp(p, 0, pageCount() - 1); }
    public int pageCount() { return Math.max(1, (items.size() + cols * rows - 1) / (cols * rows)); }

    private int navY() { return y + rows * cell + 6; }
    private int backX() { return x + 4; }
    private int fwdX() { return x + cols * cell - 16; }
    private boolean over(double mx, double my, int bx) { return mx >= bx && mx < bx + 12 && my >= navY() && my < navY() + 17; }

    public void render(GuiGraphics g, int mx, int my) {
        int per = cols * rows, from = page * per, to = Math.min(from + per, items.size());
        for (int i = from; i < to; i++) {
            int s = i - from, cx = x + cell * (s % cols), cy = y + cell * (s / cols);
            g.blitSprite(SLOT, cx, cy, cell, cell);
            T item = items.get(i);
            renderer.render(g, item, cx, cy, cell);
            if (mx >= cx && mx < cx + cell && my >= cy && my < cy + cell) {
                g.fill(cx, cy, cx + cell, cy + cell, 0x40FFFFFF);
                List<Component> tip = tooltip.apply(item);
                if (tip != null && !tip.isEmpty()) ctx.tooltip(tip);
            }
        }
        if (pageCount() > 1) {
            Font font = Minecraft.getInstance().font;
            Component label = Component.translatable("gui.recipebook.page", page + 1, pageCount());
            g.drawString(font, label, x + cols * cell / 2 - font.width(label) / 2, navY() + 4, -1);
            if (page > 0) g.blitSprite(over(mx, my, backX()) ? BACK_H : BACK, backX(), navY(), 12, 17);
            if (page < pageCount() - 1) g.blitSprite(over(mx, my, fwdX()) ? FWD_H : FWD, fwdX(), navY(), 12, 17);
        }
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return false;
        if (page > 0 && over(mx, my, backX())) {
            setPage(page - 1);
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            return true;
        }
        if (page < pageCount() - 1 && over(mx, my, fwdX())) {
            setPage(page + 1);
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            return true;
        }
        int per = cols * rows, from = page * per;
        for (int s = 0; s < per && from + s < items.size(); s++) {
            int cx = x + cell * (s % cols), cy = y + cell * (s / cols);
            if (mx >= cx && mx < cx + cell && my >= cy && my < cy + cell) {
                onClick.accept(items.get(from + s));
                return true;
            }
        }
        return false;
    }

    public boolean mouseScrolled(double mx, double my, double dy) {
        if (mx < x || mx >= x + cols * cell || my < y || my >= navY() + 17) return false;
        int before = page;
        setPage(page + (dy > 0 ? -1 : 1));
        if (page != before) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        }
        return true;
    }
}
