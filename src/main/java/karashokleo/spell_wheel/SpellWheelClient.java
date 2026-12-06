package karashokleo.spell_wheel;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.spell_engine.client.gui.SpellTooltip;
import net.spell_engine.client.input.SpellHotbar;
import net.spell_engine.internals.casting.SpellCasterClient;

public final class SpellWheelClient implements ClientModInitializer
{
    private static final SpellWheelOverlay OVERLAY = new SpellWheelOverlay();
    private static final Identifier OFFHAND_ACTION = new Identifier("spell_engine", "use_offhand_item");
    private static ClientPlayerEntity owner;
    private static Identifier selected;

    @Override
    public void onInitializeClient()
    {
        SpellWheelConfig.load();
        SpellWheelMaterial.register();
        SpellWheelFade.register();
        registerOverlay();
        SpellWheelInput.register();
        SpellWheelCommands.register();
        ClientTickEvents.START_CLIENT_TICK.register(SpellWheelClient::startTick);
        ClientTickEvents.END_CLIENT_TICK.register(SpellWheelClient::endTick);
    }

    private static void registerOverlay()
    {
        // Spell Engine draws the spell bar in the default phase, beneath the translucent wheel panels.
        var wheelPhase = new Identifier("spell_wheel", "wheel_overlay");
        HudRenderCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, wheelPhase);
        HudRenderCallback.EVENT.register(wheelPhase, (context, delta) ->
        {
            var client = MinecraftClient.getInstance();
            if (!SpellWheelConfig.enabled() || !canPlay(client) || (client.currentScreen != null && !(client.currentScreen instanceof SpellWheelScreen)))
            {
                OVERLAY.clear();
                return;
            }
            OVERLAY.render(context, client, delta);
        });
    }

    public static boolean enabled()
    {
        return SpellWheelConfig.enabled();
    }

    public static boolean canPlay(MinecraftClient client)
    {
        return client.player != null && client.player.isAlive() && !client.player.isSpectator() && client.isWindowFocused();
    }

    private static void startTick(MinecraftClient client)
    {
        if (owner != client.player)
        {
            owner = client.player;
            selected = null;
            OVERLAY.clear();
        }
    }

    public static void setEnabled(MinecraftClient client, boolean value)
    {
        if (SpellWheelConfig.enabled() == value)
        {
            return;
        }
        SpellWheelConfig.setEnabled(value);
        if (!value && client.currentScreen instanceof SpellWheelScreen screen)
        {
            screen.close();
        }
        if (client.player != null)
        {
            ((SpellCasterClient) client.player).cancelSpellCast();
        }
    }

    private static void endTick(MinecraftClient client)
    {
        boolean open = SpellWheelInput.pollWheel(client);
        if (!canPlay(client))
        {
            if (client.currentScreen instanceof SpellWheelScreen screen)
            {
                screen.close();
            }
            return;
        }
        if (!open || !SpellWheelConfig.enabled() || client.currentScreen != null)
        {
            return;
        }

        var chosen = selectedSlot(client.player);
        if (chosen != null)
        {
            var slots = SpellHotbar.INSTANCE.slots.stream().filter(SpellWheelClient::selectable).toList();
            var window = client.getWindow();
            var wheel = SpellWheelInput.wheelKey();
            OVERLAY.open(slots, chosen.spell().id(), wheel, window.getScaledWidth(), window.getScaledHeight());
            client.setScreen(new SpellWheelScreen(OVERLAY, wheel));
        }
    }

    public static boolean selectable(SpellHotbar.Slot slot)
    {
        return !slot.spell().id().equals(OFFHAND_ACTION);
    }

    public static SpellHotbar.Slot selectedSlot(ClientPlayerEntity player)
    {
        if (player == null || player != owner || player.isSpectator() || !player.isAlive())
        {
            return null;
        }
        SpellHotbar.Slot first = null;
        for (var slot : SpellHotbar.INSTANCE.slots)
        {
            if (!selectable(slot))
            {
                continue;
            }
            if (slot.spell().id().equals(selected))
            {
                return slot;
            }
            if (first == null)
            {
                first = slot;
            }
        }
        if (first != null)
        {
            selected = first.spell().id();
        }
        return first;
    }

    public static void select(MinecraftClient client, Identifier id)
    {
        if (!SpellWheelConfig.enabled() || client.player == null || owner != client.player)
        {
            return;
        }
        SpellHotbar.INSTANCE.update(client.player, client.options);
        for (var slot : SpellHotbar.INSTANCE.slots)
        {
            if (selectable(slot) && slot.spell().id().equals(id))
            {
                selected = id;
                return;
            }
        }
    }

    public static Text spellName(SpellHotbar.Slot slot)
    {
        var id = slot.spell().id();
        return Text.translatableWithFallback(SpellTooltip.spellTranslationKey(id), id.toString());
    }

    public static int schoolColor(SpellHotbar.Slot slot)
    {
        var school = slot.spell().spell().school;
        return school == null ? 0xFFFFFF : school.color & 0xFFFFFF;
    }
}
