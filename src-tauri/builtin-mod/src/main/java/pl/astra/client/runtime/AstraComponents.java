package pl.astra.client.runtime;

/** Reusable Astra primitives shared by ClickGUI, editor and in-game HUD. */
public final class AstraComponents {
    private AstraComponents() {
    }

    public static void panel(Object context, int x, int y, int width, int height) {
        AstraDraw.panel(context, x, y, width, height, AstraTheme.PANEL, AstraTheme.BORDER, AstraTheme.RADIUS_PANEL);
    }

    public static void surface(Object context, int x, int y, int width, int height, boolean hover, String motionId) {
        float progress = motionId == null ? (hover ? 1f : 0f) : AstraMotion.toward(motionId, hover);
        int background = AstraDraw.mix(AstraTheme.SURFACE, AstraTheme.SURFACE_HOVER, progress);
        int border = AstraDraw.mix(AstraTheme.BORDER, AstraTheme.BORDER_HOVER, progress);
        AstraDraw.panel(context, x, y, width, height, background, border, AstraTheme.RADIUS_CARD);
        AstraDraw.fill(context, x + 2, y + 1, x + width - 2, y + 2, 0x08ffffff);
    }

    public static void section(Object context, String label, int x, int y) {
        AstraDraw.textMedium(context, label.toUpperCase(java.util.Locale.ROOT), x, y, AstraTheme.TEXT_MUTED, false);
    }

    public static void title(Object context, String value, int x, int y) {
        AstraDraw.textMedium(context, value, x, y, AstraTheme.TEXT, false);
    }

    public static void body(Object context, String value, int x, int y) {
        AstraDraw.text(context, value, x, y, AstraTheme.TEXT_SECONDARY, false);
    }

    public static void muted(Object context, String value, int x, int y) {
        AstraDraw.text(context, value, x, y, AstraTheme.TEXT_MUTED, false);
    }

    public static void divider(Object context, int x, int y, int width) {
        AstraDraw.fill(context, x, y, x + width, y + 1, AstraTheme.DIVIDER);
    }

    public static void button(Object context, String label, int x, int y, int width, int height,
                              boolean primary, boolean hovered, String motionId) {
        float hover = motionId == null ? (hovered ? 1f : 0f) : AstraMotion.toward(motionId, hovered);
        int base = primary ? AstraTheme.ACCENT : AstraTheme.SURFACE_RAISED;
        int over = primary ? 0xfff08737 : AstraTheme.SURFACE_HOVER;
        int fill = AstraDraw.mix(base, over, hover);
        int border = primary ? 0x30ffffff : AstraDraw.mix(AstraTheme.BORDER, AstraTheme.BORDER_HOVER, hover);
        AstraDraw.panel(context, x, y, width, height, fill, border, AstraTheme.RADIUS_CONTROL);
        String shown = fitText(label, width - 16, AstraTheme.FONT_MEDIUM);
        int font = AstraDraw.textWidth(shown, AstraTheme.FONT_MEDIUM);
        AstraDraw.textMedium(context, shown, x + (width - font) / 2, y + (height - 8) / 2,
            primary ? AstraTheme.TEXT : AstraTheme.TEXT_SECONDARY, false);
    }

    public static void iconButton(Object context, String icon, int x, int y, int size, boolean hovered, String id) {
        float progress = AstraMotion.toward(id, hovered);
        AstraDraw.panel(context, x, y, size, size,
            AstraDraw.mix(AstraTheme.SURFACE, AstraTheme.SURFACE_HOVER, progress),
            AstraDraw.mix(AstraTheme.BORDER, AstraTheme.BORDER_HOVER, progress), AstraTheme.RADIUS_CONTROL);
        AstraIcons.draw(context, icon, x + (size - 12) / 2, y + (size - 12) / 2, hovered ? AstraTheme.TEXT : AstraTheme.TEXT_SECONDARY);
    }

