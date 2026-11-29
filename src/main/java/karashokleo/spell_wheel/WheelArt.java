package karashokleo.spell_wheel;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.*;
import org.joml.Matrix4f;

public final class WheelArt
{
    public static final int TOP_SHADE = 0x5C171021;
    public static final int BOTTOM_SHADE = 0x9A10091A;

    private final int cx, cy;
    private final float feather;
    private final BufferBuilder buffer;
    private final Matrix4f matrix;

    public WheelArt(DrawContext context, int cx, int cy, float pixel)
    {
        this.cx = cx;
        this.cy = cy;
        // Coverage extends half a framebuffer pixel to either side of an edge,
        // independent of Minecraft's integer GUI scale.
        this.feather = pixel * .55f;
        context.draw();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.disableCull();
        buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        matrix = context.getMatrices().peek().getPositionMatrix();
    }

    public void base(float hub, float rim, int accent, double angle)
    {
        ring(rim + 3, rim + 10, mix(0x7109000F, accent, .20f), transparent(0x09000F));
        ring(0, rim + 2, mix(0xF02D2137, accent, .26f), mix(0xEB201323, accent, .18f));
        ring(rim - 1, rim + 1.9f, mix(0xFF67443F, accent, .43f), mix(0xFFCEA775, accent, .48f));
        ring(rim + 3, rim + 3.7f, mix(0xDDC69A64, accent, .52f));
        ring(hub - 1.5f, hub, mix(0xFFDAB178, accent, .60f));
        ring(hub - 3, hub - 2.5f, mix(0xBD93654C, accent, .50f));

        for (int i = 0; i < 24; i++)
        {
            double a = angle + i * WheelLayout.TAU / 24;
            boolean major = i % 3 == 0;
            int c = mix(i == 0 ? 0xFFFBEFD7 : major ? 0xFFEBD1A3 : 0xC7AF7D55, accent, .54f);
            radialJewel(rim + 3.5f, a, i == 0 ? 2.9f : major ? 2.2f : 1.05f,
                i == 0 ? 4.5f : major ? 3.1f : 1.35f, c);
        }
    }

    public void slice(WheelLayout.Ring ring, double a, int school, boolean hot, boolean chosen)
    {
        double half = ring.step() * .5;
        double gap = Math.min(.037, half * .15);
        double from = a - half + gap;
        double to = a + half - gap;
        float in = ring.inner() + 2;
        float out = ring.outer() - 2;

        int inside = mix(0xFF302037, school, hot ? chosen ? .43f : .33f : chosen ? .27f : .12f);
        int outside = mix(0xFF422B40, school, hot ? chosen ? .56f : .45f : chosen ? .38f : .18f);
        if (chosen)
        {
            float outline = 1.9f;
            arc(in, out, from, to, mix(0xFFFFE7BD, school, .66f));
            arc(in + 2.7f, out - outline, from, to, inside, outside, outline);
        } else
        {
            arc(in, out, from, to, inside, outside);
            arc(in, in + .65f, from, to, mix(0xFF735446, school, hot ? .65f : .30f));
            arc(out - 1.1f, out, from, to, mix(0xFF98714D, school, hot ? .85f : .40f));
        }
        radialJewel(out - 5, a, 1.65f, 2.2f, mix(0xFFFAEBD5, school, hot ? .64f : .49f));
    }

    public void plate(int x, int y, float halfSpacing, int school, boolean hot, boolean chosen)
    {
        int edge = mix(hot ? 0xFFEBD6A7 : 0xFFA67958, school, .48f);
        float r = Math.min(15.2f, halfSpacing);
        jewel(x + 8, y + 8, r, r, 0, edge);
        jewel(x + 8, y + 8, r - 1.2f, r - 1.2f, 0, mix(0xFF261A29, school, .12f));
        // Square socket is always upright and leaves the 16px icon pixel-perfect.
        int frame = chosen ? mix(0xFFF9E3BC, school, .25f) : edge;
        rectangle(x - 1, y - 1, x + 17, y + 17, frame);
        rectangle(x, y, x + 16, y + 16, 0xFF1A1320);
    }

