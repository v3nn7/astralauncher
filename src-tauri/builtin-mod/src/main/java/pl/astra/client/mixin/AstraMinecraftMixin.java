package pl.astra.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.class_310")
public abstract class AstraMinecraftMixin {
    @Inject(method = "method_24287", at = @At("RETURN"), cancellable = true, require = 0)
    private void astra$windowTitle(CallbackInfoReturnable<String> callback) {
        String version = System.getProperty("astra.minecraft.version", "1.21.11");
        callback.setReturnValue("Astra Launcher " + version);
    }
}
