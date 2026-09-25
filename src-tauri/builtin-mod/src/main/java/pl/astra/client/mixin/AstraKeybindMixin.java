package pl.astra.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import pl.astra.client.runtime.AstraKeybinds;

@Mixin(targets = "net.minecraft.class_315")
public abstract class AstraKeybindMixin {
    @Inject(method = "<init>", at = @At("TAIL"), require = 0)
    private void astra$registerMenuBinding(CallbackInfo callback) {
        AstraKeybinds.register(this);
    }
}
