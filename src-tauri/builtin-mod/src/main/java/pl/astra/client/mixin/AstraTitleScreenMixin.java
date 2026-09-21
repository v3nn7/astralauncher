package pl.astra.client.mixin;

import pl.astra.client.runtime.AstraRuntime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.class_442")
public abstract class AstraTitleScreenMixin {
    @Inject(method = "method_25394", at = @At("HEAD"), require = 0)
    private void astra$hideSplash(CallbackInfo callback) {
        AstraRuntime.beforeTitleRender(this);
    }

    @Inject(method = "method_25426", at = @At("TAIL"), require = 0)
    private void astra$decorate(CallbackInfo callback) {
        AstraRuntime.decorate(this);
    }

    @Inject(method = "method_25393", at = @At("TAIL"), require = 0)
    private void astra$animate(CallbackInfo callback) {
        AstraRuntime.animate(this);
    }
}
