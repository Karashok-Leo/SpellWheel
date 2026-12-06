package karashokleo.spell_wheel;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public final class SpellWheelScreen extends Screen
{
    private final SpellWheelOverlay overlay;
    private final KeyBinding trigger;
    private final KeyBinding toggle;
    private boolean centered;

    public SpellWheelScreen(SpellWheelOverlay overlay, KeyBinding trigger, KeyBinding toggle)
    {
        super(Text.translatable("spell_wheel.title"));
        this.overlay = overlay;
        this.trigger = trigger;
        this.toggle = toggle;
    }

    @Override
    protected void init()
    {
        if (client != null && !centered)
        {
            centered = true;
            var window = client.getWindow();
            GLFW.glfwSetCursorPos(window.getHandle(), window.getWidth() / 2.0, window.getHeight() / 2.0);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta)
    {
    }

    @Override
    public boolean shouldPause()
    {
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers)
    {
        if (client != null && toggle.matchesKey(keyCode, scanCode))
        {
            SpellWheelClient.toggleMode(client);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers)
    {
        if (client == null)
        {
            return false;
        }
        if (trigger.matchesKey(keyCode, scanCode))
        {
            var window = client.getWindow();
            choose(client.mouse.getX() * width / window.getWidth(), client.mouse.getY() * height / window.getHeight());
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button)
    {
        if (client != null && toggle.matchesMouse(button))
        {
            SpellWheelClient.toggleMode(client);
        } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && !trigger.matchesMouse(button))
        {
            close();
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button)
    {
        if (trigger.matchesMouse(button))
        {
            choose(x, y);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount)
    {
        overlay.scroll(amount);
        return true;
    }

    @Override
    public void close()
    {
        if (client == null || client.currentScreen != this)
        {
            return;
        }
        overlay.syncCursor(client, width, height);
        overlay.close();
        super.close();
    }

    private void choose(double x, double y)
    {
        SpellWheelClient.releaseWheel();
        if (client == null)
        {
            return;
        }
        int index = overlay.hit(x - width / 2.0, y - height / 2.0);
        if (index >= 0 && client.isWindowFocused())
        {
            SpellWheelClient.select(client, overlay.slotId(index));
        }
        close();
    }
}
