package karashokleo.spell_wheel;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.spell_engine.client.input.SpellHotbar;
import net.spell_engine.client.util.SpellRender;
import net.spell_engine.internals.casting.SpellCasterClient;

import java.util.ArrayList;
import java.util.List;

public final class SpellWheelOverlay
{
    private final SpellWheelTransition transition = new SpellWheelTransition();
    private final List<SpellWheelPage> visiblePages = new ArrayList<>();
    private final SpellWheelPagination pagination = new SpellWheelPagination();
    private List<SpellHotbar.Slot> spells = List.of();
    private Identifier selection;
    private KeyBinding trigger;
    private int accent;
    private SpellWheelPage cards;
    private long turnTime = -1;
    private int turnDirection;
    private int page;
    private int width, height;
    private double cursorX, cursorY;
    private long lastMotionTime = -1;
    private double parallaxMouseX, parallaxMouseY;
    private double dialAngle = SpellWheelLayout.TOP;
    private float gazeX, gazeY;
    private boolean gazeOutside;
    private boolean active;

    public void open(List<SpellHotbar.Slot> spells, Identifier selection, KeyBinding trigger, int width, int height)
    {
        this.spells = spells;
        this.selection = selection;
        this.trigger = trigger;
        this.accent = spells.stream()
            .filter(slot -> slot.spell().id().equals(selection))
            .findFirst()
            .map(SpellWheelClient::schoolColor)
            .orElse(0xDACFBA);
        this.page = 0;
        for (int i = 0; i < spells.size(); i++)
        {
            if (spells.get(i).spell().id().equals(selection))
            {
                this.page = i / capacity();
                break;
            }
        }
        this.cursorX = 0;
        this.cursorY = 0;
        this.lastMotionTime = -1;
        this.parallaxMouseX = 0;
        this.parallaxMouseY = 0;
        this.dialAngle = SpellWheelLayout.TOP;
        this.gazeX = 0;
        this.gazeY = 0;
        this.gazeOutside = false;
        this.active = true;
        transition.open(Util.getMeasuringTimeMs());
        rebuildLayout(width, height);
    }

    public void close()
    {
        if (!active)
        {
            return;
        }
        if (SpellWheelConfig.wheelTransition())
        {
            transition.close(Util.getMeasuringTimeMs());
        } else
        {
            clear();
        }
    }

    public void clear()
    {
        active = false;
        visiblePages.clear();
        cards = null;
    }

    public void syncCursor(MinecraftClient client, int screenWidth, int screenHeight)
    {
        var window = client.getWindow();
        cursorX = client.mouse.getX() * screenWidth / window.getWidth() - screenWidth / 2.0;
        cursorY = client.mouse.getY() * screenHeight / window.getHeight() - screenHeight / 2.0;
    }

    public int hit(double dx, double dy)
    {
        return cards == null ? -1 : SpellWheelLayout.hit(cards.ring, dx, dy);
    }

    public Identifier slotId(int index)
    {
        return cards.spells.get(index).spell().id();
    }

    public void scroll(double amount)
    {
        if (!active || amount == 0 || pages() <= 1)
        {
            return;
        }
        long now = Util.getMeasuringTimeMs();
        sampleTurn(now);
        turnDirection = amount < 0 ? 1 : -1;
        page = Math.floorMod(currentPage() + turnDirection, pages());
        pagination.turnTo(page, pages(), now);
        cards = null;
        for (var layer : visiblePages)
        {
            if (layer.index == page)
            {
                cards = layer;
            }
        }
        if (cards == null)
        {
            cards = pageCards(page);
            cards.enterFrom(turnDirection);
            visiblePages.add(cards);
        }
        for (var layer : visiblePages)
        {
            layer.startTurn();
        }
        turnTime = now;
    }

    public void render(DrawContext context, MinecraftClient client, float delta)
    {
        if (!active)
        {
            return;
        }
        long now = Util.getMeasuringTimeMs();
        if (transition.finished(now))
        {
            clear();
            return;
        }
        int scaledWidth = client.getWindow().getScaledWidth();
        int scaledHeight = client.getWindow().getScaledHeight();
        if (scaledWidth != width || scaledHeight != height)
        {
            rebuildLayout(scaledWidth, scaledHeight);
        }
        if (cards == null)
        {
            return;
        }

        if (client.currentScreen instanceof SpellWheelScreen)
        {
            syncCursor(client, width, height);
        }

        var matrices = context.getMatrices();
        matrices.push();
        matrices.translate(0, 0, 350);
        renderContents(context, client, now, delta);
        matrices.pop();
    }