    public void center(int accent, float gazeX, float gazeY)
    {
        jewel(cx, cy, 8.5f, 11.4f, 0, mix(0xFFD8AE75, accent, .53f));
        jewel(cx, cy, 6.8f, 9.8f, 0, mix(0xFF1A0E21, accent, .15f));
        float x = cx + gazeX * 2.1f;
        float y = cy + gazeY * 3.7f;
        jewel(x, y, 1.7f, 2.35f, 0, mix(0xFFF7D9A6, accent, .73f));
        jewel(x, y - .65f, .55f, .78f, 0, 0xFFF9EDD3);
    }

    private void rectangle(float left, float top, float right, float bottom, int color)
    {
        point(left, top, color);
        point(right, top, color);
        point(right, bottom, color);
        point(left, top, color);
        point(right, bottom, color);
        point(left, bottom, color);
    }

    private void radialJewel(float radius, double a, float tangential, float radial, int color)
    {
        jewel(cx + radius * (float) Math.cos(a), cy + radius * (float) Math.sin(a),
            tangential, radial, a - WheelLayout.TOP, color);
    }

    public void finish()
    {
        BufferRenderer.drawWithGlobalProgram(buffer.end());
        RenderSystem.enableCull();
    }

    private void ring(float inner, float outer, int c)
    {
        ring(inner, outer, c, c);
    }

    private void ring(float inner, float outer, int a, int b)
    {
        arc(inner, outer, 0, WheelLayout.TAU, a, b);
    }

    private void arc(float inner, float outer, double from, double to, int c)
    {
        arc(inner, outer, from, to, c, c);
    }

    private void arc(float inner, float outer, double from, double to, int a, int b)
    {
        arc(inner, outer, from, to, a, b, 0);
    }

    private void arc(float inner, float outer, double from, double to, int a, int b, float sideInset)
    {
        boolean caps = to - from < WheelLayout.TAU - 1e-4;
        // Keep chord error below roughly 0.1 physical pixel on the longest ring.
        int segments = Math.max(2, (int) Math.ceil((to - from) * Math.sqrt(outer / feather)));
        if (inner == 0)
        {
            strip(0, outer - feather, a, b, from, to, segments, false, 0);
            strip(outer - feather, outer + feather, b, transparent(b), from, to, segments, false, 0);
            return;
        }
        if (outer - inner < 2 * feather)
        {
            // A subpixel line still contributes coverage; it does not disappear or grow into a hard line.
            float middle = (inner + outer) * .5f;
            int peak = opacity(lerp(a, b, .5f), (outer - inner) / (2 * feather));
            strip(inner - feather, middle, transparent(a), peak, from, to, segments, caps, sideInset);
            strip(middle, outer + feather, peak, transparent(b), from, to, segments, caps, sideInset);
            return;
        }
        strip(inner - feather, inner + feather, transparent(a), a, from, to, segments, caps, sideInset);
        strip(inner + feather, outer - feather, a, b, from, to, segments, caps, sideInset);
        strip(outer - feather, outer + feather, b, transparent(b), from, to, segments, caps, sideInset);
    }

