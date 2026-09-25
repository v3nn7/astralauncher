package pl.astra.client.runtime;

/** Jedna, lekka rodzina ikon liniowych rysowanych w skali GUI gry. */
public final class AstraIcons {
    private AstraIcons() {
    }

    public static void draw(Object context, String name, int x, int y, int color) {
        switch (name) {
            case "dashboard" -> {
                rect(context, x + 1, y + 1, 4, 4, color);
                rect(context, x + 7, y + 1, 4, 4, color);
                rect(context, x + 1, y + 7, 4, 4, color);
                rect(context, x + 7, y + 7, 4, 4, color);
            }
            case "hud" -> {
                outline(context, x + 1, y + 1, 10, 10, color);
                line(context, x + 3, y + 4, x + 9, y + 4, color);
                line(context, x + 3, y + 7, x + 7, y + 7, color);
            }
            case "render" -> {
                circle(context, x + 6, y + 6, 3, color);
                line(context, x + 6, y, x + 6, y + 1, color);
                line(context, x + 6, y + 11, x + 6, y + 12, color);
                line(context, x, y + 6, x + 1, y + 6, color);
                line(context, x + 11, y + 6, x + 12, y + 6, color);
                line(context, x + 2, y + 2, x + 3, y + 3, color);
                line(context, x + 9, y + 9, x + 10, y + 10, color);
                line(context, x + 9, y + 3, x + 10, y + 2, color);
                line(context, x + 2, y + 10, x + 3, y + 9, color);
            }
            case "modules" -> {
                outline(context, x + 1, y + 2, 10, 8, color);
                line(context, x + 1, y + 5, x + 11, y + 5, color);
                line(context, x + 4, y + 2, x + 4, y + 10, color);
                line(context, x + 8, y + 2, x + 8, y + 10, color);
            }
            case "profiles" -> {
                circle(context, x + 6, y + 4, 2, color);
                line(context, x + 2, y + 11, x + 2, y + 10, color);
                line(context, x + 2, y + 10, x + 4, y + 8, color);
                line(context, x + 4, y + 8, x + 8, y + 8, color);
                line(context, x + 8, y + 8, x + 10, y + 10, color);
                line(context, x + 10, y + 10, x + 10, y + 11, color);
            }
            case "settings" -> {
                circle(context, x + 6, y + 6, 4, color);
                circle(context, x + 6, y + 6, 1, color);
                line(context, x + 6, y, x + 6, y + 2, color);
                line(context, x + 6, y + 10, x + 6, y + 12, color);
                line(context, x, y + 6, x + 2, y + 6, color);
                line(context, x + 10, y + 6, x + 12, y + 6, color);
            }
            case "search" -> {
                circle(context, x + 5, y + 5, 3, color);
                line(context, x + 7, y + 7, x + 11, y + 11, color);
            }
            case "close" -> {
                line(context, x + 2, y + 2, x + 9, y + 9, color);
                line(context, x + 9, y + 2, x + 2, y + 9, color);
            }
            case "back" -> {
                line(context, x + 9, y + 2, x + 5, y + 6, color);
                line(context, x + 5, y + 6, x + 9, y + 10, color);
            }
            case "chevron" -> {
                line(context, x + 4, y + 2, x + 8, y + 6, color);
                line(context, x + 8, y + 6, x + 4, y + 10, color);
            }
            case "plus" -> {
                line(context, x + 6, y + 2, x + 6, y + 10, color);
                line(context, x + 2, y + 6, x + 10, y + 6, color);
            }
            case "check" -> {
                line(context, x + 1, y + 6, x + 4, y + 9, color);
                line(context, x + 4, y + 9, x + 11, y + 2, color);
            }
            case "info" -> {
                circle(context, x + 6, y + 6, 5, color);
                rect(context, x + 5, y + 5, 2, 4, color);
                rect(context, x + 5, y + 2, 2, 2, color);
            }
            case "spark" -> {
                line(context, x + 6, y, x + 6, y + 12, color);
                line(context, x, y + 6, x + 12, y + 6, color);
                line(context, x + 2, y + 2, x + 10, y + 10, color);
                line(context, x + 10, y + 2, x + 2, y + 10, color);
            }
            default -> outline(context, x + 1, y + 1, 10, 10, color);
        }
    }

    private static void rect(Object context, int x, int y, int width, int height, int color) {
        AstraDraw.fill(context, x, y, x + width, y + height, color);
    }

    private static void outline(Object context, int x, int y, int width, int height, int color) {
        AstraDraw.outline(context, x, y, width, height, color);
    }

    private static void line(Object context, int x0, int y0, int x1, int y1, int color) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int error = dx - dy;
        while (true) {
            rect(context, x0, y0, 1, 1, color);
            if (x0 == x1 && y0 == y1) break;
            int twice = error * 2;
            if (twice > -dy) { error -= dy; x0 += sx; }
            if (twice < dx) { error += dx; y0 += sy; }
        }
    }

    private static void circle(Object context, int centerX, int centerY, int radius, int color) {
        int x = radius;
        int y = 0;
        int error = 1 - radius;
        while (x >= y) {
            rect(context, centerX + x, centerY + y, 1, 1, color);
            rect(context, centerX + y, centerY + x, 1, 1, color);
            rect(context, centerX - y, centerY + x, 1, 1, color);
            rect(context, centerX - x, centerY + y, 1, 1, color);
            rect(context, centerX - x, centerY - y, 1, 1, color);
            rect(context, centerX - y, centerY - x, 1, 1, color);
            rect(context, centerX + y, centerY - x, 1, 1, color);
            rect(context, centerX + x, centerY - y, 1, 1, color);
            y++;
            if (error < 0) error += 2 * y + 1;
            else { x--; error += 2 * (y - x) + 1; }
        }
    }
}
