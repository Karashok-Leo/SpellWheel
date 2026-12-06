package karashokleo.spell_wheel;

public final class SpellWheelTransition
{
    public static final int OPEN_MS = 225;
    public static final int CLOSE_MS = 150;
    private long openedAt;
    private long closedAt = -1;
    private float initialReveal;
    private float initialClose;

    public void open(long now)
    {
        if (closedAt >= 0 && !finished(now))
        {
            initialReveal = revealMs(now);
            initialClose = closeMs(now);
        } else
        {
            initialReveal = initialClose = 0;
        }
        openedAt = now;
        closedAt = -1;
    }

    public void close(long now)
    {
        if (closedAt < 0)
        {
            initialClose = closeMs(now);
            closedAt = now;
        }
    }

    public boolean finished(long now)
    {
        return closedAt >= 0 && closeMs(now) >= CLOSE_MS;
    }

    public float revealMs(long now)
    {
        return Math.min(OPEN_MS, initialReveal + ((closedAt >= 0 ? closedAt : now) - openedAt));
    }

    public float closeMs(long now)
    {
        return closedAt < 0 ? Math.max(0, initialClose - (now - openedAt)) : Math.min(CLOSE_MS, initialClose + (now - closedAt));
    }

    public static float ease(float start, float end, float time)
    {
        float t = Math.max(0f, Math.min(1f, (time - start) / (end - start)));
        return t * t * (3f - 2f * t);
    }

    public static float cardVisibility(float revealMs, float closeMs)
    {
        return ease(54, 180, revealMs) * (1f - ease(0, 90, closeMs));
    }
}