    public static void toggle(Object context, int x, int y, boolean enabled, boolean focused) {
        int track = enabled ? AstraTheme.ACCENT : AstraTheme.SURFACE_HOVER;
        int border = focused ? AstraTheme.ACCENT_BORDER : AstraTheme.BORDER;
        AstraDraw.panel(context, x, y, 28, 15, track, border, 7);
        int thumbX = enabled ? x + 16 : x + 2;
        AstraDraw.panel(context, thumbX, y + 2, 11, 11, enabled ? AstraTheme.TEXT : AstraTheme.TEXT_MUTED, 0x00000000, 5);
    }

    public static void slider(Object context, int x, int y, int width, double value,
                              double minimum, double maximum, boolean focused) {
        double fraction = maximum <= minimum ? 0 : Math.max(0, Math.min(1, (value - minimum) / (maximum - minimum)));
        int centerY = y + 4;
        AstraDraw.fill(context, x, centerY - 1, x + width, centerY + 1, AstraTheme.SURFACE_HOVER);
        int active = x + (int) Math.round(width * fraction);
        AstraDraw.fill(context, x, centerY - 1, active, centerY + 1, AstraTheme.ACCENT);
        int thumb = focused ? 8 : 6;
        AstraDraw.panel(context, active - thumb / 2, centerY - thumb / 2, thumb, thumb,
            AstraTheme.TEXT, focused ? AstraTheme.ACCENT_BORDER : AstraTheme.BORDER_HOVER, thumb / 2);
    }

    public static void search(Object context, int x, int y, int width, int height, String value, boolean focused) {
        AstraDraw.panel(context, x, y, width, height, AstraTheme.SURFACE,
            focused ? AstraTheme.ACCENT_BORDER : AstraTheme.BORDER, AstraTheme.RADIUS_CONTROL);
        AstraIcons.draw(context, "search", x + 8, y + (height - 12) / 2, focused ? AstraTheme.TEXT_SECONDARY : AstraTheme.TEXT_MUTED);
        String source = value == null || value.isEmpty() ? "Szukaj modułu lub ustawienia" : value;
        String shown = fitText(source, width - 36);
        int color = value == null || value.isEmpty() ? AstraTheme.TEXT_MUTED : AstraTheme.TEXT;
        AstraDraw.text(context, shown, x + 27, y + (height - 8) / 2, color, false);
        if (focused && (System.currentTimeMillis() / 500) % 2 == 0) {
            int cursor = Math.min(x + width - 7, x + 27 + AstraDraw.textWidth(value == null ? "" : value));
            AstraDraw.fill(context, cursor + 1, y + 7, cursor + 2, y + height - 7, AstraTheme.ACCENT);
        }
    }

    public static void textInput(Object context, int x, int y, int width, int height,
                                 String value, String placeholder, boolean focused) {
        AstraDraw.panel(context, x, y, width, height, AstraTheme.SURFACE,
            focused ? AstraTheme.ACCENT_BORDER : AstraTheme.BORDER, AstraTheme.RADIUS_CONTROL);
        String source = value == null || value.isEmpty() ? placeholder : value;
        String shown = fitText(source == null ? "" : source, width - 22);
        int color = value == null || value.isEmpty() ? AstraTheme.TEXT_MUTED : AstraTheme.TEXT;
        AstraDraw.text(context, shown, x + 11, y + (height - 8) / 2, color, false);
        if (focused && (System.currentTimeMillis() / 500) % 2 == 0) {
            int cursor = Math.min(x + width - 7, x + 11 + AstraDraw.textWidth(value == null ? "" : value));
            AstraDraw.fill(context, cursor, y + 7, cursor + 1, y + height - 7, AstraTheme.ACCENT);
        }
    }

    public static void dropdown(Object context, String value, int x, int y, int width, int height,
                               boolean expanded, boolean hovered, String motionId) {
        float hover = motionId == null ? (hovered ? 1f : 0f) : AstraMotion.toward(motionId, hovered);
        int fill = AstraDraw.mix(AstraTheme.SURFACE, AstraTheme.SURFACE_HOVER, hover);
        AstraDraw.panel(context, x, y, width, height, fill,
            expanded ? AstraTheme.ACCENT_BORDER : AstraTheme.BORDER, AstraTheme.RADIUS_CONTROL);
        AstraDraw.text(context, fitText(value == null ? "" : value, width - 37), x + 10,
            y + (height - 8) / 2, AstraTheme.TEXT_SECONDARY, false);
        AstraIcons.draw(context, "chevron", x + width - 20, y + (height - 12) / 2,
            expanded ? AstraTheme.ACCENT : AstraTheme.TEXT_MUTED);
    }