    private void strip(float r0, float r1, int c0, int c1, double from, double to, int n, boolean caps,
                       float sideInset)
    {
        double width = to - from;
        // Convert a constant-width border into a separate angular inset at each radius.
        double inset0 = sideInset == 0 ? 0 : Math.min(width * .4, Math.asin(sideInset / r0));
        double inset1 = sideInset == 0 ? 0 : Math.min(width * .4, Math.asin(sideInset / r1));
        double f0 = caps ? Math.min((width - 2 * inset0) * .45, feather / r0) : 0;
        double f1 = caps ? Math.min((width - 2 * inset1) * .45, feather / r1) : 0;
        double start0 = from + inset0, start1 = from + inset1;
        double end0 = to - inset0, end1 = to - inset1;
        double a0 = start0 + f0, a1 = start1 + f1;
        double step0 = (end0 - start0 - 2 * f0) / n, step1 = (end1 - start1 - 2 * f1) / n;
        for (int i = 0; i < n; i++)
        {
            double b0 = a0 + step0, b1 = a1 + step1;
            polarQuad(r0, r1, a0, a1, b0, b1, c0, c1, c0, c1);
            a0 = b0;
            a1 = b1;
        }
        if (caps)
        {
            polarQuad(r0, r1, start0 - f0, start1 - f1, start0 + f0, start1 + f1,
                transparent(c0), transparent(c1), c0, c1);
            polarQuad(r0, r1, end0 - f0, end1 - f1, end0 + f0, end1 + f1,
                c0, c1, transparent(c0), transparent(c1));
        }
    }

    private void polarQuad(float r0, float r1, double a0, double a1, double b0, double b1,
                           int ca0, int ca1, int cb0, int cb1)
    {
        polar(r0, a0, ca0);
        polar(r1, a1, ca1);
        polar(r1, b1, cb1);
        polar(r0, a0, ca0);
        polar(r1, b1, cb1);
        polar(r0, b0, cb0);
    }

    private void jewel(float x, float y, float w, float h, double angle, int color)
    {
        float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
        float d = (float) Math.hypot(w, h);
        float soft = Math.min(feather, .4f * w * h / d);
        float dx = soft * d / h, dy = soft * d / w;
        int clear = transparent(color);
        for (int i = 0; i < 4; i++)
        {
            int next = (i + 1) % 4;
            point(x, y, color);
            diamondPoint(x, y, w - dx, h - dy, i, cos, sin, color);
            diamondPoint(x, y, w - dx, h - dy, next, cos, sin, color);
            diamondPoint(x, y, w - dx, h - dy, i, cos, sin, color);
            diamondPoint(x, y, w + dx, h + dy, i, cos, sin, clear);
            diamondPoint(x, y, w + dx, h + dy, next, cos, sin, clear);
            diamondPoint(x, y, w - dx, h - dy, i, cos, sin, color);
            diamondPoint(x, y, w + dx, h + dy, next, cos, sin, clear);
            diamondPoint(x, y, w - dx, h - dy, next, cos, sin, color);
        }
    }

    private void diamondPoint(float x, float y, float w, float h, int vertex, float cos, float sin, int color)
    {
        float dx = vertex == 1 ? w : vertex == 3 ? -w : 0;
        float dy = vertex == 0 ? -h : vertex == 2 ? h : 0;
        point(x + dx * cos - dy * sin, y + dx * sin + dy * cos, color);
    }

    private void polar(float radius, double a, int color)
    {
        point(cx + radius * (float) Math.cos(a), cy + radius * (float) Math.sin(a), color);
    }

    private void point(float x, float y, int color)
    {
        buffer.vertex(matrix, x, y, 0).color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24).next();
    }

    private static int ink(int rgb, int alpha)
    {
        return alpha << 24 | rgb & 0xFFFFFF;
    }

    private static int transparent(int color)
    {
        return color & 0xFFFFFF;
    }

    private static int opacity(int color, float coverage)
    {
        return ink(color, Math.round((color >>> 24) * coverage));
    }

    private static int mix(int base, int accent, float weight)
    {
        return ink(lerp(base, accent, weight), base >>> 24);
    }

    private static int lerp(int a, int b, float weight)
    {
        int out = 0;
        for (int shift = 0; shift <= 24; shift += 8)
        {
            int x = a >>> shift & 255, y = b >>> shift & 255;
            out |= Math.round(x + (y - x) * weight) << shift;
        }
        return out;
    }
}
