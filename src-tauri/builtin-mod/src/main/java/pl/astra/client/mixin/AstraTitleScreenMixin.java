package pl.astra.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.class_332;
import pl.astra.client.runtime.AstraRuntime;

/**
 * Kosmetyka ekranu tytułowego: ukrycie splasha i przycisków Realms.
 *
 * Wstrzyknięcie siedzi w Screen.renderWithTooltip (class_437 / method_47413,
 * zweryfikowane na 1.21.11) — TitleScreen nie nadpisuje tej metody, więc
 * handler działa na ekranie tytułowym. KOD NIE PRZESUWA I NIE ZMIENIA
 * ROZMIARU PRZYCISKÓW — układ pozostaje w pełni vanilla.
 */
@Mixin(targets = "net.minecraft.class_437")
public abstract class AstraTitleScreenMixin {
    @Inject(method = "method_47413", at = @At("TAIL"), require = 0)
    private void astra$titleCosmetics(class_332 context, int mouseX, int mouseY, float delta, CallbackInfo callback) {
        try {
            AstraRuntime.applyTitleCosmetics(this);
        } catch (Throwable ignored) {
            // Kosmetyka nigdy nie może przerwać renderu.
        }
    }
}
