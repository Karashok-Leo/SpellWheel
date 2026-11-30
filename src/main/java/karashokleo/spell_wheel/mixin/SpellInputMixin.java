package karashokleo.spell_wheel.mixin;

import karashokleo.spell_wheel.SpellWheelClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.spell_engine.client.input.SpellHotbar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SpellHotbar.class, remap = false)
public abstract class SpellInputMixin
{
    @Inject(
        method = "update",
        at = @At("RETURN"),
        remap = false
    )
    private void spellWheel$bindSelection(ClientPlayerEntity player, GameOptions options, CallbackInfoReturnable<Boolean> cir)
    {
        SpellWheelClient.bindSelection((SpellHotbar) (Object) this, player);
    }
}
