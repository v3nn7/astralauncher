package pl.astra.client.mixin;

import net.minecraft.class_332;
import pl.astra.client.runtime.AstraRuntime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.class_339")
public abstract class AstraButtonMixin {
    @Inject(method = "method_25394", at = @At("HEAD"), cancellable = true, require = 0)
    private void astra$hideRealms(class_332 graphics, int mouseX, int mouseY, float delta, CallbackInfo callback) {
        if (AstraRuntime.isRealmWidget(this)) {
            AstraRuntime.hideWidget(this);
            callback.cancel();
        }
    }

    @Inject(method = "method_25394", at = @At("TAIL"), require = 0)
    private void astra$drawSlider(class_332 graphics, int mouseX, int mouseY, float delta, CallbackInfo callback) {
        AstraRuntime.drawButtonOverlay(this, graphics, mouseX, mouseY);
    }
}
