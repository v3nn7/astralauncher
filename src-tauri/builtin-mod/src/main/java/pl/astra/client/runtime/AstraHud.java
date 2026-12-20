package pl.astra.client.runtime;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Astra HUD: info panel plus an optional keystrokes widget, with per-profile position and scale. */
public final class AstraHud {
    /** HUD widgets shown in the HUD editor: config key, label, default state. */
    public static final String[][] WIDGETS = {
        {"hud", "Nakładka Astra", "true"},
        {"hud.fps", "Licznik FPS", "true"},
        {"hud.coords", "Współrzędne", "true"},
        {"hud.direction", "Kierunek", "true"},
        {"hud.speed", "Prędkość", "false"},
        {"hud.armor", "Trwałość zbroi", "true"},
        {"hud.server", "Adres serwera", "true"},
        {"hud.ping", "Ping", "true"},
        {"hud.session", "Czas sesji", "true"},
        {"hud.clock", "Zegar", "true"},
        {"hud.memory", "Pamięć gry", "false"},
        {"hud.keystrokes", "Klawisze (WASD)", "true"},
        {"hud.cps", "Kliknięcia (CPS)", "true"},
        {"hud.hint", "Skrót menu", "true"}
    };

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final int WIDTH = 182;
    private static final int HEADER = 22;
    private static final int LINE = 13;
    private static final int PAD = 7;
    private static final int KEY = 23;
    private static final int KEY_GAP = 3;
    private static final int KEYS_WIDTH = KEY * 3 + KEY_GAP * 2;

    private static int frames;
    private static long lastFpsSample;
    private static int fps = 60;
    private static long sessionStart;
    private static double[] speedSample;
    private static long speedSampleAt;
    private static double speed;

    private AstraHud() { }

    public static boolean enabled() { return widget("hud"); }

    /** Reads a widget toggle using its default from {@link #WIDGETS}. */
    public static boolean widget(String key) {
        for (String[] widget : WIDGETS) if (widget[0].equals(key)) return AstraConfig.get(key, Boolean.parseBoolean(widget[2]));
        return AstraConfig.get(key, true);
    }

    public static void render(Object context) {
        if (context == null) return;
        tickStats();
        if (!enabled() || AstraClient.currentScreen() != null) return;

        Info info = collect();
        boolean keys = widget("hud.keystrokes");
        int panelHeight = info.rows == 0 && !widget("hud.fps") ? 0 : HEADER + (info.rows > 0 ? PAD + info.rows * LINE + PAD - 2 : 0);
        int keysHeight = keys ? keystrokesHeight() : 0;
        int totalHeight = panelHeight + (panelHeight > 0 && keys ? 4 : 0) + keysHeight;
        if (totalHeight == 0) return;

        double scale = clamp(AstraConfig.get("hud.scale", 1.0), 0.7, 1.5);
        Integer widthValue = AstraDraw.screenWidth(context);
        Integer heightValue = AstraDraw.screenHeight(context);
        int screenWidth = widthValue == null || widthValue <= 0 ? 320 : widthValue;
        int screenHeight = heightValue == null || heightValue <= 0 ? 240 : heightValue;
        int renderedWidth = (int) Math.round(WIDTH * scale);
        int renderedHeight = (int) Math.round(totalHeight * scale);
        int margin = 7;
        int x, y;
        if (AstraConfig.get("hud.custom", false)) {
            int maxX = Math.max(0, screenWidth - renderedWidth - margin * 2);
            int maxY = Math.max(0, screenHeight - renderedHeight - margin * 2);
            x = margin + (int) Math.round(maxX * clamp(AstraConfig.get("hud.x", 0), 0, 1000) / 1000.0);
            y = margin + (int) Math.round(maxY * clamp(AstraConfig.get("hud.y", 0), 0, 1000) / 1000.0);
        } else {
            int position = Math.floorMod(AstraConfig.get("hud.position", 0), 4);
            boolean right = position == 1 || position == 3;
            boolean bottom = position >= 2;
            x = right ? Math.max(margin, screenWidth - renderedWidth - margin) : margin;
            y = bottom ? Math.max(margin, screenHeight - renderedHeight - margin) : margin;
        }

        boolean scaled = AstraDraw.pushScale(context, x, y, (float) scale);
        try {
            if (panelHeight > 0) {
                drawPanel(context, x, y, panelHeight);
                drawRows(context, x, y + HEADER + PAD, info);
            }
            if (keys) drawKeystrokes(context, x, y + panelHeight + (panelHeight > 0 ? 4 : 0));
        } finally {
            if (scaled) AstraDraw.popScale(context);
        }

        if (widget("hud.hint")) {
            String hint = AstraKeybinds.boundKeyLabel(AstraClient.gameOptions()) + "  ·  Astra menu";
            int hintX = Math.max(7, screenWidth - AstraDraw.textWidth(hint) - 9);
            int hintY = Math.max(8, screenHeight - 15);
            AstraDraw.text(context, hint, hintX, hintY, AstraTheme.TEXT_MUTED, false);
        }
    }

