package karashokleo.spell_wheel;

import java.util.Arrays;

public final class SpellWheelPagination
{
    private static final int MAX_VISIBLE = 7;
    public static final int TURN_DURATION_MS = 200;
    public final float[] lifts = new float[MAX_VISIBLE];
    public float windowStart;

    private final float[] startLifts = new float[MAX_VISIBLE];
    private int startFirst, page, pageCount;
    private float startWindow;
    private long turnTime = -1;

    public void reset(int page, int count)
    {
        this.page = page;
        pageCount = count;
        windowStart = targetWindow();
        Arrays.fill(lifts, 0f);
        if (page >= 0 && page < count)
        {
            lifts[page - (int) windowStart] = 1f;
        }
        turnTime = -1;
    }

    public void turnTo(int next, int count, long now)
    {
        if (count != pageCount)
        {
            reset(next, count);
            return;
        }
        if (page == next)
        {
            return;
        }
        update(now);
        System.arraycopy(lifts, 0, startLifts, 0, MAX_VISIBLE);
        boolean wrapped = Math.abs(next - page) > 1;
        page = next;
        if (wrapped)
        {
            windowStart = targetWindow();
        }
        startFirst = Math.round(windowStart);
        startWindow = windowStart;
        turnTime = now;
    }

    public void update(long now)
    {
        if (turnTime < 0)
        {
            return;
        }
        float t = Math.min(1f, Math.max(0f, (now - turnTime) / (float) TURN_DURATION_MS));
        t *= t * (3f - 2f * t);
        windowStart = startWindow + (targetWindow() - startWindow) * t;
        int first = Math.round(windowStart);
        for (int i = 0; i < MAX_VISIBLE; i++)
        {
            int source = first + i - startFirst;
            float from = source >= 0 && source < MAX_VISIBLE ? startLifts[source] : 0f;
            float to = first + i == page ? 1f : 0f;
            lifts[i] = from + (to - from) * t;
        }
        if (t >= 1f)
        {
            turnTime = -1;
        }
    }

    private int targetWindow()
    {
        return Math.max(0, Math.min(page - MAX_VISIBLE / 2, pageCount - MAX_VISIBLE));
    }
}
