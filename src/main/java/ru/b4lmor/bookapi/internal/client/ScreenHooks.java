package ru.b4lmor.bookapi.internal.client;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;
import ru.b4lmor.bookapi.BookUIAPI;

/** Тонкие подписчики на события экранов; логика в {@link PageSession}. Загружается только на клиенте. */
@EventBusSubscriber(modid = BookUIAPI.MODID, value = Dist.CLIENT)
public final class ScreenHooks {
    private ScreenHooks() {}

    // LOW: после других модов, которые добавляют/убирают кнопки в Init.Post
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onInit(ScreenEvent.Init.Post e) {
        if (e.getScreen() instanceof AbstractContainerScreen<?> screen) PageSession.attach(e, screen);
    }

    @SubscribeEvent
    public static void onRenderPre(ScreenEvent.Render.Pre e) {
        if (e.getScreen() == PageState.hideScreen) {
            if (Util.getMillis() < PageState.hideUntilMs) e.setCanceled(true);
            else PageState.hideScreen = null;
        }
    }

    /** Тултипы страниц рисуем после всего экрана: слоты рисуются позже панели и перекрыли бы тултип. */
    @SubscribeEvent
    public static void onRenderPost(ScreenEvent.Render.Post e) {
        PageState.Tip tip = PageState.tooltip;
        PageState.tooltip = null;
        if (tip == null || PageSession.of(e.getScreen()) == null) return;
        if (tip.custom() != null) tip.custom().accept(e.getGuiGraphics());
        else if (tip.lines() != null && !tip.lines().isEmpty()) {
            e.getGuiGraphics().renderComponentTooltip(Minecraft.getInstance().font,
                    java.util.List.copyOf(tip.lines()), e.getMouseX(), e.getMouseY());
        }
    }

    /** Клик вне панели снимает фокус с поля поиска (клавиши снова обычные). */
    @SubscribeEvent
    public static void onMousePressed(ScreenEvent.MouseButtonPressed.Pre e) {
        PageSession s = PageSession.of(e.getScreen());
        if (s != null && s.panelVisible() && !s.panel.isMouseOver(e.getMouseX(), e.getMouseY())) s.host.clearFocus();
    }

    /** Пока панель забирает клавиатуру, E и цифры хотбара не доходят до экрана (Esc - доходит). */
    @SubscribeEvent
    public static void onKeyPressed(ScreenEvent.KeyPressed.Pre e) {
        PageSession s = PageSession.of(e.getScreen());
        if (s == null || !s.panelVisible() || e.getKeyCode() == GLFW.GLFW_KEY_ESCAPE || !s.panel.wantsKeyboard()) return;
        s.panel.keyPressed(e.getKeyCode(), e.getScanCode(), e.getModifiers());
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onCharTyped(ScreenEvent.CharacterTyped.Pre e) {
        PageSession s = PageSession.of(e.getScreen());
        if (s == null || !s.panelVisible() || !s.panel.wantsKeyboard()) return;
        s.panel.charTyped(e.getCodePoint(), e.getModifiers());
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        PageSession.current = null;
        PageState.reset();
        PageRegistry.reset();
    }
}
