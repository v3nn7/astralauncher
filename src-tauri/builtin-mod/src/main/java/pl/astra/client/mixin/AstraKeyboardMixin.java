package pl.astra.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.class_11908;
import pl.astra.client.runtime.AstraClient;
import pl.astra.client.runtime.AstraKeybinds;

/**
 * Prawy Shift otwiera/zamyka menu Astra (AstraMenuScreen), H przełącza HUD.
 *
 * Nowa sygnatura (1.21.9+, zweryfikowana na 1.21.11):
 * Keyboard = class_309, onKey = method_1466(long okno, int akcja, KeyInput).
 * Akcja GLFW (1 = naciśnięcie) to drugi parametr; kod klawisza czytamy
 * z KeyInput (rekord: comp_4795/key).
 *
 * Stara sygnatura (<=1.21.1, 1.20.x): onKey(JIIII)V — osobny handler poniżej.
 * Nieużywany wariant jest ignorowany dzięki require = 0.
 */
@Mixin(targets = "net.minecraft.class_309")
public abstract class AstraKeyboardMixin {
    @Inject(method = "method_1466(JILnet/minecraft/class_11908;)V", at = @At("HEAD"), require = 0)
    private void astra$handleMenuKey(long window, int action, class_11908 keyInput, CallbackInfo callback) {
        if (action != 1 || keyInput == null) {
            return;
        }
        try {
            handleAstraKey(keyInput, AstraClient.keyOf(keyInput), -1);
        } catch (Throwable ignored) {
            // Klawisz nie może wywalić gry.
        }
    }

    @Inject(method = "method_1466(JIIII)V", at = @At("HEAD"), require = 0)
    private void astra$handleMenuKeyLegacy(long window, int key, int scancode, int action, int modifiers, CallbackInfo callback) {
        if (action != 1) {
            return;
        }
        try {
            handleAstraKey(null, key, scancode);
        } catch (Throwable ignored) {
            // Klawisz nie może wywalić gry.
        }
    }

    private static void handleAstraKey(Object keyInput, int keyCode, int scanCode) {
        if (AstraKeybinds.matches(AstraClient.gameOptions(), keyInput, keyCode, scanCode)) {
            AstraClient.openMenu();
        } else if (keyCode == 72 && AstraClient.currentScreen() == null) {
            AstraClient.toggleHud();
        }
    }
}
