package karashokleo.spell_wheel.mixin;

import karashokleo.spell_wheel.WheelClient;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class MinecraftUseMixin
{
    @Inject(
        method = "doItemUse",
        at = @At("HEAD"),
        cancellable = true
    )
    private void spellWheel$reserveUse(CallbackInfo ci)
    {
        if (WheelClient.reserveUse((MinecraftClient) (Object) this))
        {
            ci.cancel();
        }
    }
}
