package karashokleo.spell_wheel.mixin;

import karashokleo.spell_wheel.WheelClient;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Keyboard.class)
public abstract class KeyboardMixin
{
    @Shadow
    @Final
    private MinecraftClient client;

    @Inject(
        method = "onKey",
        at = @At("HEAD")
    )
    private void spellWheel$observeBinding(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci)
    {
        if (window == client.getWindow().getHandle())
        {
            WheelClient.onKey(client, key, scancode, action);
        }
    }

    @Inject(
        method = "onKey",
        at = @At("RETURN")
    )
    private void spellWheel$restorePlayerList(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci)
    {
        if (window == client.getWindow().getHandle())
        {
            WheelClient.restoreSharedPlayerList(client, key, scancode, action);
        }
    }
}