    public static void segmented(Object context, String[] labels, int selected, int x, int y,
                                 int width, int height, int hoveredIndex) {
        if (labels == null || labels.length == 0 || width <= 0) return;
        int gap = 4;
        int segmentWidth = (width - gap * (labels.length - 1)) / labels.length;
        for (int i = 0; i < labels.length; i++) {
            int itemX = x + i * (segmentWidth + gap);
            boolean active = i == selected;
            boolean hovered = i == hoveredIndex;
            AstraDraw.panel(context, itemX, y, segmentWidth, height,
                active ? AstraTheme.ACCENT_SOFT : hovered ? AstraTheme.SURFACE_HOVER : AstraTheme.SURFACE,
                active ? AstraTheme.ACCENT_BORDER : hovered ? AstraTheme.BORDER_HOVER : AstraTheme.BORDER,
                AstraTheme.RADIUS_CONTROL);
            String label = fitText(labels[i], segmentWidth - 8, AstraTheme.FONT_MEDIUM);
            AstraDraw.textMedium(context, label, itemX + (segmentWidth - AstraDraw.textWidth(label, AstraTheme.FONT_MEDIUM)) / 2,
                y + (height - 8) / 2, active ? AstraTheme.ACCENT : AstraTheme.TEXT_MUTED, false);
        }
    }

    public static void keybind(Object context, String value, int x, int y, int width, int height,
                               boolean listening, boolean hovered, String motionId) {
        button(context, listening ? "Naciśnij klawisz" : value, x, y, width, height,
            listening, hovered, motionId);
    }

    public static void modal(Object context, int x, int y, int width, int height) {
        AstraDraw.fill(context, x - 2, y - 2, x + width + 2, y + height + 2, 0x18000000);
        AstraDraw.panel(context, x, y, width, height, AstraTheme.SURFACE_RAISED, AstraTheme.BORDER_HOVER, AstraTheme.RADIUS_PANEL);
    }

    public static void contextItem(Object context, String label, int x, int y, int width, int height,
                                   boolean hovered, boolean danger) {
        if (hovered) AstraDraw.panel(context, x, y, width, height, AstraTheme.SURFACE_HOVER, 0, AstraTheme.RADIUS_SMALL);
        AstraDraw.text(context, fitText(label, width - 16), x + 8, y + (height - 8) / 2,
            danger ? AstraTheme.DANGER : AstraTheme.TEXT_SECONDARY, false);
    }

    public static void tooltip(Object context, String label, int x, int y, int width) {
        AstraDraw.panel(context, x, y, width, 25, AstraTheme.SURFACE_RAISED, AstraTheme.BORDER, AstraTheme.RADIUS_SMALL);
        AstraDraw.text(context, fitText(label, width - 16), x + 8, y + 9, AstraTheme.TEXT_SECONDARY, false);
    }

    private static String fitText(String value, int width) {
        return fitText(value, width, AstraTheme.FONT_REGULAR);
    }

    private static String fitText(String value, int width, String font) {
        if (value == null || value.isEmpty() || width <= 0) return "";
        return AstraDraw.fitText(value, width, font);
    }

    public static void scrollbar(Object context, int x, int y, int height, int contentHeight,
                                 int viewportHeight, int scroll) {
        if (contentHeight <= viewportHeight || height <= 8) return;
        int thumbHeight = Math.max(18, height * viewportHeight / contentHeight);
        int maxScroll = contentHeight - viewportHeight;
        int thumbY = y + 4 + (height - thumbHeight - 8) * Math.max(0, Math.min(maxScroll, scroll)) / maxScroll;
        AstraDraw.panel(context, x, thumbY, 3, thumbHeight, 0x66778089, 0x00000000, 2);
    }

    public static boolean contains(double px, double py, int x, int y, int width, int height) {
        return px >= x && py >= y && px <= x + width && py <= y + height;
    }
}
