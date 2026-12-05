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

public final class SpellWheelCooldown
{
    private static ShaderProgram program;

    public static void register()
    {
        CoreShaderRegistrationCallback.EVENT.register(context -> context.register(new Identifier("spell_wheel", "wheel_cooldown"), VertexFormats.POSITION_TEXTURE, loaded -> program = loaded));
    }

    public static void draw(DrawContext context, float fraction, int x, int y)
    {
        if (fraction <= 0)
        {
            return;
        }
        // Item icons can write depth and use buffered rendering. Composite over the completed icon.
        context.draw();
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(() -> program);
        program.getUniformOrDefault("Cooldown").set(fraction);
        var matrix = context.getMatrices().peek().getPositionMatrix();
        var buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE);
        buffer.vertex(matrix, x, y, 0).texture(0, 0).next();
        buffer.vertex(matrix, x, y + 16, 0).texture(0, 16).next();
        buffer.vertex(matrix, x + 16, y + 16, 0).texture(16, 16).next();
        buffer.vertex(matrix, x + 16, y, 0).texture(16, 0).next();
        BufferRenderer.drawWithGlobalProgram(buffer.end());
        RenderSystem.enableDepthTest();
    }
}