    // ---- data ---------------------------------------------------------------

    private record Info(int rows, double[] position, String direction, String server, int ping,
                        int[] armor, boolean hasArmor) { }

    private static void tickStats() {
        long now = System.nanoTime();
        frames++;
        if (now - lastFpsSample >= 1_000_000_000L) {
            fps = frames;
            frames = 0;
            lastFpsSample = now;
        }
        AstraInput.sample();

        double[] position = AstraClient.playerPosition();
        if (position == null) {
            sessionStart = 0;
            speedSample = null;
            speed = 0;
            return;
        }
        if (sessionStart == 0) sessionStart = now;
        if (speedSample == null) {
            speedSample = position;
            speedSampleAt = now;
        } else if (now - speedSampleAt >= 250_000_000L) {
            double dx = position[0] - speedSample[0];
            double dz = position[2] - speedSample[2];
            double seconds = (now - speedSampleAt) / 1_000_000_000.0;
            double instant = Math.sqrt(dx * dx + dz * dz) / seconds;
            speed = instant > 200 ? 0 : speed * 0.4 + instant * 0.6; // ignore teleports
            speedSample = position;
            speedSampleAt = now;
        }
    }

    private static Info collect() {
        double[] position = widget("hud.coords") ? AstraClient.playerPosition() : null;
        String direction = widget("hud.direction") ? AstraClient.playerDirection() : null;
        String server = widget("hud.server") ? AstraClient.serverAddress() : null;
        int ping = widget("hud.ping") ? AstraClient.playerPing() : -1;
        int[] armor = widget("hud.armor") ? AstraClient.armorDurability() : new int[] {-1, -1, -1, -1};
        boolean hasArmor = false;
        for (int value : armor) hasArmor |= value >= 0;

        int rows = 0;
        if (widget("hud.coords")) rows++;
        if (widget("hud.direction")) rows++;
        if (widget("hud.speed")) rows++;
        if (server != null) rows++;
        if (widget("hud.ping") && ping >= 0) rows++;
        if (widget("hud.session")) rows++;
        if (widget("hud.clock")) rows++;
        if (widget("hud.memory")) rows++;
        if (hasArmor) rows += 2;
        return new Info(rows, position, direction, server, ping, armor, hasArmor);
    }

    // ---- drawing ------------------------------------------------------------

    private static void drawPanel(Object context, int x, int y, int height) {
        AstraDraw.panel(context, x, y, WIDTH, height, 0xe80e1013, 0x24ffffff, 6);
        AstraDraw.gradient(context, x + 1, y + 1, WIDTH - 2, HEADER - 1, 0x1ff07a1c, 0x00f07a1c);
        AstraDraw.fill(context, x + 1, y + 4, x + 3, y + HEADER - 4, AstraTheme.ACCENT);

        // Little orange block logo.
        int logoX = x + 8, logoY = y + 6;
        AstraDraw.fill(context, logoX, logoY, logoX + 9, logoY + 9, AstraTheme.ACCENT);
        AstraDraw.fill(context, logoX, logoY, logoX + 9, logoY + 2, AstraTheme.ACCENT_BRIGHT);
        AstraDraw.fill(context, logoX + 3, logoY + 3, logoX + 6, logoY + 6, 0xfffff4e0);
        AstraDraw.textMedium(context, "ASTRA", logoX + 14, y + 7, AstraTheme.TEXT, false);

        if (widget("hud.fps")) {
            String value = fps + " FPS";
            int color = fps >= 60 ? AstraTheme.SUCCESS : fps >= 30 ? AstraTheme.ACCENT_BRIGHT : AstraTheme.DANGER;
            int width = AstraDraw.textWidth(value, AstraTheme.FONT_MEDIUM);
            int pillW = width + 14;
            int badgeX = x + WIDTH - pillW - 6;
            AstraDraw.panel(context, badgeX, y + 4, pillW, 14, 0x99161a1f, AstraDraw.withAlpha(color, 0.45f), 4);
            AstraDraw.fill(context, badgeX + 4, y + 9, badgeX + 7, y + 12, color);
            AstraDraw.textMedium(context, value, badgeX + 10, y + 7, color, false);
        }
        AstraDraw.fill(context, x + 8, y + HEADER, x + WIDTH - 8, y + HEADER + 1, AstraTheme.DIVIDER);
    }

