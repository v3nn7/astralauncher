package pl.astra.client.runtime;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_11908;
import net.minecraft.class_11909;
import net.minecraft.class_332;
import net.minecraft.class_437;

/** Main in-game Astra interface. Layout is recomputed from the scaled GUI viewport. */
public class AstraMenuScreen extends class_437 {
    private static final int DASHBOARD = 0;
    private static final int MODULES = 1;
    private static final int HUD_EDITOR = 2;
    private static final int PROFILES = 3;
    private static final int SETTINGS = 4;
    private static final int HEADER_H = 48;
    private static final int FOOTER_H = 25;
    private static final String[] MODULE_CATEGORIES = {"all", "hud", "render", "interface", "favorites"};
    private static final String[] MODULE_CATEGORY_LABELS = {"Wszystkie", "HUD", "Render", "Interfejs", "Ulubione"};
    private static final int[] MODULE_CATEGORY_WIDTHS = {78, 48, 66, 76, 82};

    private int page;
    private String moduleCategory = "all";
    private String query = "";
    private String expandedModule = "";
    private String contextModule = "";
    private String profileInput = "";
    private String tooltipId = "";
    private long tooltipSince;
    private long lastHoverUpdate;
    private int panelX, panelY, panelW, panelH, sidebarW;
    private int contentX, contentY, contentW, contentH;
    private int moduleScroll;
    private int profileScroll;
    private int hudSettingsScroll;
    private boolean searchFocused;
    private boolean listeningForKey;
    private boolean profileModal;
    private boolean draggingHud;
    private boolean draggingSlider;
    private int sliderKind;
    private int contextX, contextY;
    private int dragOffsetX, dragOffsetY;
    private int lastMouseX, lastMouseY;
    private int hudPreviewX, hudPreviewY, hudPreviewW, hudPreviewH;
    private int hudViewportX, hudViewportY, hudViewportW, hudViewportH;
    private String hoveredControl = "";
    private final long openedAt = System.nanoTime();
    private float navIndicatorY = -1f;
    private long lastFrameNanos;

    private record ModuleRow(AstraModules.Feature feature, int y, int height) { }

    public AstraMenuScreen() {
        super(AstraClient.text("Astra Client"));
        page = Math.max(DASHBOARD, Math.min(SETTINGS, AstraConfig.get("menu.page", DASHBOARD)));
    }

    public static Object create() {
        try { return new AstraMenuScreen(); }
        catch (Throwable ignored) { return null; }
    }

