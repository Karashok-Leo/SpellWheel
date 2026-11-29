package karashokleo.spell_wheel.mixin;

import karashokleo.spell_wheel.SpellHud;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.spell_engine.client.gui.HudConfigScreen;
import net.spell_engine.client.gui.HudRenderHelper.SpellHotBarWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SpellHotBarWidget.class, remap = false)
public abstract class SpellHudMixin
{
    @Inject(
        method = "render",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private static void spellWheel$wrapBar(DrawContext context, int screenWidth, int screenHeight, SpellHotBarWidget.ViewModel viewModel, CallbackInfo ci)
    {
        if (MinecraftClient.getInstance().currentScreen instanceof HudConfigScreen)
        {
            return;
        }
        SpellHud.render(context, screenWidth, screenHeight, viewModel);
        ci.cancel();
    }
}
