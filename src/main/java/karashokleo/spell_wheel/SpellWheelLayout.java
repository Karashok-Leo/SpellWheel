package karashokleo.spell_wheel;

public final class SpellWheelLayout
{
    public static final double TAU = Math.PI * 2.0;
    public static final double TOP = -Math.PI / 2.0;
    public static final float DEAD = 22;
    public static final int MAX_SECTORS = 12;
    public static final int MAX_PAGE_SIZE = 20;
    public static final float HUB_RAIL_HALF = .76f;
    public static final float SEAM_RAIL_HALF = .5f;
    public static final float INLAY_INSET = 5.6f;
    public static final float INLAY_HALF = 1.12f;
    public static final float POINTER_MARGIN = 21f;
    public static final float LABEL_MARGIN = 31f;
    public static final float FACE_HALF = 9.4f;
    public static final float HOVER_LIFT_SCALE = .06f;
    public static final float EQUIPPED_SCALE = 1.15f;

    public record Ring(int first, int count, float inner, float outer)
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
            return inner + (first == 0 ? HUB_RAIL_HALF : SEAM_RAIL_HALF);
        }

        public float outerEdge(boolean outermost)
        {
            return outer - (outermost ? INLAY_INSET + INLAY_HALF : SEAM_RAIL_HALF);
        }

        public float slotOrbit(boolean outermost)
        {
            return (innerEdge() + outerEdge(outermost)) / 2f;
        }
    }

    public static int capacity(int width, int height)
    {
        float outer = availableRadius(width, height);
        if (outer >= 105)
        {
            return MAX_PAGE_SIZE;
        }
        return outer >= 67 ? MAX_SECTORS : 8;
    }

    public static Ring[] rings(int count, int width, int height)
    {
        float max = availableRadius(width, height);
        if (count <= MAX_SECTORS)
        {
            float outer = Math.min(max, count > 8 ? 76 : 64);
            return new Ring[]{new Ring(0, count, Math.min(DEAD, outer * .45f), outer)};
        }
        return new Ring[]{new Ring(0, 8, DEAD, 62), new Ring(8, count - 8, 62, Math.min(max, 111))};
    }

    public static int hit(Ring[] rings, double x, double y)
    {
        double radius = Math.hypot(x, y);
        if (rings.length == 0 || radius < rings[0].inner())
        {
            return -1;
        }
        for (int i = 0; i < rings.length; i++)
        {
            var ring = rings[i];
            if (radius < ring.outer() || i == rings.length - 1)
            {
                double relative = (Math.atan2(y, x) - TOP + ring.step() / 2.0 + TAU) % TAU;
                // A value just below TAU can round up to count when divided by the sector angle.
                int sector = Math.min((int) (relative / ring.step()), ring.count() - 1);
                return ring.first() + sector;
            }
        }
        return -1;
    }

    private static float availableRadius(int width, int height)
    {
        return Math.max(34, Math.min(width / 2f - POINTER_MARGIN, height / 2f - LABEL_MARGIN));
    }
}