    private void renderContents(DrawContext context, MinecraftClient client, long now, float delta)
    {
        int hover = SpellWheelLayout.hit(cards.ring, cursorX, cursorY);
        if (Math.hypot(cursorX, cursorY) >= 3)
        {
            dialAngle = Math.atan2(cursorY, cursorX);
        }
        updateGaze((float) (cursorX * 4 / width), (float) (cursorY * 4 / height));
        long elapsed = updateParallax(now);
        float phase = Math.floorMod(now, 3400L) / 3400f;
        cards.update(parallaxMouseX, parallaxMouseY, hover, cursorX, cursorY, phase, elapsed);
        pagination.update(now);
        sampleTurn(now);
        float reveal = SpellWheelConfig.wheelTransition() ? transition.revealMs(now) : SpellWheelTransition.OPEN_MS;
        float close = SpellWheelConfig.wheelTransition() ? transition.closeMs(now) : 0f;
        float visibility = SpellWheelTransition.cardVisibility(reveal, close);
        boolean separateFaces = turnTime >= 0 || visibility < 1f;
        drawMaterial(context, cards, hover, phase, reveal, close, 0f, separateFaces ? SpellWheelMaterial.BASE : SpellWheelMaterial.ALL);
        if (separateFaces)
        {
            for (var layer : visiblePages)
            {
                drawPage(context, client, layer, phase, reveal, close, visibility, delta);
            }
        } else
        {
            drawContents(context, client, cards, 1f, delta);
        }

        var selectedSlot = cards.chosen >= 0 ? cards.spells.get(cards.chosen) : selectedSlot();
        var inspectedSlot = hover >= 0 ? cards.spells.get(hover) : selectedSlot;
        float panelOpacity = SpellWheelTransition.ease(98, 223, reveal) * (1f - SpellWheelTransition.ease(0, 68, close));
        SpellWheelFade.draw(context, panelOpacity, () -> SpellWheelPanels.draw(context, client, client.textRenderer, width, height, cards.ring.outer(), inspectedSlot, selectedSlot, trigger, pages()));
        RenderSystem.disableBlend();
    }

    private void rebuildLayout(int width, int height)
    {
        this.width = width;
        this.height = height;
        this.lastMotionTime = -1;
        pagination.reset(currentPage(), pages());
        visiblePages.clear();
        turnTime = -1;
        cards = pageCards(currentPage());
        cards.opacity = 1f;
        visiblePages.add(cards);
    }

    private int capacity()
    {
        return SpellWheelLayout.MAX_PAGE_SIZE;
    }

    private int pages()
    {
        return (spells.size() + capacity() - 1) / capacity();
    }

    private int currentPage()
    {
        return Math.min(page, pages() - 1);
    }

    private SpellWheelPage pageCards(int index)
    {
        int start = index * capacity();
        var result = new SpellWheelPage(index, spells.subList(start, Math.min(start + capacity(), spells.size())), selection, width, height);
        result.update(parallaxMouseX, parallaxMouseY, -1, cursorX, cursorY, Math.floorMod(Util.getMeasuringTimeMs(), 3400L) / 3400f, 0L);
        return result;
    }

    private void drawMaterial(DrawContext context, SpellWheelPage data, int hover, float phase, float reveal, float close, float angle, int pass)
    {
        SpellWheelMaterial.draw(context, width, height, data.ring, hover, dialAngle, gazeX, gazeY, accent, currentPage(), pages(), pagination, data.slotData, data.chosen, data.slotLift, phase, data.equippedScale, data.faceMotion.transforms, reveal, close, angle, pass);
    }

    private void drawPage(DrawContext context, MinecraftClient client, SpellWheelPage data, float phase, float reveal, float close, float visibility, float delta)
    {
        SpellWheelFade.draw(context, data.opacity * visibility, () ->
        {
            drawMaterial(context, data, -1, phase, reveal, close, data.angle, SpellWheelMaterial.FACES);
            drawContents(context, client, data, visibility, delta);
        });
    }

