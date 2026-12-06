package karashokleo.spell_wheel;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.spell_engine.client.gui.SpellTooltip;
import net.spell_engine.client.input.SpellHotbar;
import net.spell_engine.client.input.WrappedKeybinding;
import net.spell_engine.internals.casting.SpellCasterClient;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public final class SpellWheelClient implements ClientModInitializer
{
    private static final Identifier OFFHAND_ACTION = new Identifier("spell_engine", "use_offhand_item");
    private static final WrappedKeybinding USE_BINDING = new WrappedKeybinding(null, WrappedKeybinding.VanillaAlternative.USE_KEY)
    {
        @Override
        public Unwrapped get(GameOptions options)
        {
            return new Unwrapped(options.useKey, Category.USE_KEY);
        }
    };
    private static KeyBinding wheel;
    private static KeyBinding toggle;
    private static ClientPlayerEntity owner;
    private static Identifier selected;
    private static boolean enabled = true;
    private static boolean wheelHeld;
    private static boolean toggleHeld;
    private static final SpellWheelOverlay OVERLAY = new SpellWheelOverlay();

    @Override
    public void onInitializeClient()
    {
        SpellWheelMaterial.register();
        SpellWheelFade.register();
        HudRenderCallback.EVENT.register((context, delta) ->
        {
            var client = MinecraftClient.getInstance();
            if (!enabled || !canPlay(client) || (client.currentScreen != null && !(client.currentScreen instanceof SpellWheelScreen)))
            {
                OVERLAY.clear();
                return;
            }
            OVERLAY.render(context, client, delta);
        });
        wheel = register("open_wheel", GLFW.GLFW_KEY_V);
        toggle = register("toggle", GLFW.GLFW_KEY_SEMICOLON);
        ClientTickEvents.START_CLIENT_TICK.register(SpellWheelClient::startTick);
        ClientTickEvents.END_CLIENT_TICK.register(SpellWheelClient::endTick);
    }

    private static KeyBinding register(String name, int key)
    {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding("key.spell_wheel." + name, InputUtil.Type.KEYSYM, key, "category.spell_wheel"));
    }

    public static boolean enabled()
    {
        return enabled;
    }

    private static boolean consumePresses(KeyBinding binding)
    {
        boolean pressed = false;
        while (binding.wasPressed())
        {
            pressed = true;
        }
        return pressed;
    }

    private static boolean pollWheel(MinecraftClient client)
    {
        boolean pressed = consumePresses(wheel);
        boolean open = pressed && wheel.isPressed() && !wheelHeld;
        if (!(client.currentScreen instanceof SpellWheelScreen))
        {
            wheelHeld = isHeld(client, wheel, wheelHeld);
        }
        return open;
    }

    private static boolean isHeld(MinecraftClient client, KeyBinding binding, boolean wasHeld)
    {
        return binding.isPressed() || wasHeld && stillHeldAfterScreen(client, binding);
    }

    public static void releaseWheel()
    {
        wheelHeld = false;
    }

    private static boolean stillHeldAfterScreen(MinecraftClient client, KeyBinding binding)
    {
        // macOS skips the keyboard state refresh when the game recaptures the cursor.
        var key = KeyBindingHelper.getBoundKeyOf(binding);
        return MinecraftClient.IS_SYSTEM_MAC &&
            !binding.isUnbound() &&
            key.getCategory() == InputUtil.Type.KEYSYM &&
            InputUtil.isKeyPressed(client.getWindow().getHandle(), key.getCode());
    }

    private static boolean canPlay(MinecraftClient client)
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
        boolean toggled = consumePresses(toggle) && !toggleHeld;
        toggleHeld = isHeld(client, toggle, toggleHeld);
        if (toggled && client.currentScreen == null)
        {
            toggleMode(client);
        }
    }

    public static void toggleMode(MinecraftClient client)
    {
        if (!canPlay(client))
        {
            return;
        }
        enabled = !enabled;
        if (client.currentScreen instanceof SpellWheelScreen screen)
        {
            screen.close();
            toggleHeld = true;
        }
        assert client.player != null;
        ((SpellCasterClient) client.player).cancelSpellCast();
        client.player.sendMessage(Text.translatable(enabled ? "spell_wheel.enabled" : "spell_wheel.disabled"), true);
    }

    private static void endTick(MinecraftClient client)
    {
        boolean open = pollWheel(client);
        if (!canPlay(client))
        {
            if (client.currentScreen instanceof SpellWheelScreen screen)
            {
                screen.close();
            }
            return;
        }
        if (!open || !enabled || client.currentScreen != null)
        {
            return;
        }

        var chosen = selectedSlot(client.player);
        if (chosen != null)
        {
            var slots = SpellHotbar.INSTANCE.slots.stream().filter(SpellWheelClient::selectable).toList();
            var window = client.getWindow();
            OVERLAY.open(slots, chosen.spell().id(), wheel, window.getScaledWidth(), window.getScaledHeight());
            client.setScreen(new SpellWheelScreen(OVERLAY, wheel, toggle));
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
        if (!enabled || client.player == null || owner != client.player)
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

    public static void bindSelection(SpellHotbar hotbar, ClientPlayerEntity player)
    {
        if (!enabled)
        {
            return;
        }
        var client = MinecraftClient.getInstance();
        var chosen = canPlay(client) && client.currentScreen == null ? selectedSlot(player) : null;
        var useSlot = chosen == null ? null : new SpellHotbar.Slot(chosen.spell(), chosen.castMode(), USE_BINDING, null);
        hotbar.slots.replaceAll(slot -> slot == chosen ? useSlot : new SpellHotbar.Slot(slot.spell(), slot.castMode(), null, null));
        hotbar.structuredSlots = new SpellHotbar.StructuredSlots(useSlot, List.of());
    }
}
