package karashokleo.spell_wheel;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.spell_engine.client.input.SpellHotbar;
import net.spell_engine.client.input.WrappedKeybinding;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public final class SpellWheelInput
{
    private static final WrappedKeybinding USE_BINDING = new WrappedKeybinding(null, WrappedKeybinding.VanillaAlternative.USE_KEY)
    {
        @Override
        public Unwrapped get(GameOptions options)
        {
            return new Unwrapped(options.useKey, Category.USE_KEY);
        }
    };
    private static KeyBinding wheel;
    private static boolean wheelHeld;

    private SpellWheelInput()
    {
    }

    public static void register()
    {
        wheel = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.spell_wheel.open_wheel", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, "category.spell_wheel"));
    }

    public static KeyBinding wheelKey()
    {
        return wheel;
    }

    public static boolean pollWheel(MinecraftClient client)
    {
        boolean pressed = consumePresses(wheel);
        boolean open = pressed && wheel.isPressed() && !wheelHeld;
        if (!(client.currentScreen instanceof SpellWheelScreen))
        {
            wheelHeld = isHeld(client, wheel, wheelHeld);
        }
        return open;
    }

    public static void releaseWheel()
    {
        wheelHeld = false;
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

    private static boolean isHeld(MinecraftClient client, KeyBinding binding, boolean wasHeld)
    {
        return binding.isPressed() || wasHeld && stillHeldAfterScreen(client, binding);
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

    public static void bindSelection(SpellHotbar hotbar, ClientPlayerEntity player)
    {
        if (!SpellWheelConfig.enabled())
        {
            return;
        }
        var client = MinecraftClient.getInstance();
        var chosen = SpellWheelClient.canPlay(client) && client.currentScreen == null ? SpellWheelClient.selectedSlot(player) : null;
        var useSlot = chosen == null ? null : new SpellHotbar.Slot(chosen.spell(), chosen.castMode(), USE_BINDING, null);
        hotbar.slots.replaceAll(slot -> slot == chosen ? useSlot : new SpellHotbar.Slot(slot.spell(), slot.castMode(), null, null));
        hotbar.structuredSlots = new SpellHotbar.StructuredSlots(useSlot, List.of());
    }
}
