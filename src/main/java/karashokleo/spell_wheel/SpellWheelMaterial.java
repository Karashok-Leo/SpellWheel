package karashokleo.spell_wheel;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

public final class SpellWheelMaterial
{
    private static ShaderProgram program;

    public static void register()
    {
        CoreShaderRegistrationCallback.EVENT.register(context -> context.register(new Identifier("spell_wheel", "wheel_material"), VertexFormats.POSITION_TEXTURE, loaded -> program = loaded));
    }

    public static void draw(DrawContext context, int width, int height, SpellWheelLayout.Ring[] rings, int hover, double dialAngle, float gazeX, float gazeY, int accent, int page, int pageCount, float[] slotData, int chosen, float[] slotLift, float motionPhase, float equippedScale, float[] faceTransforms)
    {
        var pagination = new SpellWheelPagination();
        pagination.reset(page, pageCount);
        draw(context, width, height, rings, hover, dialAngle, gazeX, gazeY, accent, page, pageCount, pagination, slotData, chosen, slotLift, motionPhase, equippedScale, faceTransforms);
    }

    public static void draw(DrawContext context, int width, int height, SpellWheelLayout.Ring[] rings, int hover, double dialAngle, float gazeX, float gazeY, int accent, int page, int pageCount, SpellWheelPagination pagination, float[] slotData, int chosen, float[] slotLift, float motionPhase, float equippedScale, float[] faceTransforms)
    {
        context.draw();
        program.getUniformOrDefault("Viewport").set((float) width, (float) height);
        program.getUniformOrDefault("PageInfo").set((float) page, (float) pageCount);
        program.getUniformOrDefault("PageWindow").set(pagination.windowStart);
        program.getUniformOrDefault("PageLift").set(pagination.lifts);
        program.getUniformOrDefault("SlotData").set(slotData);
        program.getUniformOrDefault("SlotLift").set(slotLift);
        program.getUniformOrDefault("MotionPhase").set(motionPhase);
        program.getUniformOrDefault("EquippedScale").set(equippedScale);
        program.getUniformOrDefault("FaceTransform").set(faceTransforms);
        program.getUniformOrDefault("SlotSelection").set((float) hover, (float) chosen);
        float rim = rings[rings.length - 1].outer();
        program.getUniformOrDefault("WheelRadii").set(rings[0].inner(), rings.length > 1 ? rings[1].inner() : -1f, rim);
        program.getUniformOrDefault("RingCounts").set((float) rings[0].count(), rings.length > 1 ? rings[1].count() : 0f);
        program.getUniformOrDefault("Dial").set((float) Math.cos(dialAngle), (float) Math.sin(dialAngle), gazeX, gazeY);
        program.getUniformOrDefault("AccentColor").set(((accent >> 16) & 255) / 255f, ((accent >> 8) & 255) / 255f, (accent & 255) / 255f);
        program.getUniformOrDefault("RailMetrics").set(
            SpellWheelLayout.HUB_RAIL_HALF,
            SpellWheelLayout.SEAM_RAIL_HALF,
            SpellWheelLayout.INLAY_INSET,
            SpellWheelLayout.INLAY_HALF
        );
        program.getUniformOrDefault("SlotMetrics").set(
            SpellWheelLayout.FACE_HALF,
            SpellWheelLayout.HOVER_LIFT_SCALE,
            SpellWheelLayout.POINTER_MARGIN,
            SpellWheelLayout.ICON_HALF
        );
        var sector = program.getUniformOrDefault("HoverSector");
        sector.set(0f, 0f, 0f, 0f);
        for (var ring : rings)
        {
            int index = hover - ring.first();
            if (index >= 0 && index < ring.count())
            {
                sector.set(ring.inner(), ring.outer(), (float) ring.angle(index), (float) (ring.step() * .5));
                break;
            }
        }

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(() -> program);
        var matrix = context.getMatrices().peek().getPositionMatrix();
        var buffer = Tessellator.getInstance().getBuffer();
        int cx = width / 2, cy = height / 2;
        // UV0 carries the offset from the wheel center in GUI units.
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE);
        buffer.vertex(matrix, 0, 0, 0).texture(-cx, -cy).next();
        buffer.vertex(matrix, 0, height, 0).texture(-cx, height - cy).next();
        buffer.vertex(matrix, width, height, 0).texture(width - cx, height - cy).next();
        buffer.vertex(matrix, width, 0, 0).texture(width - cx, -cy).next();
        BufferRenderer.drawWithGlobalProgram(buffer.end());
    }
}
