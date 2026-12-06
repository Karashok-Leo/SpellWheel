package karashokleo.spell_wheel;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class SpellWheelCommands
{
    private SpellWheelCommands()
    {
    }

    public static void register()
    {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(ClientCommandManager.literal("spell_wheel")
                .then(boolCommand("enabled", SpellWheelConfig::enabled, value -> SpellWheelClient.setEnabled(MinecraftClient.getInstance(), value), "spell_wheel.enabled", "spell_wheel.disabled"))
                .then(boolCommand("transition", SpellWheelConfig::wheelTransition, SpellWheelConfig::setWheelTransition, "spell_wheel.transition.enabled", "spell_wheel.transition.disabled"))
                .then(boolCommand("details", SpellWheelConfig::showDetailsPanel, SpellWheelConfig::setShowDetailsPanel, "spell_wheel.details.enabled", "spell_wheel.details.disabled"))
            )
        );
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> boolCommand(
        String name,
        BooleanSupplier getter,
        Consumer<Boolean> setter,
        String enabledKey,
        String disabledKey
    )
    {
        return ClientCommandManager.literal(name)
            .executes(context -> applyBoolOption(context.getSource(), !getter.getAsBoolean(), setter, enabledKey, disabledKey))
            .then(ClientCommandManager.argument("value", BoolArgumentType.bool())
                .executes(context -> applyBoolOption(context.getSource(), BoolArgumentType.getBool(context, "value"), setter, enabledKey, disabledKey)));
    }

    private static int applyBoolOption(
        FabricClientCommandSource source,
        boolean value,
        Consumer<Boolean> setter,
        String enabledKey,
        String disabledKey
    )
    {
        setter.accept(value);
        source.sendFeedback(Text.translatable(value ? enabledKey : disabledKey));
        return 1;
    }
}
