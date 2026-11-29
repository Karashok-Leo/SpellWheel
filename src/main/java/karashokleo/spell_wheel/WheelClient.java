package karashokleo.spell_wheel;

import karashokleo.spell_wheel.mixin.UseKeyAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.spell_engine.client.SpellEngineClient;
import net.spell_engine.client.gui.SpellTooltip;
import net.spell_engine.client.input.Keybindings;
import net.spell_engine.client.input.SpellHotbar;
import net.spell_engine.client.input.WrappedKeybinding;
import net.spell_engine.internals.casting.SpellCast;
import net.spell_engine.internals.casting.SpellCasterClient;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public final class WheelClient implements ClientModInitializer
{
    private static final Identifier OFFHAND_ACTION = new Identifier("spell_engine", "use_offhand_item");
    private static boolean usePulse;
    private static final KeyBinding ROUTED_KEY = new KeyBinding(
        "key.spell_wheel.internal_use", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "category.spell_wheel")
    {
        @Override
        public boolean isPressed()
        {
            return usePulse || MinecraftClient.getInstance().options.useKey.isPressed();
        }
    };
    private static final WrappedKeybinding USE_BINDING = new WrappedKeybinding(null, WrappedKeybinding.VanillaAlternative.USE_KEY)
    {
        @Override
        public Unwrapped get(GameOptions options)
        {
            return new Unwrapped(ROUTED_KEY, Category.USE_KEY);
        }
    };
    private static KeyBinding wheel;
    private static KeyBinding toggle;
    private static ClientPlayerEntity owner;
    private static Identifier selected;
    private static boolean enabled = true;
    private static boolean wheelRequested;
    private static boolean toggleRequested;
    private static boolean wheelKeyboardHeld;

    @Override
    public void onInitializeClient()
    {
        wheel = register("open_wheel", GLFW.GLFW_KEY_TAB);
        toggle = register("toggle", GLFW.GLFW_KEY_SEMICOLON);
        ClientTickEvents.START_CLIENT_TICK.register(WheelClient::startTick);
        ClientTickEvents.END_CLIENT_TICK.register(WheelClient::endTick);
    }

    private static KeyBinding register(String name, int key)
    {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.spell_wheel." + name, InputUtil.Type.KEYSYM, key, "category.spell_wheel"));
    }

    public static boolean enabled()
    {
        return enabled;
    }

    // Observe keyboard events directly: the vanilla binding map can give shared Tab to either binding.
    public static void onKey(MinecraftClient client, int key, int scanCode, int action)
    {
        if (wheel == null || action == GLFW.GLFW_REPEAT)
        {
            return;
        }
        boolean pressed = action == GLFW.GLFW_PRESS;
        if (wheel.matchesKey(key, scanCode))
        {
            wheelKeyboardHeld = pressed;
            if (pressed && client.currentScreen == null)
            {
                wheelRequested = true;
            }
        }
        if (pressed && toggle.matchesKey(key, scanCode)
            && (client.currentScreen == null || client.currentScreen instanceof WheelScreen))
        {
            toggleRequested = true;
        }
    }

    public static void restoreSharedPlayerList(MinecraftClient client, int key, int scanCode, int action)
    {
        if (wheel == null || client.options == null || action == GLFW.GLFW_REPEAT
            || !wheel.matchesKey(key, scanCode) || !client.options.playerListKey.matchesKey(key, scanCode))
        {
            return;
        }
        boolean wheelOwnsKey = enabled && canPlay(client)
            && (client.currentScreen instanceof WheelScreen
            || client.currentScreen == null && selectedSlot(client.player) != null);
        client.options.playerListKey.setPressed(action == GLFW.GLFW_PRESS
            && client.currentScreen == null && !wheelOwnsKey);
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
        }
        usePulse = false;
        boolean toggled = toggleRequested;
        toggleRequested = false;
        while (toggle.wasPressed())
        {
            toggled |= KeyBindingHelper.getBoundKeyOf(toggle).getCategory() == InputUtil.Type.MOUSE;
        }
        if (!toggled || !canPlay(client)
            || client.currentScreen != null && !(client.currentScreen instanceof WheelScreen))
        {
            return;
        }
        enabled = !enabled;
        wheelRequested = false;
        if (client.currentScreen instanceof WheelScreen screen)
        {
            screen.close();
        }
        ((SpellCasterClient) client.player).cancelSpellCast();
        client.player.sendMessage(Text.translatable(enabled ? "spell_wheel.enabled" : "spell_wheel.disabled"), true);
    }

    private static void endTick(MinecraftClient client)
    {
        if (!canPlay(client))
        {
            if (client.currentScreen instanceof WheelScreen screen)
            {
                screen.close();
            }
            wheelKeyboardHeld = false;
        }
        boolean requested = wheelRequested;
        wheelRequested = false;
        while (wheel.wasPressed())
        {
            requested |= KeyBindingHelper.getBoundKeyOf(wheel).getCategory() == InputUtil.Type.MOUSE;
        }
        if (!requested || !enabled || !bindingHeld(client) || !canPlay(client) || client.currentScreen != null)
        {
            return;
        }

        var slots = SpellHotbar.INSTANCE.slots.stream().filter(WheelClient::selectable).toList();
        if (!slots.isEmpty())
        {
            client.options.playerListKey.setPressed(false);
            client.setScreen(new WheelScreen(slots, selectedSlot(client.player).spell().id(), wheel));
        }
    }

    private static boolean bindingHeld(MinecraftClient client)
    {
        var key = KeyBindingHelper.getBoundKeyOf(wheel);
        if (key.getCategory() == InputUtil.Type.MOUSE)
        {
            return GLFW.glfwGetMouseButton(client.getWindow().getHandle(), key.getCode()) == GLFW.GLFW_PRESS;
        }
        return wheelKeyboardHeld;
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

    private static boolean bypass(GameOptions options)
    {
        return Keybindings.bypass_spell_hotbar.isPressed()
            || (SpellEngineClient.config.sneakingByPassSpellHotbar && options.sneakKey.isPressed());
    }

    public static boolean reserveUse(MinecraftClient client)
    {
        if (!enabled || !canPlay(client) || client.currentScreen != null || bypass(client.options))
        {
            return false;
        }
        var slot = selectedSlot(client.player);
        return slot != null && slot.castMode() != SpellCast.Mode.ITEM_USE;
    }

    // The wheel owns the spell inputs, not Minecraft's actual hotbar keys.
    public static List<SpellHotbar.Slot> route(List<SpellHotbar.Slot> vanilla, ClientPlayerEntity player, GameOptions options)
    {
        if (!enabled)
        {
            return vanilla;
        }
        var client = MinecraftClient.getInstance();
        var chosen = selectedSlot(player);
        if (chosen == null || !canPlay(client) || client.currentScreen != null || bypass(options))
        {
            return List.of();
        }
        usePulse |= ((UseKeyAccessor) options.useKey).spellWheel$queuedPresses() > 0;
        return List.of(new SpellHotbar.Slot(chosen.spell(), chosen.castMode(), USE_BINDING, null));
    }
}
