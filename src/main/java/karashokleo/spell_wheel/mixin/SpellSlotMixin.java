package karashokleo.spell_wheel.mixin;

import karashokleo.spell_wheel.WheelClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.spell_engine.client.input.SpellHotbar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SpellHotbar.Slot.class, remap = false)
public abstract class SpellSlotMixin
{
    // Spell Engine's MinecraftClient mixin checks this method before letting vanilla switch item slots.
    @Inject(
        method = "getKeyBinding",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private void spellWheel$yieldVanillaSlots(GameOptions options, CallbackInfoReturnable<KeyBinding> cir)
    {
        if (WheelClient.enabled())
        {
            cir.setReturnValue(null);
        }
    }
}
