package karashokleo.spell_wheel;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.*;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.spell_engine.client.input.SpellHotbar;
import net.spell_engine.client.util.SpellRender;
import net.spell_engine.internals.casting.SpellCasterClient;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.List;

public final class SpellWheelScreen extends Screen
{
    private final List<SpellHotbar.Slot> spells;
    private final Identifier selection;
    private final KeyBinding trigger;
    private final KeyBinding toggle;
    private final int accent;
    // Four scalars per slot, matching SlotData in wheel_material.fsh.
    private final float[] slotData = new float[4 * SpellWheelLayout.MAX_PAGE_SIZE];
    private final float[] liftProgress = new float[SpellWheelLayout.MAX_PAGE_SIZE];
    private final float[] slotLift = new float[SpellWheelLayout.MAX_PAGE_SIZE];
    private final SpellWheelFaceMotion faceMotion = new SpellWheelFaceMotion();
    private long lastMotionTime = -1;
    private double parallaxMouseX, parallaxMouseY;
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
        resetSlotMotion();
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

    private int currentPage()
    {
        return Math.min(page, pages() - 1);
    }

    private int first()
    {
        return currentPage() * capacity();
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

        // A centered rectangle, half the viewport on each axis, is one quarter of its area.
        updateGaze((float) (dx * 4 / width), (float) (dy * 4 / height));
        long now = Util.getMeasuringTimeMs();
        long elapsed = updateSlotMotion(now, hover, dx, dy);
        float motionPhase = Math.floorMod(now, 3400L) / 3400f;
        int pageCount = pages();
        int chosen = updateSlotData(rings, first);
        var lastRing = rings[rings.length - 1];
        int count = lastRing.first() + lastRing.count();
        faceMotion.update(count, chosen, hover, slotData, dx, dy, motionPhase, elapsed);
        float faceScale = equippedScale(rings, chosen, slotData, slotLift, motionPhase, faceMotion);
        SpellWheelMaterial.draw(context, width, height, rings, hover, dialAngle, gazeX, gazeY, accent, currentPage(), pageCount, slotData, chosen, slotLift, motionPhase, faceScale, faceMotion.transforms);

        for (int index = 0; index < count; index++)
        {
            if (index != chosen)
            {
                drawSlot(context, first, index, cx, cy, 1f + SpellWheelLayout.HOVER_LIFT_SCALE * slotLift[index], delta);
            }
        }
        if (chosen >= 0)
        {
            drawSlot(context, first, chosen, cx, cy, faceScale, delta);
        }

        if (hover >= 0)
        {
            var slot = spells.get(first + hover);
            var label = SpellWheelClient.spellName(slot);
            int y = Math.max(1, cy - (int) Math.ceil(rim) - (int) SpellWheelLayout.POINTER_MARGIN - textRenderer.fontHeight);
            SpellHud.centerLabel(context, textRenderer, label, cx, y, width - 18, SpellWheelClient.schoolColor(slot));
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

    private void resetSlotMotion()
    {
        lastMotionTime = -1;
        Arrays.fill(liftProgress, 0f);
        Arrays.fill(slotLift, 0f);
        faceMotion.reset();
    }

    private long updateSlotMotion(long now, int hover, double mouseX, double mouseY)
    {
        long elapsed = lastMotionTime < 0 ? 0 : now - lastMotionTime;
        double follow = lastMotionTime < 0 ? 1 : -Math.expm1(-elapsed / 45.0);
        parallaxMouseX += (mouseX - parallaxMouseX) * follow;
        parallaxMouseY += (mouseY - parallaxMouseY) * follow;
        lastMotionTime = now;
        for (int i = 0; i < slotLift.length; i++)
        {
            float step = i == hover ? elapsed / 150f : -elapsed / 180f;
            float t = Math.max(0f, Math.min(1f, liftProgress[i] + step));
            liftProgress[i] = t;
            slotLift[i] = t * t * (3f - 2f * t);
        }
        return elapsed;
    }

    private int updateSlotData(SpellWheelLayout.Ring[] rings, int first)
    {
        int chosen = -1;
        for (var ring : rings)
        {
            float orbit = ring.slotOrbit(ring == rings[rings.length - 1]);
            float halfSpacing = ring.count() == 1 ? 16 : orbit * (float) Math.sin(ring.step() / 2) - 1;
            for (int i = 0; i < ring.count(); i++)
            {
                int index = ring.first() + i;
                var slot = spells.get(first + index);
                int offset = 4 * index;
                double angle = ring.angle(i);
                double restX = Math.cos(angle) * orbit;
                double restY = Math.sin(angle) * orbit;
                boolean selected = slot.spell().id().equals(selection);
                double dx = parallaxMouseX - restX, dy = parallaxMouseY - restY;
                double pull = .65 * slotLift[index] / Math.max(16, Math.hypot(dx, dy));
                float height = 1.4f * slotLift[index];
                slotData[offset] = (float) (restX + dx * pull);
                slotData[offset + 1] = (float) (restY + dy * pull - height);
                slotData[offset + 2] = Math.min(15.2f, halfSpacing);
                slotData[offset + 3] = SpellWheelClient.schoolColor(slot);
                if (selected)
                {
                    chosen = index;
                }
            }
        }
        return chosen;
    }

    private static float equippedScale(SpellWheelLayout.Ring[] rings, int chosen, float[] slotData, float[] slotLift, float phase, SpellWheelFaceMotion faceMotion)
    {
        if (chosen < 0)
        {
            return 1f;
        }
        var lastRing = rings[rings.length - 1];
        var ring = chosen >= lastRing.first() ? lastRing : rings[0];
        float x = slotData[4 * chosen], y = slotData[4 * chosen + 1];
        float margin = .55f;
        float radius = (float) Math.hypot(x, y);
        float railGap = Math.min(radius - ring.innerEdge(), ring.outerEdge(ring == lastRing) - radius);
        // The face grows about the socket center. Its farthest corner is sqrt(2) half-widths away.
        float maxHalf = (railGap - margin) / (float) Math.sqrt(2);
        float projectedWidth = faceMotion.rolledWidth(chosen);
        int count = lastRing.first() + lastRing.count();
        for (int i = 0; i < count; i++)
        {
            if (i != chosen)
            {
                float separation = Math.max(Math.abs(x - slotData[4 * i]), Math.abs(y - slotData[4 * i + 1]));
                float iconHalf = 8f * (1f + SpellWheelLayout.HOVER_LIFT_SCALE * slotLift[i]) * faceMotion.rolledWidth(i);
                maxHalf = Math.min(maxHalf, (separation - iconHalf - margin) / projectedWidth);
            }
        }
        float baseScale = 1f + SpellWheelLayout.HOVER_LIFT_SCALE * slotLift[chosen];
        float targetScale = baseScale * (SpellWheelLayout.EQUIPPED_SCALE - .02f * (float) Math.cos(SpellWheelLayout.TAU * phase));
        return Math.max(baseScale, Math.min(targetScale, maxHalf / SpellWheelLayout.FACE_HALF));
    }

    private void drawSlot(DrawContext context, int first, int index, int cx, int cy, float scale, float delta)
    {
        float x = cx + slotData[4 * index], y = cy + slotData[4 * index + 1];
        SpellWheelFace.draw(context, x, y, scale, faceMotion.transforms, index, () -> drawSlotContents(context, spells.get(first + index), delta));
    }

    private void drawSlotContents(DrawContext context, SpellHotbar.Slot slot, float delta)
    {
        if (client == null || client.player == null)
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
        if (rows <= 0)
        {
            return;
        }
        context.draw();
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        var matrix = context.getMatrices().peek().getPositionMatrix();
        var buffer = Tessellator.getInstance().getBuffer();
        float top = y + 16 - rows;
        float bottom = y + 16;
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        buffer.vertex(matrix, x, top, 0).color(18, 23, 36, 170).next();
        buffer.vertex(matrix, x, bottom, 0).color(18, 23, 36, 170).next();
        buffer.vertex(matrix, x + 16, bottom, 0).color(18, 23, 36, 170).next();
        buffer.vertex(matrix, x + 16, top, 0).color(18, 23, 36, 170).next();
        BufferRenderer.drawWithGlobalProgram(buffer.end());
        RenderSystem.enableDepthTest();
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
            page = Math.floorMod(currentPage() + (amount < 0 ? 1 : -1), pages());
            resetSlotMotion();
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
        int index = SpellWheelLayout.hit(rings(), x - width / 2, y - height / 2);
        if (index >= 0 && client.isWindowFocused())
        {
            SpellWheelClient.select(client, spells.get(first() + index).spell().id());
        }
        close();
    }
}
