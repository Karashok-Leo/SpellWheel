package karashokleo.spell_wheel.mixin;

import karashokleo.spell_wheel.WheelClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.spell_engine.client.input.SpellHotbar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

@Mixin(value = SpellHotbar.class, remap = false)
public abstract class SpellInputMixin
{
    @ModifyVariable(
        method = "handle(Lnet/minecraft/client/network/ClientPlayerEntity;Ljava/util/List;Lnet/minecraft/client/option/GameOptions;)Lnet/spell_engine/client/input/SpellHotbar$Handle;",
        at = @At("HEAD"),
        argsOnly = true,
        remap = false,
        name = "slots"
    )
    private List<SpellHotbar.Slot> spellWheel$routeUse(List<SpellHotbar.Slot> original, ClientPlayerEntity player, List<SpellHotbar.Slot> slots, GameOptions options)
    {
        return WheelClient.route(original, player, options);
    }
}
