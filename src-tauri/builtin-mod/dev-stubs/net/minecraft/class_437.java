package net.minecraft;

/**
 * Compile-time intermediary stub for `net.minecraft.client.gui.screen.Screen`.
 * The real class is provided by Minecraft at runtime.
 *
 * Method names/descriptors verified against yarn 1.21.11+build.6.
 * Celowo NIE ma tu method_47413 (renderWithTooltip) — w 1.21.x jest final
 * i nadpisanie wywala weryfikację klasy (menu by się nie otwierało).
 */
public class class_437 {
    protected class_437(class_2561 title) {
    }

    protected void method_25426() {
    }

    /** Drawable.render(DrawContext, int, int, float) — jedyna ścieżka renderu menu. */
    public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
    }

    /** Element.mouseClicked(Click, boolean) — nowy styl (1.21.9+). */
    public boolean method_25402(class_11909 click, boolean doubleClick) {
        return false;
    }

    /** mouseClicked(double, double, int) — stary styl (<=1.21.1, 1.20.x). */
    public boolean method_25402(double mouseX, double mouseY, int button) {
        return false;
    }

    /** Element.keyPressed(KeyInput) — nowy styl (1.21.9+). */
    public boolean method_25404(class_11908 keyInput) {
        return false;
    }

    /** keyPressed(int, int, int) — stary styl (<=1.21.1, 1.20.x). */
    public boolean method_25404(int keyCode, int scanCode, int modifiers) {
        return false;
    }

    /** Element.charTyped(CharInput) — modern keyboard text input. */
    public boolean method_25400(class_11905 input) {
        return false;
    }

    /** charTyped(char, int) — older keyboard text input. */
    public boolean method_25400(char character, int modifiers) {
        return false;
    }

    /** Element.mouseDragged(Click, double, double) — modern pointer input. */
    public boolean method_25403(class_11909 click, double deltaX, double deltaY) {
        return false;
    }

    /** mouseDragged(double, double, int, double, double) — older pointer input. */
    public boolean method_25403(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        return false;
    }

    /** Element.mouseReleased(Click) — modern pointer input. */
    public boolean method_25406(class_11909 click) {
        return false;
    }

    /** mouseReleased(double, double, int) — older pointer input. */
    public boolean method_25406(double mouseX, double mouseY, int button) {
        return false;
    }

    /** mouseScrolled(double, double, double, double). */
    public boolean method_25401(double mouseX, double mouseY, double horizontal, double vertical) {
        return false;
    }

    /** mouseScrolled(double, double, double) — older pointer input. */
    public boolean method_25401(double mouseX, double mouseY, double amount) {
        return false;
    }

    /** Screen.shouldCloseOnEsc(). */
    public boolean method_25422() {
        return true;
    }

    /** Screen.close(). */
    public void method_25419() {
    }
}