    private static void drawRows(Object context, int x, int y, Info info) {
        int left = x + 9;
        int right = x + WIDTH - 9;
        int cursor = y;

        if (widget("hud.coords")) {
            double[] p = info.position();
            String[] axis = {"X", "Y", "Z"};
            icon(context, AstraHudIcons.COORDS, left, cursor);
            int columnsLeft = left + ICON_SLOT;
            int column = (right - columnsLeft) / 3;
            for (int i = 0; i < 3; i++) {
                int cx = columnsLeft + i * column;
                String value = p == null ? "—" : String.format(Locale.ROOT, "%.0f", p[i]);
                AstraDraw.textMedium(context, axis[i], cx, cursor, AstraTheme.ACCENT, false);
                AstraDraw.text(context, AstraDraw.fitText(value, column - 12, AstraTheme.FONT_REGULAR), cx + 9, cursor, AstraTheme.TEXT, false);
            }
            cursor += LINE;
        }
        if (widget("hud.direction")) {
            row(context, left, right, cursor, AstraHudIcons.COMPASS, "Kierunek", info.direction() == null ? "—" : info.direction(), AstraTheme.TEXT_SECONDARY);
            cursor += LINE;
        }
        if (widget("hud.speed")) {
            row(context, left, right, cursor, AstraHudIcons.SPEED, "Prędkość", String.format(Locale.ROOT, "%.1f b/s", speed), AstraTheme.TEXT_SECONDARY);
            cursor += LINE;
        }
        if (info.server() != null) {
            row(context, left, right, cursor, AstraHudIcons.SERVER, "Serwer", info.server(), AstraTheme.ACCENT_BRIGHT);
            cursor += LINE;
        }
        if (widget("hud.ping") && info.ping() >= 0) {
            int ping = info.ping();
            int color = ping <= 80 ? AstraTheme.SUCCESS : ping <= 180 ? AstraTheme.ACCENT_BRIGHT : AstraTheme.DANGER;
            row(context, left, right, cursor, AstraHudIcons.PING, "Ping", ping + " ms", color);
            drawSignal(context, right - AstraDraw.textWidth(ping + " ms") - 14, cursor, ping, color);
            cursor += LINE;
        }
        if (widget("hud.session")) {
            long seconds = sessionStart == 0 ? 0 : (System.nanoTime() - sessionStart) / 1_000_000_000L;
            String value = seconds >= 3600
                ? String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
                : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
            row(context, left, right, cursor, AstraHudIcons.CLOCK, "Sesja", value, AstraTheme.TEXT_SECONDARY);
            cursor += LINE;
        }
        if (widget("hud.clock")) {
            row(context, left, right, cursor, AstraHudIcons.CLOCK, "Godzina", LocalTime.now().format(CLOCK), AstraTheme.TEXT_SECONDARY);
            cursor += LINE;
        }
        if (widget("hud.memory")) {
            Runtime runtime = Runtime.getRuntime();
            long used = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L);
            long max = Math.max(1, runtime.maxMemory() / (1024L * 1024L));
            int percent = (int) Math.min(100, used * 100 / max);
            icon(context, AstraHudIcons.SPEED, left, cursor);
            AstraDraw.text(context, "Pamięć", left + ICON_SLOT, cursor, AstraTheme.TEXT_MUTED, false);
            int barX = left + ICON_SLOT + 38;
            int barW = right - barX - 28;
            bar(context, barX, cursor + 3, barW, percent, percent > 85 ? AstraTheme.DANGER : percent > 65 ? AstraTheme.ACCENT : AstraTheme.BLUE);
            String value = percent + "%";
            AstraDraw.text(context, value, right - AstraDraw.textWidth(value), cursor, AstraTheme.TEXT_SECONDARY, false);
            cursor += LINE;
        }
        if (info.hasArmor()) {
            icon(context, AstraHudIcons.ARMOR, left, cursor);
            AstraDraw.text(context, "Zbroja", left + ICON_SLOT, cursor, AstraTheme.TEXT_MUTED, false);
            cursor += LINE - 1;
            String[] labels = {"B", "N", "K", "H"};
            int slotW = (right - left - 6) / 4;
            for (int i = 0; i < 4; i++) {
                // Draw helmet first so the order reads top-to-bottom like the player.
                int slot = 3 - i;
                int sx = left + i * (slotW + 2);
                int value = info.armor()[slot];
                AstraDraw.text(context, labels[slot], sx, cursor, AstraTheme.TEXT_QUIET, false);
                if (value < 0) {
                    bar(context, sx + 8, cursor + 3, slotW - 10, 0, AstraTheme.TEXT_QUIET);
                } else {
                    int color = value <= 15 ? AstraTheme.DANGER : value <= 40 ? AstraTheme.ACCENT : AstraTheme.SUCCESS;
                    bar(context, sx + 8, cursor + 3, slotW - 10, value, color);
                }
            }
        }
    }

    /** Width reserved in front of a row label for its icon. */
    private static final int ICON_SLOT = AstraHudIcons.SIZE + 3;

    private static void icon(Object context, int[] icon, int x, int textY) {
        AstraHudIcons.draw(context, icon, x, textY + 4 - AstraHudIcons.SIZE / 2);
    }

    private static void row(Object context, int left, int right, int y, int[] icon, String label, String value, int color) {
        icon(context, icon, left, y);
        int labelX = left + ICON_SLOT;
        int available = Math.max(0, right - labelX - AstraDraw.textWidth(label) - 10);
        String shown = AstraDraw.fitText(value, available, AstraTheme.FONT_REGULAR);
        AstraDraw.text(context, label, labelX, y, AstraTheme.TEXT_MUTED, false);
        AstraDraw.text(context, shown, right - AstraDraw.textWidth(shown), y, color, false);
    }

    private static void bar(Object context, int x, int y, int width, int percent, int color) {
        if (width <= 2) return;
        AstraDraw.fill(context, x, y, x + width, y + 3, 0x30ffffff);
        int filled = Math.round(width * Math.max(0, Math.min(100, percent)) / 100f);
        if (filled > 0) AstraDraw.fill(context, x, y, x + filled, y + 3, color);
    }

    /** Four signal bars, like the vanilla tab list. */
    private static void drawSignal(Object context, int x, int y, int ping, int color) {
        int strength = ping <= 60 ? 4 : ping <= 120 ? 3 : ping <= 220 ? 2 : 1;
        for (int i = 0; i < 4; i++) {
            int h = 2 + i * 2;
            AstraDraw.fill(context, x + i * 3, y + 8 - h, x + i * 3 + 2, y + 8, i < strength ? color : 0x30ffffff);
        }
    }

    // ---- keystrokes ---------------------------------------------------------

    private static int keystrokesHeight() {
        return KEY * 2 + KEY_GAP + KEY_GAP + 24 + KEY_GAP + 10;
    }

    private static void drawKeystrokes(Object context, int x, int y) {
        int left = x + (WIDTH - KEYS_WIDTH) / 2;
        key(context, "W", AstraInput.FORWARD, left + KEY + KEY_GAP, y, KEY, KEY, null);
        int row2 = y + KEY + KEY_GAP;
        key(context, "A", AstraInput.LEFT, left, row2, KEY, KEY, null);
        key(context, "S", AstraInput.BACK, left + KEY + KEY_GAP, row2, KEY, KEY, null);
        key(context, "D", AstraInput.RIGHT, left + (KEY + KEY_GAP) * 2, row2, KEY, KEY, null);
        int row3 = row2 + KEY + KEY_GAP;
        int mouseW = (KEYS_WIDTH - KEY_GAP) / 2;
        boolean cps = widget("hud.cps");
        key(context, "LPM", AstraInput.ATTACK, left, row3, mouseW, 24, cps ? AstraInput.leftCps() + " CPS" : null);
        key(context, "PPM", AstraInput.USE, left + mouseW + KEY_GAP, row3, mouseW, 24, cps ? AstraInput.rightCps() + " CPS" : null);
        int row4 = row3 + 24 + KEY_GAP;
        key(context, "", AstraInput.JUMP, left, row4, KEYS_WIDTH, 10, null);
        AstraDraw.fill(context, left + KEYS_WIDTH / 2 - 12, row4 + 4, left + KEYS_WIDTH / 2 + 12, row4 + 6, 0x99ffffff);
    }

    private static void key(Object context, String label, String binding, int x, int y, int w, int h, String sub) {
        float t = AstraMotion.toward("hud.key." + binding, AstraInput.pressed(binding));
        int fill = AstraDraw.mix(0xdc0e1013, 0xf2f07a1c, t);
        int border = AstraDraw.mix(0x28ffffff, 0xffffb066, t);
        AstraDraw.panel(context, x, y, w, h, fill, border, 4);
        if (label.isEmpty()) return;
        int color = AstraDraw.mix(AstraTheme.TEXT, 0xffffffff, t);
        int textW = AstraDraw.textWidth(label, AstraTheme.FONT_MEDIUM);
        if (sub == null) {
            AstraDraw.textMedium(context, label, x + (w - textW) / 2, y + (h - 8) / 2, color, false);
        } else {
            AstraDraw.textMedium(context, label, x + (w - textW) / 2, y + 3, color, false);
            int subW = AstraDraw.textWidth(sub);
            AstraDraw.text(context, sub, x + (w - subW) / 2, y + 13, AstraDraw.mix(AstraTheme.TEXT_MUTED, 0xffffffff, t), false);
        }
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
