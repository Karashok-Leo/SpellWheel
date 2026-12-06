package karashokleo.spell_wheel;

import net.minecraft.util.Identifier;
import net.spell_engine.client.input.SpellHotbar;

import java.util.List;

public final class SpellWheelPage
{
    private static final float TURN_ANGLE = (float) Math.toRadians(5);
    public final int index;
    public final List<SpellHotbar.Slot> spells;
    public final SpellWheelLayout.Ring ring;
    public final int chosen;
    public final float[] slotData = new float[4 * SpellWheelLayout.MAX_PAGE_SIZE];
    public final float[] slotLift = new float[SpellWheelLayout.MAX_PAGE_SIZE];
    private final float[] liftProgress = new float[SpellWheelLayout.MAX_PAGE_SIZE];
    public final SpellWheelFaceMotion faceMotion = new SpellWheelFaceMotion();
    public float equippedScale = 1f;
    public float angle, opacity;
    private float startAngle, startOpacity;

    public SpellWheelPage(int index, List<SpellHotbar.Slot> spells, Identifier selection, int width, int height)
    {
        this.index = index;
        this.spells = spells;
        ring = SpellWheelLayout.ring(spells.size(), width, height);
        int selected = -1;
        for (int i = 0; i < spells.size(); i++)
        {
            var slot = spells.get(i);
            if (slot.spell().id().equals(selection))
            {
                selected = i;
            }
            slotData[4 * i + 3] = SpellWheelClient.schoolColor(slot);
        }
        chosen = selected;
    }

    public void startTurn()
    {
        startAngle = angle;
        startOpacity = opacity;
    }

    public void sampleTurn(float elapsed, int direction, boolean incoming)
    {
        float end = direction * TURN_ANGLE;
        if (incoming)
        {
            angle = startAngle * (1f - SpellWheelTransition.ease(56, SpellWheelPagination.TURN_DURATION_MS, elapsed));
            opacity = startOpacity + (1f - startOpacity) * SpellWheelTransition.ease(44, 190, elapsed);
        } else
        {
            angle = startAngle + (end - startAngle) * SpellWheelTransition.ease(0, 144, elapsed);
            opacity = startOpacity * (1f - SpellWheelTransition.ease(10, 156, elapsed));
        }
    }

    public void enterFrom(int direction)
    {
        angle = -direction * TURN_ANGLE;
    }

    public void update(double parallaxX, double parallaxY, int hover, double mouseX, double mouseY, float phase, long elapsed)
    {
        float orbit = ring.slotOrbit();
        float halfSpacing = ring.count() == 1 ? 16 : orbit * (float) Math.sin(ring.step() / 2) - 1;
        for (int i = 0; i < ring.count(); i++)
        {
            float step = i == hover ? elapsed / 150f : -elapsed / 180f;
            float t = Math.max(0f, Math.min(1f, liftProgress[i] + step));
            liftProgress[i] = t;
            slotLift[i] = t * t * (3f - 2f * t);
            int offset = 4 * i;
            double a = ring.angle(i);
            double restX = Math.cos(a) * orbit, restY = Math.sin(a) * orbit;
            double dx = parallaxX - restX, dy = parallaxY - restY;
            double pull = .65 * slotLift[i] / Math.max(16, Math.hypot(dx, dy));
            slotData[offset] = (float) (restX + dx * pull);
            slotData[offset + 1] = (float) (restY + dy * pull - 1.4f * slotLift[i]);
            slotData[offset + 2] = Math.min(15.2f, halfSpacing);
        }
        faceMotion.update(ring.count(), chosen, hover, slotData, mouseX, mouseY, phase, elapsed);
        equippedScale = equippedScale(ring, chosen, slotData, slotLift, phase, faceMotion);
    }

    private static float equippedScale(SpellWheelLayout.Ring ring, int chosen, float[] slotData, float[] slotLift, float phase, SpellWheelFaceMotion faceMotion)
    {
        if (chosen < 0)
        {
            return 1f;
        }
        float x = slotData[4 * chosen], y = slotData[4 * chosen + 1];
        float margin = .55f;
        float radius = (float) Math.hypot(x, y);
        float railGap = Math.min(radius - ring.innerEdge(), ring.outerEdge() - radius);
        float maxHalf = (railGap - margin) / (float) Math.sqrt(2);
        float projectedWidth = faceMotion.rolledWidth(chosen);
        int count = ring.count();
        for (int i = 0; i < count; i++)
        {
            if (i != chosen)
            {
                float separation = Math.max(Math.abs(x - slotData[4 * i]), Math.abs(y - slotData[4 * i + 1]));
                float iconHalf = SpellWheelLayout.ICON_HALF * (1f + SpellWheelLayout.HOVER_LIFT_SCALE * slotLift[i]) * faceMotion.rolledWidth(i);
                maxHalf = Math.min(maxHalf, (separation - iconHalf - margin) / projectedWidth);
            }
        }
        float baseScale = 1f + SpellWheelLayout.HOVER_LIFT_SCALE * slotLift[chosen];
        float targetScale = baseScale * (SpellWheelLayout.EQUIPPED_SCALE - .02f * (float) Math.cos(SpellWheelLayout.TAU * phase));
        return Math.max(baseScale, Math.min(targetScale, maxHalf / SpellWheelLayout.FACE_HALF));
    }
}
