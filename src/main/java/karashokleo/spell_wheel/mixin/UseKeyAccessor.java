package karashokleo.spell_wheel.mixin;

import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(KeyBinding.class)
public interface UseKeyAccessor
{
    @Accessor("timesPressed")
    int spellWheel$queuedPresses();
}