    @Override
    public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
        try {
            layout(context);
            lastMouseX = mouseX;
            lastMouseY = mouseY;
            AstraMotion.setReducedMotion(AstraConfig.get("ui.reducedMotion", false));
            float open = openProgress();
            boolean scaled = open < 1f && AstraDraw.pushScale(context, panelX + panelW / 2, panelY + panelH / 2, 0.94f + 0.06f * open);
            try {
                render(context, mouseX, mouseY);
            } finally {
                if (scaled) AstraDraw.popScale(context);
            }
        } catch (Throwable ignored) {
            // The settings overlay must never interrupt a game render.
        }
    }

    /** New input API (1.21.9+). */
    @Override
    public boolean method_25402(class_11909 click, boolean doubleClick) {
        try {
            double x = AstraClient.clickX(click);
            double y = AstraClient.clickY(click);
            int button = AstraClient.clickButton(click);
            if (!Double.isNaN(x) && !Double.isNaN(y) && handleClick((int) x, (int) y, button)) return true;
            return super.method_25402(click, doubleClick);
        } catch (Throwable ignored) { return false; }
    }

    /** Older input API (1.20.x–1.21.1). */
    public boolean method_25402(double mouseX, double mouseY, int button) {
        try {
            if (handleClick((int) mouseX, (int) mouseY, button)) return true;
            return super.method_25402(mouseX, mouseY, button);
        } catch (Throwable ignored) { return false; }
    }

    @Override
    public boolean method_25404(class_11908 input) {
        try {
            if (handleKey(AstraClient.keyOf(input))) return true;
            return super.method_25404(input);
        } catch (Throwable ignored) { return false; }
    }

    public boolean method_25404(int keyCode, int scanCode, int modifiers) {
        try {
            if (handleKey(keyCode)) return true;
            return super.method_25404(keyCode, scanCode, modifiers);
        } catch (Throwable ignored) { return false; }
    }

    /** New mouse drag callback; preserves the selected slider or HUD element. */
    public boolean method_25403(class_11909 click, double deltaX, double deltaY) {
        if (draggingHud) {
            moveHud(lastMouseX + (int) Math.round(deltaX), lastMouseY + (int) Math.round(deltaY));
            return true;
        }
        if (draggingSlider) {
            updateSlider(lastMouseX + (int) Math.round(deltaX));
            return true;
        }
        return false;
    }

    /** Older mouse drag callback. */
    public boolean method_25403(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (button != 0) return false;
        if (draggingHud) { moveHud((int) mouseX, (int) mouseY); return true; }
        if (draggingSlider) { updateSlider((int) mouseX); return true; }
        return false;
    }

    public boolean method_25406(class_11909 click) {
        return stopDragging();
    }

    public boolean method_25406(double mouseX, double mouseY, int button) {
        return button == 0 && stopDragging();
    }

    /** Same descriptor across supported releases. */
    public boolean method_25401(double mouseX, double mouseY, double horizontal, double vertical) {
        if (profileModal || contextModule.length() > 0) return true;
        int amount = (int) Math.round(vertical * 28);
        if (amount == 0) amount = vertical > 0 ? 18 : -18;
        if (page == HUD_EDITOR) {
            int[] bounds = hudSettingsBounds();
            if (inside(mouseX, mouseY, bounds[0], bounds[1], bounds[2], bounds[3])) {
                hudSettingsScroll = clamp(hudSettingsScroll - amount, 0, hudSettingsMaxScroll(bounds[2], bounds[3]));
                return true;
            }
        }
        if (page == MODULES && inside(mouseX, mouseY, contentX, moduleListTop(), contentW, moduleListBottom() - moduleListTop())) {
            moduleScroll = clamp(moduleScroll - amount, 0, Math.max(0, moduleContentHeight() - moduleViewportHeight()));
            return true;
        }
        if (page == PROFILES) {
            profileScroll = Math.max(0, profileScroll - amount);
            return true;
        }
        return false;
    }

    /** Older one-axis scroll callback. */
    public boolean method_25401(double mouseX, double mouseY, double amount) {
        return method_25401(mouseX, mouseY, 0, amount);
    }

    private void layout(Object context) {
        int[] size = screenSize(context);
        panelW = Math.max(270, Math.min(720, size[0] - 56));
        panelH = Math.max(230, Math.min(440, size[1] - 48));
        panelX = (size[0] - panelW) / 2;
        panelY = (size[1] - panelH) / 2;
        sidebarW = panelW < 520 ? 58 : 158;
        contentX = panelX + sidebarW;
        contentY = panelY + HEADER_H;
        contentW = panelW - sidebarW;
        contentH = panelH - HEADER_H - FOOTER_H;
    }

    /** 0..1 ease-out progress of the opening animation (instant with reduced motion). */
    private float openProgress() {
        if (AstraConfig.get("ui.reducedMotion", false)) return 1f;
        float t = Math.min(1f, (System.nanoTime() - openedAt) / 260_000_000f);
        float inv = 1f - t;
        return 1f - inv * inv * inv;
    }

    /** Seconds since the menu opened, used for looping ambient animations. */
    private float time() {
        return (System.nanoTime() - openedAt) / 1_000_000_000f;
    }

    private void render(class_332 context, int mouseX, int mouseY) {
        int[] size = screenSize(context);
        AstraDraw.fill(context, 0, 0, size[0], size[1], AstraDraw.withAlpha(AstraTheme.BACKDROP, 0.35f + 0.65f * openProgress()));
        // Soft orange glow behind the panel.
        AstraDraw.gradient(context, 0, size[1] - size[1] / 3, size[0], size[1] / 3, 0x00e87924, 0x22e87924);
        AstraComponents.panel(context, panelX, panelY, panelW, panelH);
        AstraDraw.fill(context, panelX + 1, panelY + 8, contentX, panelY + panelH - 8, AstraTheme.SIDEBAR);
        AstraDraw.fill(context, panelX + 8, panelY + 1, contentX, panelY + 8, AstraTheme.SIDEBAR);
        AstraDraw.fill(context, panelX + 8, panelY + panelH - 8, contentX, panelY + panelH - 1, AstraTheme.SIDEBAR);
        drawAccentStrip(context);
        AstraDraw.fill(context, contentX, panelY + 1, contentX + 1, panelY + panelH - 1, AstraTheme.DIVIDER);
        drawSidebar(context, mouseX, mouseY);
        drawHeader(context, mouseX, mouseY);
        boolean contentClipped = AstraDraw.scissor(context, contentX + 1, contentY + 1,
            contentX + contentW - 1, panelY + panelH - FOOTER_H);
        switch (page) {
            case DASHBOARD -> drawDashboard(context, mouseX, mouseY);
            case MODULES -> drawModules(context, mouseX, mouseY);
            case HUD_EDITOR -> drawHudEditor(context, mouseX, mouseY);
            case PROFILES -> drawProfiles(context, mouseX, mouseY);
            case SETTINGS -> drawSettings(context, mouseX, mouseY);
            default -> drawDashboard(context, mouseX, mouseY);
        }
        if (contentClipped) AstraDraw.disableScissor(context);
        drawFooter(context);
        if (!contextModule.isEmpty()) drawContextMenu(context, mouseX, mouseY);
        if (profileModal) drawProfileModal(context, mouseX, mouseY);
        drawNotifications(context);
        updateTooltipTarget(mouseX, mouseY);
        drawTooltip(context, mouseX, mouseY);
    }

    /** Subtle animated 1px accent line along the top edge inside the rounded corners. */
    private void drawAccentStrip(Object context) {
        int left = panelX + 12;
        int width = panelW - 24;
        AstraDraw.fill(context, left, panelY + 1, left + width, panelY + 2, AstraDraw.withAlpha(AstraTheme.ACCENT, 0.55f));
        if (AstraConfig.get("ui.reducedMotion", false)) return;
        float phase = (time() * 0.45f) % 1.6f - 0.3f;
        int shineW = Math.max(36, width / 5);
        int shineX = left + (int) (phase * width);
        int from = Math.max(left, shineX);
        int to = Math.min(left + width, shineX + shineW);
        if (to > from) AstraDraw.fill(context, from, panelY + 1, to, panelY + 2, AstraTheme.ACCENT_BRIGHT);
    }

    private void drawSidebar(class_332 context, int mouseX, int mouseY) {
        int left = panelX + 16;
        int brandY = panelY + 15;
        AstraDraw.panel(context, left, brandY + 1, 25, 25, AstraTheme.SURFACE_RAISED, AstraTheme.BORDER, 6);
        AstraIcons.draw(context, "dashboard", left + 6, brandY + 7, AstraTheme.TEXT);
        if (sidebarW > 100) {
            AstraDraw.textMedium(context, "ASTRA", left + 34, brandY + 2, AstraTheme.TEXT, false);
            int width = AstraDraw.textWidth("ASTRA", AstraTheme.FONT_MEDIUM);
            AstraDraw.textMedium(context, "CLIENT", left + 34 + width + 5, brandY + 2, AstraTheme.ACCENT, false);
            AstraComponents.section(context, "IN-GAME", left + 34, brandY + 16);
        }

        String[] labels = {"Start", "Moduły", "Edytor HUD", "Profile", "Ustawienia"};
        String[] icons = {"dashboard", "modules", "hud", "profiles", "settings"};
        int[] pages = {DASHBOARD, MODULES, HUD_EDITOR, PROFILES, SETTINGS};
        int startY = panelY + 72;
        AstraComponents.section(context, "NAWIGACJA", left, startY);
        startY += 20;
        for (int i = 0; i < pages.length; i++) {
            int y = startY + i * 37;
            boolean selected = page == pages[i];
            boolean hovered = inside(mouseX, mouseY, panelX + 8, y, sidebarW - 16, 32);
            if (selected || hovered) {
                int fill = selected ? AstraTheme.SURFACE_SELECTED : AstraTheme.SURFACE_HOVER;
                AstraDraw.panel(context, panelX + 8, y, sidebarW - 16, 32, fill,
                    selected ? AstraTheme.BORDER : 0x00000000, 6);
            }
            if (selected) {
                long now = System.nanoTime();
                float dt = lastFrameNanos == 0 ? 1f : Math.min(0.1f, (now - lastFrameNanos) / 1_000_000_000f);
                lastFrameNanos = now;
                if (navIndicatorY < 0 || AstraConfig.get("ui.reducedMotion", false)) navIndicatorY = y;
                else navIndicatorY += (y - navIndicatorY) * (1f - (float) Math.exp(-dt / 0.07f));
                int iy = Math.round(navIndicatorY);
                AstraDraw.fill(context, panelX + 8, iy + 7, panelX + 11, iy + 25, AstraTheme.ACCENT);
            }
            AstraIcons.draw(context, icons[i], panelX + 20, y + 9,
                selected ? AstraTheme.ACCENT : hovered ? AstraTheme.TEXT : AstraTheme.TEXT_SECONDARY);
            if (sidebarW > 100) {
                AstraDraw.text(context, fitText(labels[i], sidebarW - 78), panelX + 43, y + 12,
                    selected ? AstraTheme.TEXT : AstraTheme.TEXT_SECONDARY, false);
                if (i == MODULES) {
                    String count = Integer.toString(AstraModules.enabledCount());
                    AstraDraw.text(context, count, panelX + sidebarW - 27 - AstraDraw.textWidth(count), y + 12, AstraTheme.TEXT_MUTED, false);
                }
            }
        }

        int tipY = panelY + panelH - FOOTER_H - 62;
        if (sidebarW > 100 && tipY > startY + 170) {
            AstraDraw.fill(context, left, tipY, panelX + sidebarW - 16, tipY + 1, AstraTheme.DIVIDER);
            AstraComponents.section(context, "AKTYWNY PROFIL", left, tipY + 13);
            AstraDraw.textMedium(context, fitText(AstraConfig.activeProfile(), sidebarW - 34, AstraTheme.FONT_MEDIUM),
                left, tipY + 31, AstraTheme.TEXT_SECONDARY, false);
        }
    }

    private void drawHeader(class_332 context, int mouseX, int mouseY) {
        AstraDraw.fill(context, contentX + 1, panelY + HEADER_H, panelX + panelW - 1, panelY + HEADER_H + 1, AstraTheme.DIVIDER);
        int closeX = panelX + panelW - 36;
        int searchW = Math.min(220, Math.max(100, contentW / 3));
        int searchX = closeX - searchW - 12;
        if (contentW > 430) {
            AstraDraw.text(context, "ASTRA", contentX + 21, panelY + 20, AstraTheme.TEXT_MUTED, false);
            AstraIcons.draw(context, "chevron", contentX + 62, panelY + 18, AstraTheme.TEXT_QUIET);
            int titleX = contentX + 81;
            int available = Math.max(0, searchX - titleX - 28);
            String title = fitText(pageName(page), Math.min(available, 92), AstraTheme.FONT_MEDIUM);
            AstraDraw.textMedium(context, title, titleX, panelY + 20, AstraTheme.TEXT, false);
            int detailX = titleX + AstraDraw.textWidth(title, AstraTheme.FONT_MEDIUM) + 9;
            AstraDraw.text(context, " /  " + fitText(pageDetail(), searchX - detailX - 18), detailX,
                panelY + 20, AstraTheme.TEXT_MUTED, false);
        } else {
            AstraDraw.textMedium(context, pageName(page), contentX + 12, panelY + 20, AstraTheme.TEXT, false);
        }

        AstraComponents.iconButton(context, "close", closeX, panelY + 10, 25,
            inside(mouseX, mouseY, closeX, panelY + 10, 25, 25), "top.close");
        AstraComponents.search(context, searchX, panelY + 10, searchW, 27, query, searchFocused);
        boolean inWorld = AstraClient.playerPosition() != null;
        String status = inWorld ? "W GRZE" : "MENU";
        if (contentW > 430) {
            int statusX = searchX - AstraDraw.textWidth(status) - 23;
            AstraDraw.fill(context, statusX, panelY + 22, statusX + 5, panelY + 27,
                inWorld ? AstraTheme.SUCCESS : AstraTheme.TEXT_QUIET);
            AstraDraw.text(context, status, statusX + 10, panelY + 20, AstraTheme.TEXT_MUTED, false);
        }
    }

    private void drawDashboard(class_332 context, int mouseX, int mouseY) {
        int x = contentX + 24;
        int y = contentY + 22;
        int w = contentW - 48;
        boolean compact = contentH < 330;
        AstraComponents.section(context, "ASTRA CLIENT  /  GOTOWY DO GRY", x, y);
        AstraDraw.textMedium(context, fitText("Twoje ustawienia,", w, AstraTheme.FONT_MEDIUM), x, y + 25, AstraTheme.TEXT, false);
        AstraDraw.textMedium(context, fitText(AstraConfig.activeProfile() + ".", w, AstraTheme.FONT_MEDIUM), x, y + 45, AstraTheme.ACCENT, false);
        AstraDraw.text(context, fitText("Proste narzędzia i czytelny HUD, zawsze pod ręką.", w), x, y + 66, AstraTheme.TEXT_SECONDARY, false);

        int heroY = y + (compact ? 82 : 94);
        int heroH = compact ? 92 : Math.min(150, Math.max(116, contentH / 2));
        AstraComponents.surface(context, x, heroY, w, heroH, false, null);
        AstraComponents.section(context, "AKTYWNY PROFIL", x + 18, heroY + 18);
        AstraDraw.textMedium(context, fitText(AstraConfig.activeProfile(), w - 36, AstraTheme.FONT_MEDIUM), x + 18, heroY + 39, AstraTheme.TEXT, false);
        if (!compact) AstraDraw.text(context, fitText("Ustawienia zapisują się osobno dla każdego profilu.", w - 36),
            x + 18, heroY + 57, AstraTheme.TEXT_MUTED, false);

        int metricsY = heroY + heroH - (compact ? 28 : 35);
        if (w < 300) {
            int secondMetricX = x + Math.max(98, w - 106);
            drawMetric(context, x + 18, metricsY, "MODUŁY", AstraModules.enabledCount() + " aktywne", secondMetricX - x - 38);
            drawMetric(context, secondMetricX, metricsY, "PROFILE", Integer.toString(AstraConfig.profiles().size()), x + w - secondMetricX - 18);
        } else {
            int first = 18;
            int second = Math.max(146, w / 3);
            int third = Math.max(284, w * 2 / 3);
            drawMetric(context, x + first, metricsY, "MODUŁY", AstraModules.enabledCount() + " aktywne", second - first - 14);
            drawMetric(context, x + second, metricsY, "PROFILE", AstraConfig.profiles().size() + " zapisane", third - second - 14);
            drawMetric(context, x + third, metricsY, "SKRÓT", AstraKeybinds.boundKeyLabel(AstraClient.gameOptions()), w - third - 18);
        }

        int actionY = heroY + heroH + (compact ? 13 : 20);
        int buttonW = Math.min(164, Math.max(72, (w - 10) / 2));
        String modulesLabel = buttonW < 120 ? "Moduły" : "Otwórz moduły";
        AstraComponents.button(context, modulesLabel, x, actionY, buttonW, 31, true,
            inside(mouseX, mouseY, x, actionY, buttonW, 31), "dashboard.modules");
        AstraComponents.button(context, "Edytuj HUD", x + buttonW + 10, actionY, buttonW, 31, false,
            inside(mouseX, mouseY, x + buttonW + 10, actionY, buttonW, 31), "dashboard.hud");

        int noteY = actionY + 56;
        if (!compact && noteY + 20 < contentY + contentH) {
            AstraIcons.draw(context, "info", x, noteY, AstraTheme.TEXT_MUTED);
            AstraDraw.text(context, fitText("Menu otworzysz w dowolnej chwili klawiszem "
                + AstraKeybinds.boundKeyLabel(AstraClient.gameOptions()) + ".", w - 25),
                x + 21, noteY + 3, AstraTheme.TEXT_MUTED, false);
        }
    }

    private void drawMetric(Object context, int x, int y, String label, String value, int maximumWidth) {
        AstraComponents.section(context, label, x, y);
        AstraDraw.text(context, fitText(value, maximumWidth), x, y + 13, AstraTheme.TEXT_SECONDARY, false);
    }

    private void drawModules(class_332 context, int mouseX, int mouseY) {
        int x = contentX + 24;
        int w = contentW - 48;
        int y = contentY + 17;
        AstraDraw.textMedium(context, "Moduły", x, y, AstraTheme.TEXT, false);
        AstraDraw.text(context, fitText("Drobne usprawnienia klienta, zebrane w jednym miejscu.", w),
            x, y + 18, AstraTheme.TEXT_MUTED, false);
        drawCategoryChips(context, x, y + 40, mouseX, mouseY);

        int top = moduleListTop();
        int bottom = moduleListBottom();
        AstraDraw.scissor(context, contentX + 8, top, contentX + contentW - 8, bottom);
        List<ModuleRow> rows = moduleRows();
        for (ModuleRow row : rows) {
            int rowX = contentX + 12;
            int rowWidth = contentW - 24;
            boolean rowClipped = AstraDraw.scissor(context, rowX + 1, row.y() + 1,
                rowX + rowWidth - 1, row.y() + row.height());
            drawModuleRow(context, row, mouseX, mouseY);
            if (rowClipped) AstraDraw.disableScissor(context);
        }
        AstraDraw.disableScissor(context);
        AstraComponents.scrollbar(context, contentX + contentW - 7, top, bottom - top,
            moduleContentHeight(), moduleViewportHeight(), moduleScroll);
        if (rows.isEmpty()) drawEmptySearch(context, x, top, w);
    }

    private void drawCategoryChips(Object context, int x, int y, int mouseX, int mouseY) {
        int available = contentW - 48;
        int at = 0;
        int row = 0;
        for (int i = 0; i < MODULE_CATEGORIES.length; i++) {
            int width = MODULE_CATEGORY_WIDTHS[i];
            if (at > 0 && at + width > available) { row++; at = 0; }
            int itemX = x + at;
            int itemY = y + row * 29;
            boolean selected = moduleCategory.equals(MODULE_CATEGORIES[i]);
            boolean hovered = inside(mouseX, mouseY, itemX, itemY, width, 25);
            if (selected || hovered) AstraDraw.panel(context, itemX, itemY, width, 25,
                selected ? AstraTheme.SURFACE_SELECTED : AstraTheme.SURFACE_HOVER,
                selected ? AstraTheme.ACCENT_BORDER : AstraTheme.BORDER, 5);
            String label = fitText(MODULE_CATEGORY_LABELS[i], width - 8, AstraTheme.FONT_MEDIUM);
            AstraDraw.textMedium(context, label, itemX + (width - AstraDraw.textWidth(label, AstraTheme.FONT_MEDIUM)) / 2,
                itemY + 8, selected ? AstraTheme.TEXT : AstraTheme.TEXT_MUTED, false);
            at += width + 6;
        }
    }

    private int moduleCategoryRows() {
        int available = contentW - 48;
        int at = 0;
        int row = 0;
        for (int width : MODULE_CATEGORY_WIDTHS) {
            if (at > 0 && at + width > available) { row++; at = 0; }
            at += width + 6;
        }
        return row + 1;
    }

    private void drawModuleRow(Object context, ModuleRow row, int mouseX, int mouseY) {
        AstraModules.Feature feature = row.feature();
        int x = contentX + 12;
        int w = contentW - 24;
        int y = row.y();
        int h = row.height();
        boolean expanded = feature.id().equals(expandedModule);
        boolean hovered = inside(mouseX, mouseY, x, y, w, Math.min(h, 56));
        if (hovered || expanded) {
            AstraDraw.panel(context, x, y, w, h, expanded ? AstraTheme.SURFACE_SELECTED : AstraTheme.SURFACE,
                expanded ? AstraTheme.BORDER : 0x00000000, 7);
        } else {
            AstraDraw.fill(context, x + 10, y + h - 1, x + w - 10, y + h, AstraTheme.DIVIDER);
        }
        AstraDraw.panel(context, x + 10, y + 13, 29, 29, AstraTheme.SURFACE_RAISED, AstraTheme.BORDER, 6);
        AstraIcons.draw(context, feature.icon(), x + 18, y + 21,
            feature.enabled() ? AstraTheme.ACCENT : AstraTheme.TEXT_SECONDARY);
        int available = Math.max(30, w - 112);
        AstraDraw.textMedium(context, fitText(feature.name(), available, AstraTheme.FONT_MEDIUM), x + 50, y + 15, AstraTheme.TEXT, false);
        AstraDraw.text(context, fitText(feature.description(), available), x + 50, y + 32, AstraTheme.TEXT_MUTED, false);
        AstraComponents.toggle(context, x + w - 39, y + 20, feature.enabled(), hovered);

        if (!expanded) return;
        AstraDraw.fill(context, x + 50, y + 56, x + w - 17, y + 57, AstraTheme.DIVIDER);
        AstraDraw.text(context, fitText(AstraModules.categoryName(feature.category()).toUpperCase(java.util.Locale.ROOT), available),
            x + 50, y + 67, AstraTheme.TEXT_MUTED, false);
        if (feature.category().equals("hud")) {
            int sliderX = x + 190;
            int sliderW = Math.max(70, w - 324);
            AstraDraw.text(context, fitText("Skala " + String.format(java.util.Locale.ROOT, "%.2fx", hudScale()),
                    Math.max(0, sliderX - (x + 50) - 12)),
                x + 50, y + 84, AstraTheme.TEXT_SECONDARY, false);
            AstraComponents.slider(context, sliderX, y + 86, sliderW, hudScale(), 0.7, 1.5, draggingSlider);
            int editorW = 103;
            int editorX = x + w - editorW - 14;
            AstraComponents.button(context, "Edytor HUD", editorX, y + 75, editorW, 26, false,
                inside(mouseX, mouseY, editorX, y + 75, editorW, 26), "module.open-hud");
        } else {
            AstraDraw.text(context, fitText("Ustawienie zapisuje się w profilu " + AstraConfig.activeProfile() + ".", available),
                x + 50, y + 84, AstraTheme.TEXT_SECONDARY, false);
        }
    }

    private void drawEmptySearch(Object context, int x, int y, int width) {
        AstraIcons.draw(context, "search", x + Math.max(8, width / 2 - 15), y + 45, AstraTheme.TEXT_QUIET);
        String text = query.isBlank() ? "Brak modułów w tej kategorii" : "Nie znaleziono pasujących modułów";
        String shown = fitText(text, width - 24);
        AstraDraw.text(context, shown, x + Math.max(12, (width - AstraDraw.textWidth(shown)) / 2), y + 68,
            AstraTheme.TEXT_MUTED, false);
    }

    private List<ModuleRow> moduleRows() {
        List<AstraModules.Feature> features = AstraModules.inCategory(moduleCategory, query);
        List<ModuleRow> rows = new ArrayList<>(features.size());
        int y = moduleListTop() - moduleScroll;
        for (AstraModules.Feature feature : features) {
            int height = feature.id().equals(expandedModule) ? 122 : 56;
            rows.add(new ModuleRow(feature, y, height));
            y += height;
        }
        return rows;
    }

    private int moduleContentHeight() {
        int height = 0;
        for (AstraModules.Feature feature : AstraModules.inCategory(moduleCategory, query))
            height += feature.id().equals(expandedModule) ? 122 : 56;
        return height;
    }

    private int moduleListTop() { return contentY + 57 + moduleCategoryRows() * 29 + 8; }
    private int moduleListBottom() { return panelY + panelH - FOOTER_H - 12; }
    private int moduleViewportHeight() { return Math.max(0, moduleListBottom() - moduleListTop()); }

    private void drawHudEditor(class_332 context, int mouseX, int mouseY) {
        int x = contentX + 24;
        int y = contentY + 18;
        AstraDraw.textMedium(context, "Edytor HUD", x, y, AstraTheme.TEXT, false);
        AstraDraw.text(context, fitText("Przeciągnij podgląd, aby ustawić jego położenie.", contentW - 48),
            x, y + 18, AstraTheme.TEXT_MUTED, false);

        boolean stacked = contentW < 590;
        int gap = 14;
        int settingsW = stacked ? contentW - 48 : Math.min(232, Math.max(205, contentW / 3));
        int previewX = x;
        int previewY = y + 48;
        int previewW = stacked ? contentW - 48 : contentW - 48 - settingsW - gap;
        int previewH = stacked ? clamp(contentH - 287, 96, 230) : contentH - 76;
        previewH = Math.max(96, previewH);
        AstraComponents.surface(context, previewX, previewY, previewW, previewH, false, null);
        AstraComponents.section(context, "PODGLĄD W GRZE", previewX + 15, previewY + 14);

        hudViewportX = previewX + 14;
        hudViewportY = previewY + 34;
        hudViewportW = Math.max(80, previewW - 28);
        hudViewportH = Math.max(70, previewH - 48);
        AstraDraw.panel(context, hudViewportX, hudViewportY, hudViewportW, hudViewportH,
            0xff101214, AstraTheme.DIVIDER, 5);
        int inset = 10;
        AstraDraw.outline(context, hudViewportX + inset, hudViewportY + inset,
            hudViewportW - inset * 2, hudViewportH - inset * 2, 0x1affffff);
        boolean previewClipped = AstraDraw.scissor(context, hudViewportX + 1, hudViewportY + 1,
            hudViewportX + hudViewportW - 1, hudViewportY + hudViewportH - 1);
        drawHudPreview(context, mouseX, mouseY);
        if (previewClipped) AstraDraw.disableScissor(context);

        int settingsX = stacked ? x : previewX + previewW + gap;
        int settingsY = stacked ? previewY + previewH + 12 : previewY;
        int settingsH = stacked ? Math.min(220, contentY + contentH - settingsY) : previewH;
        if (settingsH > 60) drawHudSettings(context, settingsX, settingsY, settingsW, settingsH, mouseX, mouseY);
    }

    private void drawHudPreview(Object context, int mouseX, int mouseY) {
        int inset = 10;
        int innerX = hudViewportX + inset;
        int innerY = hudViewportY + inset;
        int innerW = hudViewportW - inset * 2;
        int innerH = hudViewportH - inset * 2;
        float scale = (float) hudScale();
        hudPreviewW = Math.max(1, Math.min(innerW, Math.round(164 * scale)));
        hudPreviewH = Math.max(1, Math.min(innerH, Math.round(76 * scale)));
        boolean custom = AstraConfig.get("hud.custom", false);
        int x, y;
        if (custom) {
            x = innerX + Math.round(clamp(AstraConfig.get("hud.x", 0), 0, 1000) / 1000f * Math.max(0, innerW - hudPreviewW));
            y = innerY + Math.round(clamp(AstraConfig.get("hud.y", 0), 0, 1000) / 1000f * Math.max(0, innerH - hudPreviewH));
        } else {
            int position = Math.floorMod(AstraConfig.get("hud.position", 0), 4);
            x = position == 1 || position == 3 ? innerX + innerW - hudPreviewW : innerX;
            y = position >= 2 ? innerY + innerH - hudPreviewH : innerY;
        }
        hudPreviewX = clamp(x, innerX, innerX + innerW - hudPreviewW);
        hudPreviewY = clamp(y, innerY, innerY + innerH - hudPreviewH);
        boolean selected = inside(mouseX, mouseY, hudPreviewX, hudPreviewY, hudPreviewW, hudPreviewH);
        AstraDraw.panel(context, hudPreviewX, hudPreviewY, hudPreviewW, hudPreviewH,
            0xe0111416, draggingHud ? AstraTheme.ACCENT : selected ? AstraTheme.ACCENT_BORDER : 0x44666e72, 5);
        AstraDraw.fill(context, hudPreviewX + 1, hudPreviewY + 1, hudPreviewX + 3, hudPreviewY + hudPreviewH - 1, AstraTheme.ACCENT);
        int previewTextW = hudPreviewW - 18;
        if (hudPreviewW >= 36 && hudPreviewH >= 16)
            AstraDraw.textMedium(context, fitText("ASTRA", previewTextW, AstraTheme.FONT_MEDIUM),
                hudPreviewX + 9, hudPreviewY + 7, AstraTheme.TEXT, false);
        if (hudPreviewW >= 36 && hudPreviewH >= 31)
            AstraDraw.text(context, fitText("FPS  —", previewTextW), hudPreviewX + 9, hudPreviewY + 23, AstraTheme.TEXT_SECONDARY, false);
        if (hudPreviewW >= 36 && hudPreviewH >= 44)
            AstraDraw.text(context, fitText("X  —     Y  —     Z  —", previewTextW), hudPreviewX + 9, hudPreviewY + 36, AstraTheme.TEXT_SECONDARY, false);
        if (hudPreviewW >= 36 && hudPreviewH >= 57)
            AstraDraw.text(context, fitText("Dir  —", previewTextW), hudPreviewX + 9, hudPreviewY + 49, AstraTheme.TEXT_MUTED, false);

        if (draggingHud) {
            AstraDraw.fill(context, hudViewportX + hudViewportW / 2, hudViewportY + 10,
                hudViewportX + hudViewportW / 2 + 1, hudViewportY + hudViewportH - 10, 0x55e87924);
            AstraDraw.fill(context, hudViewportX + 10, hudViewportY + hudViewportH / 2,
                hudViewportX + hudViewportW - 10, hudViewportY + hudViewportH / 2 + 1, 0x55e87924);
            AstraDraw.text(context, fitText("PRZECIĄGNIJ  ·  ESC ZAPISUJE", hudViewportW - 24), hudViewportX + 12,
                hudViewportY + hudViewportH - 13, AstraTheme.TEXT_MUTED, false);
        }
    }

    private void drawHudSettings(Object context, int x, int y, int width, int height, int mouseX, int mouseY) {
        AstraComponents.surface(context, x, y, width, height, false, null);
        int left = x + 13;
        AstraComponents.section(context, "WIDGETY", left, y + 15);
        AstraDraw.text(context, "Snap", x + width - 77, y + 16, AstraTheme.TEXT_MUTED, false);
        AstraComponents.toggle(context, x + width - 42, y + 12, AstraConfig.get("hud.snap", true),
            inside(mouseX, mouseY, x + width - 44, y + 10, 32, 20));
        int rowSpacing = height < 245 ? 15 : 20;
        int contentBottom = 33 + widgetsHeight(rowSpacing) + 8 + 32 + 20;
        hudSettingsScroll = clamp(hudSettingsScroll, 0, Math.max(0, contentBottom - (height - 7)));
        boolean clipped = AstraDraw.scissor(context, x + 6, y + 29, x + width - 6, y + height - 7);
        String[][] widgets = AstraHud.WIDGETS;
        int rowY = y + 33 - hudSettingsScroll;
        for (int i = 0; i < widgets.length; i++) {
            String key = widgets[i][0];
            int currentY = rowY + i * rowSpacing;
            AstraDraw.text(context, fitText(widgets[i][1], width - 66), left, currentY + 4, AstraTheme.TEXT_SECONDARY, false);
            AstraComponents.toggle(context, x + width - 43, currentY + 2, AstraHud.widget(key),
                inside(mouseX, mouseY, x + width - 45, currentY, 32, 20));
        }
        int scaleY = rowY + widgets.length * rowSpacing + 8;
        if (scaleY + 38 < y + height) {
            AstraDraw.textMedium(context, "Skala", left, scaleY, AstraTheme.TEXT, false);
            String value = String.format(java.util.Locale.ROOT, "%.2fx", hudScale());
            String shownValue = fitText(value, 48);
            AstraDraw.text(context, shownValue, x + width - 13 - AstraDraw.textWidth(shownValue), scaleY, AstraTheme.TEXT_MUTED, false);
            AstraComponents.slider(context, left, scaleY + 17, width - 26, hudScale(), 0.7, 1.5, draggingSlider);
        }
        int anchorsY = scaleY + 32;
        if (anchorsY + 26 < y + height) {
            AstraDraw.text(context, "Pos.", left, anchorsY + 1, AstraTheme.TEXT_MUTED, false);
            String[] labels = {"LG", "PG", "LD", "PD"};
            int[] controls = hudAnchorLayout(x, width);
            int segmentX = controls[0];
            int segmentWidth = controls[1];
            int itemWidth = (segmentWidth - 12) / 4;
            int hoverIndex = -1;
            for (int i = 0; i < 4; i++) if (inside(mouseX, mouseY, segmentX + i * (itemWidth + 4), anchorsY - 4, itemWidth, 23)) hoverIndex = i;
            int selected = AstraConfig.get("hud.custom", false) ? -1 : Math.floorMod(AstraConfig.get("hud.position", 0), 4);
            AstraComponents.segmented(context, labels, selected, segmentX, anchorsY - 4, segmentWidth, 23, hoverIndex);
            int resetX = controls[2];
            AstraDraw.panel(context, resetX, anchorsY - 4, 47, 23, AstraTheme.SURFACE,
                AstraTheme.BORDER, 4);
            AstraDraw.text(context, fitText("Reset", 31), resetX + 8, anchorsY + 4, AstraTheme.TEXT_SECONDARY, false);
        }
        if (clipped) AstraDraw.disableScissor(context);
        AstraComponents.scrollbar(context, x + width - 6, y + 29, height - 36,
            contentBottom, Math.max(0, height - 36), hudSettingsScroll);
    }

    private int widgetsHeight(int rowSpacing) { return AstraHud.WIDGETS.length * rowSpacing; }

    private int[] hudSettingsBounds() {
        boolean stacked = contentW < 590;
        int x = contentX + 24;
        int y = contentY + 18;
        int width = stacked ? contentW - 48 : Math.min(232, Math.max(205, contentW / 3));
        int previewW = stacked ? contentW - 48 : contentW - 48 - width - 14;
        int previewY = y + 48;
        int previewH = stacked ? clamp(contentH - 287, 96, 230) : Math.max(140, contentH - 76);
        int settingsX = stacked ? x : x + previewW + 14;
        int settingsY = stacked ? previewY + previewH + 12 : previewY;
        int settingsH = stacked ? Math.min(220, Math.max(0, contentY + contentH - settingsY)) : previewH;
        return new int[] {settingsX, settingsY, width, settingsH};
    }

    private int hudSettingsMaxScroll(int width, int height) {
        int rowSpacing = height < 245 ? 15 : 20;
        int contentBottom = 33 + widgetsHeight(rowSpacing) + 8 + 32 + 20;
        return Math.max(0, contentBottom - (height - 7));
    }

    private int[] hudAnchorLayout(int x, int width) {
        int resetX = x + width - 13 - 47;
        int segmentWidth = Math.max(96, Math.min(140, resetX - 4 - (x + 13)));
        int segmentX = resetX - 4 - segmentWidth;
        return new int[] {segmentX, segmentWidth, resetX};
    }

    private void drawProfiles(class_332 context, int mouseX, int mouseY) {
        int x = contentX + 24;
        int y = contentY + 20;
        int width = contentW - 48;
        boolean compact = width < 360;
        AstraDraw.textMedium(context, fitText("Profile", width, AstraTheme.FONT_MEDIUM), x, y, AstraTheme.TEXT, false);
        if (contentW > 400) AstraDraw.text(context, fitText("Każdy profil zapamiętuje widoczność modułów i układ HUD-u.", Math.max(0, contentW - 180)),
            x, y + 18, AstraTheme.TEXT_MUTED, false);
        int buttonW = Math.min(118, Math.max(88, (contentW - 64) / 2));
        int buttonX = contentX + contentW - 24 - buttonW;
        int buttonY = y - 5;
        AstraComponents.button(context, buttonW < 112 ? "Nowy" : "Nowy profil", buttonX, buttonY, buttonW, 28, true,
            inside(mouseX, mouseY, buttonX, buttonY, buttonW, 28), "profiles.new");

        int listY = y + 47;
        int listBottom = panelY + panelH - FOOTER_H - 12;
        AstraDraw.scissor(context, contentX + 8, listY, contentX + contentW - 8, listBottom);
        List<String> profiles = AstraConfig.profiles();
        String active = AstraConfig.activeProfile();
        int rowH = 64;
        int rowY = listY - profileScroll;
        for (int i = 0; i < profiles.size(); i++) {
            String name = profiles.get(i);
            boolean selected = name.equals(active);
            boolean hovered = inside(mouseX, mouseY, contentX + 12, rowY, contentW - 24, rowH - 5);
            if (selected || hovered) AstraDraw.panel(context, contentX + 12, rowY, contentW - 24, rowH - 5,
                selected ? AstraTheme.SURFACE_SELECTED : AstraTheme.SURFACE,
                selected ? AstraTheme.ACCENT_BORDER : AstraTheme.BORDER, 7);
            AstraDraw.panel(context, contentX + 24, rowY + 13, 32, 32, AstraTheme.SURFACE_RAISED, AstraTheme.BORDER, 6);
            AstraIcons.draw(context, "profiles", contentX + 34, rowY + 23, selected ? AstraTheme.ACCENT : AstraTheme.TEXT_SECONDARY);
            int textWidth = Math.max(30, contentW - (contentW > 400 ? 180 : 132));
            AstraDraw.textMedium(context, fitText(name, textWidth, AstraTheme.FONT_MEDIUM), contentX + 68, rowY + 17, AstraTheme.TEXT, false);
            AstraDraw.text(context, fitText(profileDescription(name), textWidth), contentX + 68, rowY + 35, AstraTheme.TEXT_MUTED, false);
            if (selected) {
                AstraIcons.draw(context, "check", contentX + contentW - 42, rowY + 24, AstraTheme.ACCENT);
                if (contentW > 400) AstraDraw.text(context, "AKTYWNY", contentX + contentW - 102, rowY + 25, AstraTheme.TEXT_MUTED, false);
            }
            rowY += rowH;
        }
        AstraDraw.disableScissor(context);
        profileScroll = clamp(profileScroll, 0, Math.max(0, profiles.size() * rowH - (listBottom - listY)));
        AstraComponents.scrollbar(context, contentX + contentW - 7, listY, listBottom - listY,
            profiles.size() * rowH, listBottom - listY, profileScroll);
    }

    private String profileDescription(String name) {
        return switch (name) {
            case "Default" -> "Pełny układ klienta Astra";
            case "Minimal" -> "Najważniejsze elementy HUD-u";
            case "Competitive" -> "Mniej informacji na ekranie";
            default -> "Własny profil ustawień";
        };
    }

    private void drawSettings(class_332 context, int mouseX, int mouseY) {
        int x = contentX + 24;
        int y = contentY + 20;
        int width = contentW - 48;
        boolean compact = width < 360;
        AstraDraw.textMedium(context, fitText("Ustawienia", width, AstraTheme.FONT_MEDIUM), x, y, AstraTheme.TEXT, false);
        AstraDraw.text(context, fitText("Skróty i zachowanie interfejsu Astra.", width), x, y + 18, AstraTheme.TEXT_MUTED, false);

        int rowY = y + 52;
        AstraComponents.section(context, "STEROWANIE", x, rowY);
        rowY += 21;
        int controlHeight = compact ? 78 : 60;
        AstraComponents.surface(context, x, rowY, width, controlHeight, false, null);
        int keyW = compact ? Math.min(134, width - 30) : 116;
        int keyX = compact ? x + 15 : x + width - keyW - 12;
        AstraDraw.textMedium(context, fitText("Otwórz menu Astra", width - (compact ? 30 : keyW + 39), AstraTheme.FONT_MEDIUM),
            x + 15, rowY + (compact ? 10 : 14), AstraTheme.TEXT, false);
        if (!compact) AstraDraw.text(context, fitText("Skrót jest też widoczny w Opcje → Sterowanie → Różne.", width - keyW - 39), x + 15, rowY + 33,
            AstraTheme.TEXT_MUTED, false);
        int keyY = compact ? rowY + 39 : rowY + 17;
        AstraComponents.keybind(context, AstraKeybinds.boundKeyLabel(AstraClient.gameOptions()),
            keyX, keyY, keyW, 27, listeningForKey,
            inside(mouseX, mouseY, keyX, keyY, keyW, 27), "settings.keybind");

        rowY += controlHeight + 22;
        AstraComponents.section(context, "WYGLĄD", x, rowY);
        rowY += 21;
        int appearanceHeight = compact ? 50 : 54;
        AstraComponents.surface(context, x, rowY, width, appearanceHeight, false, null);
        AstraDraw.textMedium(context, fitText("Ogranicz animacje", width - 76, AstraTheme.FONT_MEDIUM), x + 15, rowY + 13, AstraTheme.TEXT, false);
        if (!compact) AstraDraw.text(context, fitText("Wyłącza ruchome stany na słabszym sprzęcie.", width - 76),
            x + 15, rowY + 31, AstraTheme.TEXT_MUTED, false);
        AstraComponents.toggle(context, x + width - 44, rowY + 18,
            AstraConfig.get("ui.reducedMotion", false), inside(mouseX, mouseY, x + width - 46, rowY + 15, 32, 22));

        rowY += appearanceHeight + 22;
        AstraComponents.section(context, "INFORMACJE", x, rowY);
        rowY += 20;
        AstraDraw.text(context, fitText("Astra Client  " + AstraRuntime.ASTRA_VERSION, width), x, rowY, AstraTheme.TEXT_SECONDARY, false);
        if (!compact) AstraDraw.text(context, fitText("Ustawienia są przechowywane w katalogu profilu gry.", width), x, rowY + 18, AstraTheme.TEXT_MUTED, false);
    }

    private void drawFooter(Object context) {
        int y = panelY + panelH - FOOTER_H;
        AstraDraw.fill(context, panelX + 1, y, panelX + panelW - 1, y + 1, AstraTheme.DIVIDER);
        String hint = "MENU  " + AstraKeybinds.boundKeyLabel(AstraClient.gameOptions());
        String close = "ESC  ZAMKNIJ";
        AstraDraw.text(context, fitText(hint, Math.max(0, panelW - sidebarW - AstraDraw.textWidth(close) - 64)),
            contentX + 18, y + 10, AstraTheme.TEXT_MUTED, false);
        AstraDraw.text(context, close, panelX + panelW - 16 - AstraDraw.textWidth(close), y + 10, AstraTheme.TEXT_MUTED, false);
    }

    private void drawContextMenu(Object context, int mouseX, int mouseY) {
        AstraModules.Feature feature = AstraModules.byId(contextModule);
        if (feature == null) { contextModule = ""; return; }
        int width = 154;
        int height = 112;
        int x = clamp(contextX, panelX + 8, panelX + panelW - width - 8);
        int y = clamp(contextY, panelY + 8, panelY + panelH - FOOTER_H - height - 8);
        AstraDraw.panel(context, x, y, width, height, AstraTheme.SURFACE_RAISED, AstraTheme.BORDER_HOVER, 7);
        String[] labels = {feature.enabled() ? "Wyłącz moduł" : "Włącz moduł", "Pokaż ustawienia",
            AstraConfig.get("ui.favorite." + feature.id(), false) ? "Usuń z ulubionych" : "Dodaj do ulubionych", "Przywróć domyślne"};
        for (int i = 0; i < labels.length; i++) {
            int rowY = y + 7 + i * 25;
            boolean hover = inside(mouseX, mouseY, x + 5, rowY, width - 10, 23);
            AstraComponents.contextItem(context, labels[i], x + 5, rowY, width - 10, 23, hover, i == 3);
        }
    }

    private void drawProfileModal(Object context, int mouseX, int mouseY) {
        int modalW = Math.min(306, panelW - 24);
        int x = panelX + (panelW - modalW) / 2;
        int y = panelY + (panelH - 158) / 2;
        AstraDraw.fill(context, panelX + 1, panelY + 1, panelX + panelW - 1, panelY + panelH - 1, 0x99000000);
        AstraComponents.modal(context, x, y, modalW, 158);
        AstraDraw.textMedium(context, fitText("Nowy profil", modalW - 40, AstraTheme.FONT_MEDIUM), x + 20, y + 20, AstraTheme.TEXT, false);
        AstraDraw.text(context, fitText("Utworzy kopię bieżących ustawień.", modalW - 40), x + 20, y + 40, AstraTheme.TEXT_MUTED, false);
        AstraComponents.textInput(context, x + 20, y + 66, modalW - 40, 32, profileInput, "Nazwa profilu", true);
        AstraDraw.text(context, fitText("2–24 znaki · litery, cyfry i myślnik", modalW - 40),
            x + 20, y + 108, AstraTheme.TEXT_MUTED, false);
        int actionsX = x + modalW - 200;
        AstraComponents.button(context, "Anuluj", actionsX, y + 124, 82, 25, false,
            inside(mouseX, mouseY, actionsX, y + 124, 82, 25), "profiles.cancel");
        AstraComponents.button(context, "Utwórz", actionsX + 91, y + 124, 88, 25, true,
            inside(mouseX, mouseY, actionsX + 91, y + 124, 88, 25), "profiles.create");
    }

    private void drawNotifications(Object context) {
        List<AstraNotifications.Entry> entries = AstraNotifications.active();
        int x = panelX + panelW - 258;
        int y = panelY + HEADER_H + 10;
        for (AstraNotifications.Entry entry : entries) {
            AstraDraw.panel(context, x, y, 240, 45, AstraTheme.SURFACE_RAISED, AstraTheme.BORDER, 7);
            AstraDraw.fill(context, x + 1, y + 9, x + 3, y + 36, entry.color());
            AstraDraw.textMedium(context, fitText(entry.title(), 216, AstraTheme.FONT_MEDIUM), x + 12, y + 10, AstraTheme.TEXT, false);
            AstraDraw.text(context, fitText(entry.detail(), 216), x + 12, y + 27, AstraTheme.TEXT_MUTED, false);
            y += 51;
        }
    }

    private void drawTooltip(Object context, int mouseX, int mouseY) {
        if (hoveredControl.isEmpty()) return;
        long now = System.currentTimeMillis();
        if (!hoveredControl.equals(tooltipId)) {
            tooltipId = hoveredControl;
            tooltipSince = now;
            return;
        }
        if (now - tooltipSince < 500) return;
        String text = tooltipText(tooltipId);
        int width = Math.min(280, AstraDraw.textWidth(text) + 18);
        int x = clamp(mouseX + 12, panelX + 6, panelX + panelW - width - 6);
        int y = clamp(mouseY + 15, panelY + 6, panelY + panelH - FOOTER_H - 29);
        AstraComponents.tooltip(context, text, x, y, width);
    }

    private String tooltipText(String id) {
        AstraModules.Feature feature = AstraModules.byId(id);
        return feature == null ? id : feature.description();
    }

    private boolean handleClick(int mouseX, int mouseY, int button) {
        layout(null);
        if (profileModal) return clickProfileModal(mouseX, mouseY);
        if (!contextModule.isEmpty()) {
            if (button == 0) return clickContextMenu(mouseX, mouseY);
            contextModule = "";
            return true;
        }
        if (button == 0 && !inside(mouseX, mouseY, panelX, panelY, panelW, panelH)) {
            close();
            return true;
        }
        if (button != 0) {
            if (page == MODULES && button == 1) {
                for (ModuleRow row : moduleRows()) {
                    if (inside(mouseX, mouseY, contentX + 12, row.y(), contentW - 24, Math.min(row.height(), 56))) {
                        contextModule = row.feature().id();
                        contextX = mouseX;
                        contextY = mouseY;
                        return true;
                    }
                }
            }
            return false;
        }

        int closeX = panelX + panelW - 36;
        if (inside(mouseX, mouseY, closeX, panelY + 10, 25, 25)) { close(); return true; }
        int searchW = Math.min(220, Math.max(100, contentW / 3));
        int searchX = closeX - searchW - 12;
        searchFocused = inside(mouseX, mouseY, searchX, panelY + 10, searchW, 27);
        if (searchFocused) { if (page != MODULES) setPage(MODULES); searchFocused = true; return true; }

        int left = panelX + 8;
        int startY = panelY + 92;
        int[] pages = {DASHBOARD, MODULES, HUD_EDITOR, PROFILES, SETTINGS};
        for (int i = 0; i < pages.length; i++) {
            int y = startY + i * 37;
            if (inside(mouseX, mouseY, left, y, sidebarW - 16, 32)) { setPage(pages[i]); return true; }
        }

        switch (page) {
            case DASHBOARD -> { return clickDashboard(mouseX, mouseY); }
            case MODULES -> { return clickModules(mouseX, mouseY); }
            case HUD_EDITOR -> { return clickHudEditor(mouseX, mouseY); }
            case PROFILES -> { return clickProfiles(mouseX, mouseY); }
            case SETTINGS -> { return clickSettings(mouseX, mouseY); }
            default -> { return false; }
        }
    }

    private boolean clickDashboard(int mouseX, int mouseY) {
        int x = contentX + 24;
        int w = contentW - 48;
        int y = contentY + 22;
        int heroH = Math.min(150, Math.max(116, contentH / 2));
        boolean compact = contentH < 330;
        if (compact) heroH = 92;
        int actionY = y + (compact ? 82 : 94) + heroH + (compact ? 13 : 20);
        int buttonW = Math.min(164, Math.max(72, (w - 10) / 2));
        if (inside(mouseX, mouseY, x, actionY, buttonW, 31)) { setPage(MODULES); return true; }
        if (inside(mouseX, mouseY, x + buttonW + 10, actionY, buttonW, 31)) { setPage(HUD_EDITOR); return true; }
        return false;
    }

    private boolean clickModules(int mouseX, int mouseY) {
        int chipY = contentY + 17 + 40;
        int chipX = contentX + 24;
        int available = contentW - 48;
        int at = 0;
        int categoryRow = 0;
        for (int i = 0; i < MODULE_CATEGORIES.length; i++) {
            int width = MODULE_CATEGORY_WIDTHS[i];
            if (at > 0 && at + width > available) { categoryRow++; at = 0; }
            if (inside(mouseX, mouseY, chipX + at, chipY + categoryRow * 29, width, 25)) {
                moduleCategory = MODULE_CATEGORIES[i];
                moduleScroll = 0;
                return true;
            }
            at += width + 6;
        }
        for (ModuleRow row : moduleRows()) {
            AstraModules.Feature feature = row.feature();
            int x = contentX + 12;
            int w = contentW - 24;
            if (!inside(mouseX, mouseY, x, row.y(), w, row.height())) continue;
            if (inside(mouseX, mouseY, x + w - 49, row.y() + 12, 42, 34)) {
                toggle(feature);
                return true;
            }
            if (feature.id().equals(expandedModule)) {
                int rowX = x;
                int sliderX = rowX + 190;
                int sliderW = Math.max(70, w - 324);
                int editorX = rowX + w - 117;
                if (feature.category().equals("hud") && inside(mouseX, mouseY, sliderX - 6, row.y() + 75, sliderW + 12, 25)) {
                    draggingSlider = true;
                    sliderKind = 0;
                    updateSlider(mouseX);
                    return true;
                }
                if (feature.category().equals("hud") && inside(mouseX, mouseY, editorX, row.y() + 75, 103, 26)) {
                    setPage(HUD_EDITOR);
                    return true;
                }
                expandedModule = "";
            } else expandedModule = feature.id();
            moduleScroll = clamp(moduleScroll, 0, Math.max(0, moduleContentHeight() - moduleViewportHeight()));
            return true;
        }
        return false;
    }

    private boolean clickHudEditor(int mouseX, int mouseY) {
        if (inside(mouseX, mouseY, hudPreviewX, hudPreviewY, hudPreviewW, hudPreviewH)) {
            draggingHud = true;
            dragOffsetX = mouseX - hudPreviewX;
            dragOffsetY = mouseY - hudPreviewY;
            AstraConfig.setDeferred("hud.custom", true);
            moveHud(mouseX, mouseY);
            return true;
        }
        int[] bounds = hudSettingsBounds();
        int settingsX = bounds[0], settingsY = bounds[1], settingsW = bounds[2], settingsH = bounds[3];
        int left = settingsX + 13;
        String[][] widgets = AstraHud.WIDGETS;
        int rowY = settingsY + 33 - hudSettingsScroll;
        int rowSpacing = settingsH < 245 ? 15 : 20;
        for (int i = 0; i < widgets.length; i++) {
            int currentY = rowY + i * rowSpacing;
            if (inside(mouseX, mouseY, settingsX + settingsW - 49, currentY, 38, rowSpacing)) {
                AstraConfig.set(widgets[i][0], !AstraHud.widget(widgets[i][0]));
                AstraNotifications.show("HUD zaktualizowany", widgets[i][1], AstraTheme.ACCENT);
                return true;
            }
        }
        int scaleY = rowY + widgets.length * rowSpacing + 8;
        if (inside(mouseX, mouseY, left - 3, scaleY + 10, settingsW - 20, 24)
            && inside(mouseX, mouseY, settingsX + 6, settingsY + 29, settingsW - 12, settingsH - 36)) {
            draggingSlider = true;
            sliderKind = 0;
            updateSlider(mouseX);
            return true;
        }
        if (inside(mouseX, mouseY, settingsX + settingsW - 45, settingsY + 10, 34, 22)) {
            AstraConfig.set("hud.snap", !AstraConfig.get("hud.snap", true));
            return true;
        }
        int anchorsY = scaleY + 32;
        int[] controls = hudAnchorLayout(settingsX, settingsW);
        int at = controls[0];
        int segmentWidth = controls[1];
        int itemWidth = (segmentWidth - 12) / 4;
        for (int i = 0; i < 4; i++) {
            if (inside(mouseX, mouseY, at + i * (itemWidth + 4), anchorsY - 4, itemWidth, 23)
                && inside(mouseX, mouseY, settingsX + 6, settingsY + 29, settingsW - 12, settingsH - 36)) {
                AstraConfig.set("hud.custom", false);
                AstraConfig.set("hud.position", i);
                return true;
            }
        }
        int resetX = controls[2];
        if (inside(mouseX, mouseY, resetX, anchorsY - 4, 47, 23)
            && inside(mouseX, mouseY, settingsX + 6, settingsY + 29, settingsW - 12, settingsH - 36)) {
            AstraConfig.set("hud.custom", false);
            AstraConfig.set("hud.position", 0);
            AstraConfig.set("hud.x", 0);
            AstraConfig.set("hud.y", 0);
            AstraNotifications.show("Pozycja wyzerowana", "HUD przeniesiono do lewego górnego rogu.", AstraTheme.TEXT_SECONDARY);
            return true;
        }
        return false;
    }

    private boolean clickProfiles(int mouseX, int mouseY) {
        int buttonW = Math.min(118, Math.max(88, (contentW - 64) / 2));
        int x = contentX + contentW - 24 - buttonW;
        int y = contentY + 15;
        if (inside(mouseX, mouseY, x, y, buttonW, 28)) {
            if (AstraConfig.profiles().size() >= 8) {
                AstraNotifications.show("Limit profili", "Możesz mieć maksymalnie 8 profili.", AstraTheme.DANGER);
            } else {
                profileInput = "";
                profileModal = true;
            }
            return true;
        }
        int listY = contentY + 20 + 47;
        int rowY = listY - profileScroll;
        for (String name : AstraConfig.profiles()) {
            if (inside(mouseX, mouseY, contentX + 12, rowY, contentW - 24, 59)) {
                if (AstraConfig.activateProfile(name)) AstraNotifications.show("Profil wczytany", name, AstraTheme.SUCCESS);
                return true;
            }
            rowY += 64;
        }
        return false;
    }

    private boolean clickSettings(int mouseX, int mouseY) {
        int x = contentX + 24;
        int y = contentY + 20;
        int width = contentW - 48;
        int keyY = y + 52 + 21;
        boolean compact = width < 360;
        int controlHeight = compact ? 78 : 60;
        int keyW = compact ? Math.min(134, width - 30) : 116;
        int keyX = compact ? x + 15 : x + width - keyW - 12;
        int keyButtonY = compact ? keyY + 39 : keyY + 17;
        if (inside(mouseX, mouseY, keyX, keyButtonY, keyW, 27)) {
            listeningForKey = true;
            AstraNotifications.show("Zmiana skrótu", "Naciśnij nowy klawisz albo Esc, aby anulować.", AstraTheme.ACCENT);
            return true;
        }
        int appearanceTop = keyY + controlHeight + 22 + 21;
        int toggleY = appearanceTop + 18;
        if (inside(mouseX, mouseY, x + width - 51, toggleY, 42, 28)) {
            boolean reduced = !AstraConfig.get("ui.reducedMotion", false);
            AstraConfig.set("ui.reducedMotion", reduced);
            AstraMotion.setReducedMotion(reduced);
            return true;
        }
        return false;
    }

    private boolean clickProfileModal(int mouseX, int mouseY) {
        int modalW = Math.min(306, panelW - 24);
        int x = panelX + (panelW - modalW) / 2;
        int y = panelY + (panelH - 158) / 2;
        int actionsX = x + modalW - 200;
        if (inside(mouseX, mouseY, actionsX, y + 124, 82, 25)) { profileModal = false; return true; }
        if (inside(mouseX, mouseY, actionsX + 91, y + 124, 88, 25)) { createProfile(); return true; }
        if (inside(mouseX, mouseY, x + 20, y + 66, modalW - 40, 32)) return true;
        if (!inside(mouseX, mouseY, x, y, modalW, 158)) profileModal = false;
        return true;
    }

    private boolean clickContextMenu(int mouseX, int mouseY) {
        AstraModules.Feature feature = AstraModules.byId(contextModule);
        if (feature == null) { contextModule = ""; return true; }
        int x = clamp(contextX, panelX + 8, panelX + panelW - 162);
        int y = clamp(contextY, panelY + 8, panelY + panelH - FOOTER_H - 120);
        if (!inside(mouseX, mouseY, x, y, 154, 112)) { contextModule = ""; return false; }
        int selected = (mouseY - y - 7) / 25;
        contextModule = "";
        switch (selected) {
            case 0 -> toggle(feature);
            case 1 -> { page = MODULES; expandedModule = feature.id(); }
            case 2 -> AstraConfig.set("ui.favorite." + feature.id(), !AstraConfig.get("ui.favorite." + feature.id(), false));
            case 3 -> { AstraConfig.set(feature.setting(), feature.defaultValue()); AstraNotifications.show("Domyślne ustawienia", feature.name(), AstraTheme.TEXT_SECONDARY); }
            default -> { }
        }
        return true;
    }

    private void toggle(AstraModules.Feature feature) {
        boolean enabled = !feature.enabled();
        AstraConfig.set(feature.setting(), enabled);
        AstraNotifications.show(enabled ? "Moduł włączony" : "Moduł wyłączony", feature.name(),
            enabled ? AstraTheme.ACCENT : AstraTheme.TEXT_SECONDARY);
    }

    private void createProfile() {
        if (AstraConfig.createProfile(profileInput)) {
            AstraNotifications.show("Profil utworzony", profileInput.trim(), AstraTheme.SUCCESS);
            profileModal = false;
            profileInput = "";
        } else {
            AstraNotifications.show("Nieprawidłowa nazwa", "Wybierz unikalną nazwę od 2 do 24 znaków.", AstraTheme.DANGER);
        }
    }

    private boolean handleKey(int key) {
        if (listeningForKey) {
            if (key == 256) { listeningForKey = false; return true; }
            if (key == 261) {
                AstraKeybinds.setBoundKey(AstraClient.gameOptions(), 0, 0);
                listeningForKey = false;
                AstraNotifications.show("Skrót usunięty", "Możesz ustawić go ponownie w Sterowaniu.", AstraTheme.TEXT_SECONDARY);
                return true;
            }
            if (key > 0 && AstraKeybinds.setBoundKey(AstraClient.gameOptions(), key, 0)) {
                listeningForKey = false;
                AstraNotifications.show("Skrót zmieniony", AstraKeybinds.boundKeyLabel(AstraClient.gameOptions()), AstraTheme.SUCCESS);
                return true;
            }
            return true;
        }
        if (profileModal) {
            if (key == 256) { profileModal = false; return true; }
            if (key == 257) { createProfile(); return true; }
            if (key == 259 && !profileInput.isEmpty()) profileInput = profileInput.substring(0, profileInput.length() - 1);
            return true;
        }
        if (key == 256) {
            if (!contextModule.isEmpty()) { contextModule = ""; return true; }
            if (searchFocused && !query.isEmpty()) { query = ""; moduleScroll = 0; return true; }
            close();
            return true;
        }
        if (searchFocused && (key == 259 || key == 261)) {
            if (!query.isEmpty()) query = query.substring(0, query.length() - 1);
            moduleScroll = 0;
            return true;
        }
        if (key == 265 && page == MODULES) { moduleScroll = Math.max(0, moduleScroll - 36); return true; }
        if (key == 264 && page == MODULES) {
            moduleScroll = Math.min(Math.max(0, moduleContentHeight() - moduleViewportHeight()), moduleScroll + 36);
            return true;
        }
        return false;
    }

    public boolean method_25400(net.minecraft.class_11905 input) {
        return handleTyped(characterOf(input));
    }

    public boolean method_25400(char character, int modifiers) {
        return handleTyped(character);
    }

    private boolean handleTyped(char character) {
        if (profileModal) {
            if ((Character.isLetterOrDigit(character) || character == ' ' || character == '_' || character == '-')
                && profileInput.length() < 24) profileInput += character;
            return true;
        }
        if (searchFocused && !Character.isISOControl(character) && query.length() < 64) {
            query += character;
            moduleScroll = 0;
            return true;
        }
        return false;
    }

    private char characterOf(Object input) {
        if (input == null) return 0;
        for (String name : new String[] {"comp_4793", "codepoint", "codePoint"}) {
            Field field = AstraClient.findField(input.getClass(), name);
            if (field == null) continue;
            try {
                field.setAccessible(true);
                Object value = field.get(input);
                if (value instanceof Number number) return Character.toChars(number.intValue())[0];
            } catch (ReflectiveOperationException | RuntimeException ignored) { }
        }
        return 0;
    }

    private void moveHud(int mouseX, int mouseY) {
        int inset = 10;
        int innerX = hudViewportX + inset;
        int innerY = hudViewportY + inset;
        int innerW = Math.max(0, hudViewportW - inset * 2);
        int innerH = Math.max(0, hudViewportH - inset * 2);
        int x = mouseX - dragOffsetX;
        int y = mouseY - dragOffsetY;
        int maxX = Math.max(0, innerW - hudPreviewW);
        int maxY = Math.max(0, innerH - hudPreviewH);
        int relativeX = clamp(x - innerX, 0, maxX);
        int relativeY = clamp(y - innerY, 0, maxY);
        boolean snap = AstraConfig.get("hud.snap", true);
        if (snap) {
            int snapX = maxX <= 0 ? 0 : maxX / 2;
            int snapY = maxY <= 0 ? 0 : maxY / 2;
            int threshold = 7;
            if (relativeX <= threshold) relativeX = 0;
            else if (maxX - relativeX <= threshold) relativeX = maxX;
            else if (Math.abs(relativeX - snapX) <= threshold) relativeX = snapX;
            if (relativeY <= threshold) relativeY = 0;
            else if (maxY - relativeY <= threshold) relativeY = maxY;
            else if (Math.abs(relativeY - snapY) <= threshold) relativeY = snapY;
        }
        AstraConfig.setDeferred("hud.custom", true);
        AstraConfig.setDeferred("hud.x", maxX == 0 ? 0 : Math.round(relativeX * 1000f / maxX));
        AstraConfig.setDeferred("hud.y", maxY == 0 ? 0 : Math.round(relativeY * 1000f / maxY));
    }

    private boolean clickHudEditorDragTarget(int mouseX, int mouseY) {
        return inside(mouseX, mouseY, hudPreviewX, hudPreviewY, hudPreviewW, hudPreviewH);
    }

    private void updateSlider(int mouseX) {
        int x, width;
        if (page == HUD_EDITOR) {
            int[] bounds = hudSettingsBounds();
            x = bounds[0] + 13;
            width = bounds[2] - 26;
            // Keep the thumb and hit area aligned with the compact settings panel.
            if (mouseX < x) mouseX = x;
            int max = x + width;
            if (mouseX > max) mouseX = max;
        } else {
            int rowY = findExpandedRowY();
            x = contentX + 12 + 190;
            width = Math.max(70, contentW - 24 - 324);
        }
        double value = 0.7 + (clamp(mouseX, x, x + Math.max(1, width)) - x) / (double) Math.max(1, width) * 0.8;
        AstraConfig.setDeferred("hud.scale", Math.round(value * 100.0) / 100.0);
    }

    private int findExpandedRowY() {
        for (ModuleRow row : moduleRows()) if (row.feature().id().equals(expandedModule)) return row.y();
        return moduleListTop();
    }

    private boolean stopDragging() {
        boolean wasDragging = draggingHud || draggingSlider;
        if (draggingHud) AstraNotifications.show("Pozycja HUD zapisana", "Układ zapisano w profilu " + AstraConfig.activeProfile() + ".", AstraTheme.SUCCESS);
        if (wasDragging) AstraConfig.flush();
        draggingHud = false;
        draggingSlider = false;
        return wasDragging;
    }

    private void setPage(int next) {
        page = next;
        AstraConfig.set("menu.page", next);
        searchFocused = false;
        contextModule = "";
    }

    private void close() {
        stopDragging();
        AstraConfig.flush();
        AstraClient.setScreen(AstraClient.minecraft(), null);
    }

    private double hudScale() { return Math.max(0.7, Math.min(1.5, AstraConfig.get("hud.scale", 1.0))); }

    private String pageName(int value) {
        return switch (value) {
            case DASHBOARD -> "Start";
            case MODULES -> "Moduły";
            case HUD_EDITOR -> "Edytor HUD";
            case PROFILES -> "Profile";
            case SETTINGS -> "Ustawienia";
            default -> "Start";
        };
    }

    private String pageDetail() {
        return switch (page) {
            case DASHBOARD -> "Przegląd";
            case MODULES -> "Ustawienia klienta";
            case HUD_EDITOR -> "Układ ekranu";
            case PROFILES -> "Twoje profile";
            case SETTINGS -> "Skróty i wygląd";
            default -> "Przegląd";
        };
    }

    private String positionName(int value) {
        return switch (Math.floorMod(value, 4)) {
            case 1 -> "Prawy górny";
            case 2 -> "Lewy dolny";
            case 3 -> "Prawy dolny";
            default -> "Lewy górny";
        };
    }

    private String fitText(String value, int maximumWidth) {
        return fitText(value, maximumWidth, AstraTheme.FONT_REGULAR);
    }

    private String fitText(String value, int maximumWidth, String font) {
        return AstraDraw.fitText(value, maximumWidth, font);
    }

    private int[] screenSize(Object context) {
        Integer width = AstraDraw.screenWidth(context == null ? this : context);
        Integer height = AstraDraw.screenHeight(context == null ? this : context);
        return new int[] {width == null || width <= 0 ? 320 : width, height == null || height <= 0 ? 240 : height};
    }

    private void updateTooltipTarget(int mouseX, int mouseY) {
        String next = "";
        if (page == MODULES) {
            for (ModuleRow row : moduleRows()) {
                if (inside(mouseX, mouseY, contentX + 12, row.y(), contentW - 70, Math.min(56, row.height()))) {
                    next = row.feature().id();
                    break;
                }
            }
        }
        if (!next.equals(hoveredControl)) {
            hoveredControl = next;
            tooltipSince = System.currentTimeMillis();
        }
    }

    private static boolean inside(double px, double py, int x, int y, int width, int height) {
        return px >= x && py >= y && px <= x + width && py <= y + height;
    }

    private static int clamp(int value, int min, int max) {
        if (max < min) return min;
        return Math.max(min, Math.min(max, value));
    }
}
