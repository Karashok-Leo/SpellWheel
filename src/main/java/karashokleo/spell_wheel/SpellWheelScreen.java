package karashokleo.spell_wheel;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.spell_engine.client.input.SpellHotbar;
import net.spell_engine.client.util.SpellRender;
import net.spell_engine.internals.casting.SpellCasterClient;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public final class SpellWheelScreen extends Screen
{
    private final List<SpellHotbar.Slot> spells;
    private final Identifier selection;
    private final KeyBinding trigger;
    private final KeyBinding toggle;
    private final int accent;
    private int page;
    private boolean centered;
    private double dialAngle = SpellWheelLayout.TOP;
    private float gazeX, gazeY;
    private boolean gazeOutside;

    public SpellWheelScreen(List<SpellHotbar.Slot> spells, Identifier selection, KeyBinding trigger, KeyBinding toggle)
    {
        super(Text.translatable("spell_wheel.title"));
        this.spells = spells;
        this.selection = selection;
        this.trigger = trigger;
        this.toggle = toggle;
        this.accent = spells.stream()
            .filter(slot -> slot.spell().id().equals(selection))
            .findFirst()
            .map(SpellWheelClient::schoolColor)
            .orElse(0xDACFBA);
    }

    @Override
    protected void init()
    {
        if (client == null)
        {
            return;
        }
        if (centered)
        {
            return;
        }
        centered = true;
        for (int i = 0; i < spells.size(); i++)
        {
            if (spells.get(i).spell().id().equals(selection))
            {
                page = i / capacity();
                break;
            }
        }
        var window = client.getWindow();
        GLFW.glfwSetCursorPos(window.getHandle(), window.getWidth() / 2.0, window.getHeight() / 2.0);
    }

    private int capacity()
    {
        return SpellWheelLayout.capacity(width, height);
    }

    private int pages()
    {
        return (spells.size() + capacity() - 1) / capacity();
    }

    private int first()
    {
        return Math.min(page, pages() - 1) * capacity();
    }

    private SpellWheelLayout.Ring[] rings()
    {
        return SpellWheelLayout.rings(Math.min(capacity(), spells.size() - first()), width, height);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta)
    {
        if (client == null)
        {
            return;
        }
        int cx = width / 2;
        int cy = height / 2;
        int first = first();
        var rings = rings();
        var window = client.getWindow();
        double dx = client.mouse.getX() * width / window.getWidth() - cx;
        double dy = client.mouse.getY() * height / window.getHeight() - cy;
        double distance = Math.hypot(dx, dy);
        int hover = SpellWheelLayout.hit(rings, dx, dy);
        if (distance >= 3)
        {
            dialAngle = Math.atan2(dy, dx);
        }
        float rim = rings[rings.length - 1].outer();
        float hub = rings[0].inner() - 3;

        context.fillGradient(0, 0, width, height, SpellWheelArt.TOP_SHADE, SpellWheelArt.BOTTOM_SHADE);
        float pixel = (float) width / client.getWindow().getFramebufferWidth();
        var art = new SpellWheelArt(context, cx, cy, pixel);
        // The ornament follows the cursor; spell sectors remain stable targets.
        art.base(hub, rim, accent, dialAngle);
        for (var ring : rings)
        {
            for (int i = 0; i < ring.count(); i++)
            {
                int index = ring.first() + i;
                var slot = spells.get(first + index);
                boolean chosen = slot.spell().id().equals(selection);
                art.slice(ring, ring.angle(i), SpellWheelClient.schoolColor(slot), index == hover, chosen);
            }
        }

        for (var ring : rings)
        {
            float halfSpacing = ring.count() == 1 ? 16 : ring.midRadius() * (float) Math.sin(ring.step() / 2) - 1;
            for (int i = 0; i < ring.count(); i++)
            {
                int index = ring.first() + i;
                var slot = spells.get(first + index);
                art.plate(iconX(cx, ring, i), iconY(cy, ring, i), halfSpacing, SpellWheelClient.schoolColor(slot),
                    index == hover, slot.spell().id().equals(selection));
            }
        }
        // A centered rectangle, half the viewport on each axis, is one quarter of its area.
        updateGaze((float) (dx * 4 / width), (float) (dy * 4 / height));
        art.center(accent, gazeX, gazeY);
        art.finish();

        for (var ring : rings)
        {
            for (int i = 0; i < ring.count(); i++)
            {
                var slot = spells.get(first + ring.first() + i);
                var id = slot.spell().id();
                int x = iconX(cx, ring, i);
                int y = iconY(cy, ring, i);
                var itemUse = slot.spell().spell().item_use;
                if (itemUse != null && itemUse.shows_item_as_icon && client.player != null)
                {
                    var stack = SpellHotbar.expectedUseStack(client.player);
                    if (!stack.isEmpty())
                    {
                        context.drawItem(stack, x, y);
                    } else
                    {
                        icon(context, id, x, y);
                    }
                } else
                {
                    icon(context, id, x, y);
                }
                if (client.player instanceof SpellCasterClient caster)
                {
                    SpellHud.cooldown(context, caster.getCooldownManager().getCooldownProgress(id, delta), x, y);
                }
            }
        }

        if (hover >= 0)
        {
            var slot = spells.get(first + hover);
            var label = SpellWheelClient.spellName(slot);
            int y = Math.max(4, cy - (int) rim - 23);
            SpellHud.centerLabel(context, textRenderer, label, cx, y, width - 18, SpellWheelClient.schoolColor(slot));
        }
        if (pages() > 1)
        {
            int y = Math.min(height - 7, cy + (int) rim + 9);
            int current = Math.min(page, pages() - 1);
            for (int i = 0; i < pages(); i++)
            {
                int x = cx + 8 * i - 4 * (pages() - 1);
                context.fill(x - 2, y, x + 2, y + 3, i == current ? 0xFFE7EFFE : 0xFF616E86);
            }
        }
        RenderSystem.disableBlend();
    }

    private void updateGaze(float x, float y)
    {
        boolean outside = Math.max(Math.abs(x), Math.abs(y)) > 1;
        if (!outside)
        {
            gazeX = x;
            gazeY = y;
        } else if (!gazeOutside)
        {
            // Preserve the exit point even if one frame steps across the boundary.
            float tx = Math.abs(x) > 1 ? (Math.copySign(1, x) - gazeX) / (x - gazeX) : 1;
            float ty = Math.abs(y) > 1 ? (Math.copySign(1, y) - gazeY) / (y - gazeY) : 1;
            float t = Math.min(tx, ty);
            gazeX += t * (x - gazeX);
            gazeY += t * (y - gazeY);
        }
        gazeOutside = outside;
    }

    private static int iconX(int cx, SpellWheelLayout.Ring ring, int index)
    {
        return cx + (int) Math.round(Math.cos(ring.angle(index)) * ring.midRadius()) - 8;
    }

    private static int iconY(int cy, SpellWheelLayout.Ring ring, int index)
    {
        return cy + (int) Math.round(Math.sin(ring.angle(index)) * ring.midRadius()) - 8;
    }

    private static void icon(DrawContext context, Identifier id, int x, int y)
    {
        context.drawTexture(SpellRender.iconTexture(id), x, y, 0, 0, 16, 16, 16, 16);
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
        if (amount != 0 && pages() > 1)
        {
            page = Math.floorMod(Math.min(page, pages() - 1) + (amount < 0 ? 1 : -1), pages());
        }
        return true;
    }

    private void choose(double x, double y)
    {
        SpellWheelClient.releaseWheel();
        if (client == null)
        {
            return;
        }
        int index = SpellWheelLayout.hit(rings(), x - (double) width / 2, y - (double) height / 2);
        if (index >= 0 && client.isWindowFocused())
        {
            SpellWheelClient.select(client, spells.get(first() + index).spell().id());
        }
        close();
    }
}
