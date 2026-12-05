package karashokleo.spell_wheel;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix4f;

public final class SpellWheelFace
{
    public static void draw(DrawContext context, float x, float y, float scale, float[] h, int slotIndex, Runnable drawLocal)
    {
        int offset = slotIndex * 6;
        boolean tilted = h[offset] != 1f || h[offset + 1] != 0f || h[offset + 2] != 0f
            || h[offset + 3] != 1f || h[offset + 4] != 0f || h[offset + 5] != 0f;
        var matrices = context.getMatrices();
        var projection = RenderSystem.getProjectionMatrix();
        var sorting = RenderSystem.getVertexSorting();
        matrices.push();
        try
        {
            matrices.translate(x, y, 0);
            if (tilted)
            {
                context.draw();
                var faceToView = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(matrices.peek().getPositionMatrix());
                // Conjugate the GUI-plane warp into view space. Only local x/y contribute
                // to w, so all depths in a native 3-D item follow the same screen warp.
                var warp = new Matrix4f(
                    h[offset], h[offset + 2], 0, h[offset + 4],
                    h[offset + 1], h[offset + 3], 0, h[offset + 5],
                    0, 0, 1, 0,
                    0, 0, 0, 1);
                var tiltedProjection = new Matrix4f(projection).mul(faceToView).mul(warp).mul(faceToView.invertAffine());
                RenderSystem.setProjectionMatrix(tiltedProjection, sorting);
            }
            matrices.scale(scale, scale, 1);
            try
            {
                drawLocal.run();
            } finally
            {
                if (tilted) context.draw();
            }
        } finally
        {
            if (tilted) RenderSystem.setProjectionMatrix(projection, sorting);
            matrices.pop();
        }
    }
}
