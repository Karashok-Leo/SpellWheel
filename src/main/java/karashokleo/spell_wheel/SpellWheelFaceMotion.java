package karashokleo.spell_wheel;

import java.util.Arrays;

public final class SpellWheelFaceMotion
{
    private static final double MAX_TILT = Math.toRadians(20);
    private static final double MAX_ROLL = Math.toRadians(5);
    private static final float FOCAL_LENGTH = 37.75f;
    private final float[] tiltX = new float[SpellWheelLayout.MAX_PAGE_SIZE];
    private final float[] tiltY = new float[SpellWheelLayout.MAX_PAGE_SIZE];
    private final float[] rollAngles = new float[SpellWheelLayout.MAX_PAGE_SIZE];
    // For scaled face coordinates q, the socket-relative screen point is (A B; C D) q / (1 + (U V) q).
    public final float[] transforms = new float[6 * SpellWheelLayout.MAX_PAGE_SIZE];

    public void reset()
    {
        Arrays.fill(tiltX, 0f);
        Arrays.fill(tiltY, 0f);
        Arrays.fill(rollAngles, 0f);
    }

    public float rolledWidth(int index)
    {
        double angle = rollAngles[index];
        return (float) (Math.abs(Math.cos(angle)) + Math.abs(Math.sin(angle)));
    }

    public void update(int count, int chosen, int hover, float[] slotData, double mouseX, double mouseY, float phase, long elapsed)
    {
        float response = (float) -Math.expm1(-elapsed / 73.0);
        float swing = (float) (MAX_ROLL * Math.sin(SpellWheelLayout.TAU * phase));
        for (int i = 0; i < count; i++)
        {
            float targetX = 0f, targetY = 0f;
            boolean onFace = false;
            if (i == hover)
            {
                // Use the resting face bounds so the card cannot tilt itself out from under the cursor.
                float half = 9.4f * (i == chosen ? 1.15f : 1f);
                double x = (mouseX - slotData[4 * i]) / half;
                double y = (mouseY - slotData[4 * i + 1]) / half;
                if (Math.max(Math.abs(x), Math.abs(y)) <= 1)
                {
                    onFace = true;
                    double length = Math.max(1, Math.hypot(x, y));
                    targetX = (float) (x / length);
                    targetY = (float) (y / length);
                }
            }
            // A direct hover takes control even at the exact center, where both tilt targets are zero.
            boolean sway = (i == chosen || i == hover) && !onFace;
            rollAngles[i] = follow(rollAngles[i], sway ? swing : 0f, response);
            tiltX[i] = follow(tiltX[i], targetX, response);
            tiltY[i] = follow(tiltY[i], targetY, response);
            setTransform(i * 6, MAX_TILT * tiltX[i], -MAX_TILT * tiltY[i], rollAngles[i]);
        }
    }

    private static float follow(float current, float target, float amount)
    {
        float value = current + (target - current) * amount;
        return Math.abs(value - target) < .0001f ? target : value;
    }

    private void setTransform(int at, double yaw, double pitch, double roll)
    {
        double cy = Math.cos(yaw), sy = Math.sin(yaw);
        double cp = Math.cos(pitch), sp = Math.sin(pitch);
        double cr = Math.cos(roll), sr = Math.sin(roll);
        // Rotate the face in its own plane first, then tilt it toward the cursor and project.
        transforms[at] = (float) (cy * cr);
        transforms[at + 1] = (float) (-cy * sr);
        transforms[at + 2] = (float) (sp * sy * cr + cp * sr);
        transforms[at + 3] = (float) (cp * cr - sp * sy * sr);
        transforms[at + 4] = (float) ((cp * sy * cr - sp * sr) / FOCAL_LENGTH);
        transforms[at + 5] = (float) ((-cp * sy * sr - sp * cr) / FOCAL_LENGTH);
    }
}
