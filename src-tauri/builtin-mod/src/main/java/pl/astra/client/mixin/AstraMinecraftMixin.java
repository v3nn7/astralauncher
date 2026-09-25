package pl.astra.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.astra.client.runtime.AstraClient;

@Mixin(targets = "net.minecraft.class_310")
public abstract class AstraMinecraftMixin {
    @Inject(method = "method_1574", at = @At("TAIL"), require = 0)
    private void astra$syncFullbright(CallbackInfo callback) {
        AstraClient.syncFullbright();
    }

    @Inject(method = "method_1490", at = @At("HEAD"), require = 0)
    private void astra$restoreFullbright(CallbackInfo callback) {
        AstraClient.restoreFullbright();
    }

    @Inject(method = "method_24287", at = @At("RETURN"), cancellable = true, require = 0)
    private void astra$windowTitle(CallbackInfoReturnable<String> callback) {
        String version = System.getProperty("astra.minecraft.version", "1.21.11");
        callback.setReturnValue("Astra Launcher " + version);
    }
}