    private void drawContents(DrawContext context, MinecraftClient client, SpellWheelPage data, float visibility, float delta)
    {
        double cosine = Math.cos(data.angle), sine = Math.sin(data.angle);
        for (int order = 0; order < data.ring.count(); order++)
        {
            int index = order;
            if (data.chosen >= 0 && order >= data.chosen)
            {
                index = order == data.ring.count() - 1 ? data.chosen : order + 1;
            }
            float x = data.slotData[4 * index], y = data.slotData[4 * index + 1];
            float retreat = 1f - 2.65f * (1f - visibility) / Math.max(1f, (float) Math.hypot(x, y));
            float cx = width / 2 + (float) ((cosine * x - sine * y) * retreat);
            float cy = height / 2 + (float) ((sine * x + cosine * y) * retreat);
            float scale = index == data.chosen ? data.equippedScale : 1f + SpellWheelLayout.HOVER_LIFT_SCALE * data.slotLift[index];
            var slot = data.spells.get(index);
            SpellWheelFace.draw(context, cx, cy, scale * (.92f + .08f * visibility), data.faceMotion.transforms, index, () -> drawSlotContents(context, client, slot, delta));
        }
    }

    private void sampleTurn(long now)
    {
        if (turnTime < 0)
        {
            return;
        }
        long elapsed = now - turnTime;
        for (int i = visiblePages.size() - 1; i >= 0; i--)
        {
            var layer = visiblePages.get(i);
            layer.sampleTurn(elapsed, turnDirection, layer == cards);
            if (layer != cards && layer.opacity < 0.002f)
            {
                visiblePages.remove(i);
            }
        }
        if (elapsed >= SpellWheelPagination.TURN_DURATION_MS)
        {
            turnTime = -1;
        }
    }

    private SpellHotbar.Slot selectedSlot()
    {
        for (var slot : spells)
        {
            if (slot.spell().id().equals(selection))
            {
                return slot;
            }
        }
        return null;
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
            float tx = Math.abs(x) > 1 ? (Math.copySign(1, x) - gazeX) / (x - gazeX) : 1;
            float ty = Math.abs(y) > 1 ? (Math.copySign(1, y) - gazeY) / (y - gazeY) : 1;
            float t = Math.min(tx, ty);
            gazeX += t * (x - gazeX);
            gazeY += t * (y - gazeY);
        }
        gazeOutside = outside;
    }

    private long updateParallax(long now)
    {
        long elapsed = lastMotionTime < 0 ? 0 : now - lastMotionTime;
        double follow = lastMotionTime < 0 ? 1 : -Math.expm1(-elapsed / 45.0);
        parallaxMouseX += (cursorX - parallaxMouseX) * follow;
        parallaxMouseY += (cursorY - parallaxMouseY) * follow;
        lastMotionTime = now;
        return elapsed;
    }

    private static void drawSlotContents(DrawContext context, MinecraftClient client, SpellHotbar.Slot slot, float delta)
    {
        if (client.player == null)
        {
            return;
        }
        var id = slot.spell().id();
        var itemUse = slot.spell().spell().item_use;
        var stack = itemUse != null && itemUse.shows_item_as_icon ? SpellHotbar.expectedUseStack(client.player) : ItemStack.EMPTY;
        if (stack.isEmpty())
        {
            context.drawTexture(SpellRender.iconTexture(id), -8, -8, 0, 0, 16, 16, 16, 16);
        } else
        {
            context.drawItem(stack, -8, -8);
        }
        if (client.player instanceof SpellCasterClient caster)
        {
            drawCooldown(context, caster.getCooldownManager().getCooldownProgress(id, delta), -8, -8);
        }
    }

    private static void drawCooldown(DrawContext context, float fraction, int x, int y)
    {
        int rows = Math.min(16, Math.round(Math.min(1f, fraction) * 16));
        if (rows > 0)
        {
            context.fill(RenderLayer.getGuiOverlay(), x, y + 16 - rows, x + 16, y + 16, 0xAA121724);
        }
    }
}
