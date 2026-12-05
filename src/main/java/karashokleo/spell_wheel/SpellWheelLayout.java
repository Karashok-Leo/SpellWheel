package karashokleo.spell_wheel;

public final class SpellWheelLayout
{
    public static final double TAU = Math.PI * 2.0;
    public static final double TOP = -Math.PI / 2.0;
    public static final float DEAD = 22;
    public static final int MAX_PAGE_SIZE = 8;
    public static final float HUB_RAIL_HALF = .76f;
    public static final float INLAY_INSET = 5.6f;
    public static final float INLAY_HALF = 1.12f;
    public static final float POINTER_MARGIN = 21f;
    public static final float LABEL_MARGIN = 31f;
    public static final float FACE_HALF = 9.4f;
    public static final float ICON_HALF = 8f;
    public static final float HOVER_LIFT_SCALE = .06f;
    public static final float EQUIPPED_SCALE = 1.15f;

    public record Ring(int count, float inner, float outer)
    {
        public double step()
        {
            return TAU / count;
        }

        public double angle(int index)
        {
            return TOP + index * step();
        }

        public float innerEdge()
        {
            return inner + HUB_RAIL_HALF;
        }

        public float outerEdge()
        {
            return outer - (INLAY_INSET + INLAY_HALF);
        }

        public float slotOrbit()
        {
            return (innerEdge() + outerEdge()) / 2f;
        }
    }

    public static Ring ring(int count, int width, int height)
    {
        float outer = Math.min(availableRadius(width, height), 64);
        return new Ring(count, Math.min(DEAD, outer * .45f), outer);
    }

    public static int hit(Ring ring, double x, double y)
    {
        double radius = Math.hypot(x, y);
        if (ring.count() == 0 || radius < ring.inner())
        {
            return -1;
        }
        double relative = (Math.atan2(y, x) - TOP + ring.step() / 2.0 + TAU) % TAU;
        return Math.min((int) (relative / ring.step()), ring.count() - 1);
    }

    private static float availableRadius(int width, int height)
    {
        return Math.max(34, Math.min(width / 2f - POINTER_MARGIN, height / 2f - LABEL_MARGIN));
    }
}
