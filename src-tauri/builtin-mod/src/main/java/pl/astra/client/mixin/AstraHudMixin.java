package pl.astra.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.class_332;
import net.minecraft.class_9779;
import pl.astra.client.runtime.AstraHud;

/**
 * Rysuje HUD Astra na końcu vanilla HUD-u (watermark, FPS, współrzędne,
 * zegar, pamięć, ping oraz podpowiedź o Prawym Shifcie).
 *
 * Dwa warianty sygnatury (zweryfikowane na mapowaniach):
 * - 1.21.x: InGameHud = class_329, render = method_1753(DrawContext,
 *   RenderTickCounter = class_9779),
 * - 1.20.x: render = method_1753(DrawContext, float).
 * Niepasujący wariant jest ignorowany dzięki require = 0.
 */
@Mixin(targets = "net.minecraft.class_329")
public abstract class AstraHudMixin {
    @Inject(method = "method_1753(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V", at = @At("TAIL"), require = 0)
    private void astra$renderHud(class_332 context, class_9779 tickCounter, CallbackInfo callback) {
        try {
            AstraHud.render(context);
        } catch (Throwable ignored) {
            // HUD jest opcjonalny — nigdy nie przerywamy renderu gry.
        }
    }

    @Inject(method = "method_1753(Lnet/minecraft/class_332;F)V", at = @At("TAIL"), require = 0)
    private void astra$renderHudLegacy(class_332 context, float tickDelta, CallbackInfo callback) {
        try {
            AstraHud.render(context);
        } catch (Throwable ignored) {
            // HUD jest opcjonalny — nigdy nie przerywamy renderu gry.
        }
    }
}
