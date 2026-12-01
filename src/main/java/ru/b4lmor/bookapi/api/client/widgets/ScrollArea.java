package ru.b4lmor.bookapi.api.client.widgets;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * Вертикальная прокрутка: область, полоса, колесо, перетаскивание.
 * Не виджет: панель сама вызывает {@link #mouseScrolled}, {@link #mouseClicked}, {@link #mouseDragged}, {@link #mouseReleased}.
 * Рисуй содержимое между {@link #begin} и {@link #end}, смещая по Y на {@code -offset()}.
 */
public final class ScrollArea {
    public static final int BAR_WIDTH = 6;

    private final int x, y, w, h;
    private int contentHeight;
    private double scroll;
    private boolean dragging;

    public ScrollArea(int x, int y, int width, int height) {
        this.x = x; this.y = y; this.w = width; this.h = height;
    }

    public int x() { return x; }
    public int y() { return y; }
    public int viewportWidth() { return w - BAR_WIDTH - 1; }
    public int viewportHeight() { return h; }
    public int offset() { return (int) scroll; }

    public void setContentHeight(int ch) {
        contentHeight = ch;
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    public void setOffset(double v) { scroll = Mth.clamp(v, 0, maxScroll()); }

    private int maxScroll() { return Math.max(0, contentHeight - h); }

    public boolean contains(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    public void begin(GuiGraphics g) { g.enableScissor(x, y, x + viewportWidth(), y + h); }

    public void end(GuiGraphics g) {
        g.disableScissor();
        if (maxScroll() <= 0) return;
        int bx = x + w - BAR_WIDTH;
        g.fill(bx, y, bx + BAR_WIDTH, y + h, 0xFF373737);
        int ty = thumbY(), th = thumbHeight();
        g.fill(bx, ty, bx + BAR_WIDTH, ty + th, 0xFFFFFFFF);
        g.fill(bx, ty, bx + BAR_WIDTH - 1, ty + th - 1, 0xFF8B8B8B);
    }

    private int thumbHeight() { return Mth.clamp((int) ((long) h * h / Math.max(1, contentHeight)), 16, h); }
    private int thumbY() { return y + (int) ((h - thumbHeight()) * (scroll / Math.max(1, maxScroll()))); }

    public boolean mouseScrolled(double mx, double my, double dy) {
        if (!contains(mx, my) || maxScroll() <= 0) return false;
        setOffset(scroll - dy * 14);
        return true;
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0 || maxScroll() <= 0) return false;
        int bx = x + w - BAR_WIDTH;
        if (mx >= bx && mx < bx + BAR_WIDTH && my >= y && my < y + h) {
            dragging = true;
            dragTo(my);
            return true;
        }
        return false;
    }

    public boolean mouseDragged(double mx, double my, int button) {
        if (!dragging) return false;
        dragTo(my);
        return true;
    }

    public boolean mouseReleased(int button) {
        boolean was = dragging;
        dragging = false;
        return was;
    }

    private void dragTo(double my) {
        double range = Math.max(1, h - thumbHeight());
        setOffset((my - y - thumbHeight() / 2.0) / range * maxScroll());
    }
}
