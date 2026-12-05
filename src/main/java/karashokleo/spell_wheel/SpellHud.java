package karashokleo.spell_wheel;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec2f;
import net.spell_engine.client.SpellEngineClient;
import net.spell_engine.client.gui.Drawable;
import net.spell_engine.client.gui.HudConfigScreen;
import net.spell_engine.client.gui.HudElement;
import net.spell_engine.client.gui.HudKeyVisuals;
import net.spell_engine.client.gui.HudRenderHelper.SpellHotBarWidget;
import net.spell_engine.client.gui.HudRenderHelper.SpellHotBarWidget.KeyBindingViewModel;
import net.spell_engine.client.input.SpellHotbar;
import net.spell_engine.client.util.Rect;
import net.spell_engine.config.HudConfig;

import java.util.ArrayList;
import java.util.List;

public final class SpellHud
{
    private static final Identifier WIDGETS = new Identifier("textures/gui/widgets.png");
    private static final HudElement DEFAULT_HOTBAR = HudConfig.defaultHotBar();

    private SpellHud()
    {
    }

    public static void render(DrawContext context, int width, int height, SpellHotBarWidget.ViewModel model)
    {
        var client = MinecraftClient.getInstance();
        var player = client.player;
        var spells = model.spells();
        var slots = player == null ? List.<SpellHotbar.Slot>of() : SpellHotbar.INSTANCE.slots;
        boolean wheelMode = SpellWheelClient.enabled();
        var selected = wheelMode ? SpellWheelClient.selectedSlot(player) : null;
        var visible = new ArrayList<Integer>(spells.size());
        for (int i = 0; i < spells.size(); i++)
        {
            if (!wheelMode || i >= slots.size() || SpellWheelClient.selectable(slots.get(i)))
            {
                visible.add(i);
            }
        }
        if (visible.isEmpty() && client.currentScreen instanceof HudConfigScreen)
        {
            // Keep the bar draggable when the only equipped action is hidden in wheel mode.
            spells = SpellHotBarWidget.ViewModel.mock().spells();
            for (int i = 0; i < spells.size(); i++)
            {
                visible.add(i);
            }
        }
        if (visible.isEmpty())
        {
            SpellHotBarWidget.lastRendered = null;
            return;
        }

        var layout = SpellHudLayout.create(width, height, visible.size(), player != null
            && player.getMainArm() == Arm.RIGHT && !player.getOffHandStack().isEmpty(), wheelMode);
        var hotbar = SpellEngineClient.hudConfig.value.hotbar;
        int dx, dy;
        if (hotbar.origin == DEFAULT_HOTBAR.origin)
        {
            // The default anchor follows the side of the vanilla hotbar. Dragging adds to that position.
            dx = Math.round(hotbar.offset.x - DEFAULT_HOTBAR.offset.x);
            dy = Math.round(hotbar.offset.y - DEFAULT_HOTBAR.offset.y);
        } else
        {
            var anchor = hotbar.origin.getPoint(width, height);
            dx = Math.round(anchor.x + hotbar.offset.x) - layout.centerX();
            dy = Math.round(anchor.y + hotbar.offset.y - (layout.top() + layout.bottomRowY() + SpellHudLayout.ROW_HEIGHT) / 2f);
        }
        int center = layout.centerX() + dx;
        int top = layout.top() + dy;
        var label = selected == null ? null : SpellWheelClient.spellName(selected);
        int halfWidth = layout.width() / 2;
        int hitTop = wheelMode ? top : top - 10;
        int hitBottom = layout.bottomRowY() + dy + SpellHudLayout.ROW_HEIGHT;
        if (label != null)
        {
            halfWidth = Math.max(halfWidth + 1, (Math.min(client.textRenderer.getWidth(label), layout.labelWidth()) + 1) / 2);
            hitTop = top - 11;
            hitBottom++; // The selected slot's frame extends one pixel below its row.
        }
        SpellHotBarWidget.lastRendered = new Rect(new Vec2f(center - halfWidth, hitTop),
            new Vec2f(center + halfWidth, hitBottom));
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        context.setShaderColor(1, 1, 1, 1);

        int next = 0;
        for (int row = 0; row < layout.rows(); row++)
        {
            int x = layout.rowX(row) + dx;
            int y = layout.rowY(row) + dy;
            int count = layout.slots(row);
            drawRow(context, x, y, count);
            for (int slot = 0; slot < count; slot++, x += SpellHudLayout.CELL)
            {
                int index = visible.get(next++);
                var spell = spells.get(index);
                if (selected != null && index < slots.size() && slots.get(index) == selected)
                {
                    widget(context, x - 1, y - 1, 0, 22, 24, 24);
                }
                if (spell.iconId() != null)
                {
                    context.drawTexture(spell.iconId(), x + 3, y + 3, 0, 0, 16, 16, 16, 16);
                } else if (spell.itemStack() != null)
                {
                    context.drawItem(spell.itemStack(), x + 3, y + 3);
                }
                cooldown(context, spell.cooldown(), x + 3, y + 3);
                if (!wheelMode)
                {
                    drawKeyHints(context, client.textRenderer, spell, x + 11, y + 2);
                }
            }
        }

        if (label != null)
        {
            centerLabel(context, client.textRenderer, label, center,
                top - 11, layout.labelWidth(), SpellWheelClient.schoolColor(selected));
        }
        context.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    private static void drawRow(DrawContext context, int x, int y, int count)
    {
        int h = SpellHudLayout.ROW_HEIGHT;
        widget(context, x, y, 0, 0, 1, h);
        for (int i = 0; i < count; i++)
        {
            widget(context, x + 1 + i * SpellHudLayout.CELL, y, 1 + i * SpellHudLayout.CELL, 0, SpellHudLayout.CELL, h);
        }
        widget(context, x + 1 + count * SpellHudLayout.CELL, y, 181, 0, 1, h);
    }

    private static void widget(DrawContext context, int x, int y, int u, int v, int w, int h)
    {
        context.drawTexture(WIDGETS, x, y, u, v, w, h, 256, 256);
    }

    private static void drawKeyHints(DrawContext context, TextRenderer font, SpellHotBarWidget.SpellViewModel spell, int center, int bottom)
    {
        var key = spell.keybinding();
        if (key == null || key.drawable() == null && key.label().isEmpty())
        {
            return;
        }
        var modifier = spell.modifier();
        if (modifier == null)
        {
            drawKey(context, font, key, center, bottom);
        } else
        {
            int a = modifier.width(font);
            int b = key.width(font);
            int left = center + 2 - (a + b) / 2;
            drawKey(context, font, modifier, left + a / 2, bottom);
            drawKey(context, font, key, left + a + 1 + b / 2, bottom);
        }
    }

    private static void drawKey(DrawContext context, TextRenderer font, KeyBindingViewModel key, int center, int bottom)
    {
        if (key.drawable() != null)
        {
            key.drawable().draw(context, center, bottom, Drawable.Anchor.CENTER, Drawable.Anchor.TRAILING);
        } else if (!key.label().isEmpty())
        {
            int width = font.getWidth(key.label());
            int left = center - width / 2;
            HudKeyVisuals.buttonLeading.draw(context, left, bottom, Drawable.Anchor.TRAILING, Drawable.Anchor.TRAILING);
            HudKeyVisuals.buttonCenter.drawFlexibleWidth(context, left, bottom, width, Drawable.Anchor.TRAILING);
            HudKeyVisuals.buttonTrailing.draw(context, left + width, bottom, Drawable.Anchor.LEADING, Drawable.Anchor.TRAILING);
            context.drawCenteredTextWithShadow(font, key.label(), center, bottom - 10, 0xFFFFFF);
        }
    }

    public static void cooldown(DrawContext context, float fraction, int x, int y)
    {
        if (fraction <= 0)
        {
            return;
        }
        int amount = Math.min(16, Math.round(fraction * 16));
        context.fill(x, y + 16 - amount, x + 16, y + 16, 0xAA121724);
    }

    public static void centerLabel(DrawContext context, TextRenderer font, Text label, int x, int y, int max, int color)
    {
        if (font.getWidth(label) <= max)
        {
            context.drawCenteredTextWithShadow(font, label, x, y, color);
            return;
        }
        String text = font.trimToWidth(label.getString(), Math.max(0, max - font.getWidth("…"))) + "…";
        context.drawCenteredTextWithShadow(font, text, x, y, color);
    }
}
