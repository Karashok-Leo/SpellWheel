package karashokleo.spell_wheel;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

import static org.lwjgl.opengl.GL32C.*;

public final class SpellWheelFade
{
    private static ShaderProgram composite;
    private static int sampler, origin;
    private static int colorBuffer, colorTexture, depthBuffer, depthStorage, vertexArray;
    private static int width, height, colorFormat, depthFormat, samples;

    private SpellWheelFade()
    {
    }

    public static void register()
    {
        CoreShaderRegistrationCallback.EVENT.register(registry -> registry.register(
            new Identifier("spell_wheel", "wheel_fade"), VertexFormats.POSITION, program ->
            {
                composite = program;
                sampler = glGetUniformLocation(program.getGlRef(), "Previous");
                origin = glGetUniformLocation(program.getGlRef(), "Origin");
            }));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> release());
    }

    public static void draw(DrawContext context, float alpha, Runnable draw)
    {
        if (!(alpha > 0))
        {
            return;
        }
        if (alpha >= 1 || composite == null)
        {
            draw.run();
            return;
        }

        flush(context);
        int target = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        int reader = glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        int[] viewport = new int[4];
        glGetIntegerv(GL_VIEWPORT, viewport);
        int x = viewport[0], y = viewport[1], w = viewport[2], h = viewport[3];
        if (w <= 0 || h <= 0)
        {
            return;
        }

        int colorAttachment = target == 0 ? GL_BACK_LEFT : glGetInteger(GL_DRAW_BUFFER0);
        int depthAttachment = target == 0 ? GL_DEPTH : GL_DEPTH_ATTACHMENT;
        int storage = colorStorage(colorAttachment);
        int depth = depthStorage(depthAttachment);
        int sampleCount = glGetInteger(GL_SAMPLES);
        boolean scissor = glIsEnabled(GL_SCISSOR_TEST);
        try
        {
            if (scissor)
            {
                glDisable(GL_SCISSOR_TEST);
            }
            ensureSize(w, h, storage, depth, sampleCount);
            glBindFramebuffer(GL_READ_FRAMEBUFFER, target);
            int originalReadBuffer = glGetInteger(GL_READ_BUFFER);
            glReadBuffer(colorAttachment);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, colorBuffer);
            glBlitFramebuffer(x, y, x + w, y + h, 0, 0, w, h, GL_COLOR_BUFFER_BIT, GL_NEAREST);
            glReadBuffer(originalReadBuffer);
            if (depth != 0)
            {
                glBindFramebuffer(GL_DRAW_FRAMEBUFFER, depthBuffer);
                glBlitFramebuffer(x, y, x + w, y + h, 0, 0, w, h, GL_DEPTH_BUFFER_BIT, GL_NEAREST);
            }
            glBindFramebuffer(GL_READ_FRAMEBUFFER, reader);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, target);
            if (scissor)
            {
                glEnable(GL_SCISSOR_TEST);
            }

            draw.run();
            flush(context);

            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, target);
            RenderSystem.viewport(x, y, w, h);
            if (scissor)
            {
                glDisable(GL_SCISSOR_TEST);
            }
            if (depth != 0)
            {
                glBindFramebuffer(GL_READ_FRAMEBUFFER, depthBuffer);
                glBlitFramebuffer(0, 0, w, h, x, y, x + w, y + h, GL_DEPTH_BUFFER_BIT, GL_NEAREST);
            }
            composite(x, y, alpha);
        } finally
        {
            if (scissor)
            {
                glEnable(GL_SCISSOR_TEST);
            }
            glBindFramebuffer(GL_READ_FRAMEBUFFER, reader);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, target);
        }
    }

    private static void flush(DrawContext context)
    {
        boolean depth = glIsEnabled(GL_DEPTH_TEST);
        context.draw();
        if (!depth)
        {
            RenderSystem.disableDepthTest();
        }
    }

    private static int colorStorage(int attachment)
    {
        if (glIsEnabled(GL_FRAMEBUFFER_SRGB) && glGetFramebufferAttachmentParameteri(GL_DRAW_FRAMEBUFFER, attachment, GL_FRAMEBUFFER_ATTACHMENT_COLOR_ENCODING) == GL_SRGB)
        {
            return GL_SRGB8_ALPHA8;
        }
        int type = glGetFramebufferAttachmentParameteri(GL_DRAW_FRAMEBUFFER, attachment, GL_FRAMEBUFFER_ATTACHMENT_COMPONENT_TYPE);
        int bits = glGetFramebufferAttachmentParameteri(GL_DRAW_FRAMEBUFFER, attachment, GL_FRAMEBUFFER_ATTACHMENT_RED_SIZE);
        return type == GL_FLOAT || bits > 8 ? GL_RGBA16F : GL_RGBA8;
    }

    private static int depthStorage(int attachment)
    {
        if (glGetFramebufferAttachmentParameteri(GL_DRAW_FRAMEBUFFER, attachment, GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE) == GL_NONE)
        {
            return 0;
        }
        int stencil = glGetFramebufferAttachmentParameteri(GL_DRAW_FRAMEBUFFER, attachment, GL_FRAMEBUFFER_ATTACHMENT_STENCIL_SIZE);
        int type = glGetFramebufferAttachmentParameteri(GL_DRAW_FRAMEBUFFER, attachment, GL_FRAMEBUFFER_ATTACHMENT_COMPONENT_TYPE);
        if (stencil > 0)
        {
            return type == GL_FLOAT ? GL_DEPTH32F_STENCIL8 : GL_DEPTH24_STENCIL8;
        }
        return type == GL_FLOAT ? GL_DEPTH_COMPONENT32F : GL_DEPTH_COMPONENT24;
    }

    private static void ensureSize(int w, int h, int color, int depth, int sampleCount)
    {
        if (w == width && h == height && color == colorFormat && depth == depthFormat && sampleCount == samples)
        {
            return;
        }
        int texture = glGetInteger(GL_TEXTURE_BINDING_2D);
        int renderbuffer = glGetInteger(GL_RENDERBUFFER_BINDING);
        release();
        try
        {
            colorTexture = glGenTextures();
            glBindTexture(GL_TEXTURE_2D, colorTexture);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAX_LEVEL, 0);
            glTexImage2D(GL_TEXTURE_2D, 0, color, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, 0L);
            colorBuffer = glGenFramebuffers();
            glBindFramebuffer(GL_FRAMEBUFFER, colorBuffer);
            glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, colorTexture, 0);
            if (depth != 0)
            {
                depthStorage = glGenRenderbuffers();
                glBindRenderbuffer(GL_RENDERBUFFER, depthStorage);
                glRenderbufferStorageMultisample(GL_RENDERBUFFER, sampleCount, depth, w, h);
                depthBuffer = glGenFramebuffers();
                glBindFramebuffer(GL_FRAMEBUFFER, depthBuffer);
                glDrawBuffer(GL_NONE);
                glReadBuffer(GL_NONE);
                glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, depthStorage);
            }
            vertexArray = glGenVertexArrays();
            width = w;
            height = h;
            colorFormat = color;
            depthFormat = depth;
            samples = sampleCount;
        } finally
        {
            glBindTexture(GL_TEXTURE_2D, texture);
            glBindRenderbuffer(GL_RENDERBUFFER, renderbuffer);
        }
    }

    private static void composite(int x, int y, float alpha)
    {
        int program = glGetInteger(GL_CURRENT_PROGRAM);
        int vao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
        int active = glGetInteger(GL_ACTIVE_TEXTURE);
        glActiveTexture(GL_TEXTURE0);
        int texture = glGetInteger(GL_TEXTURE_BINDING_2D);
        boolean blend = glIsEnabled(GL_BLEND);
        boolean depth = glIsEnabled(GL_DEPTH_TEST);
        int srcRgb = glGetInteger(GL_BLEND_SRC_RGB), dstRgb = glGetInteger(GL_BLEND_DST_RGB);
        int srcA = glGetInteger(GL_BLEND_SRC_ALPHA), dstA = glGetInteger(GL_BLEND_DST_ALPHA);
        int eqRgb = glGetInteger(GL_BLEND_EQUATION_RGB), eqA = glGetInteger(GL_BLEND_EQUATION_ALPHA);
        try
        {
            glEnable(GL_BLEND);
            glDisable(GL_DEPTH_TEST);
            glBlendEquation(GL_FUNC_ADD);
            glBlendColor(0, 0, 0, alpha);
            glBlendFunc(GL_ONE_MINUS_CONSTANT_ALPHA, GL_CONSTANT_ALPHA);
            glUseProgram(composite.getGlRef());
            glUniform1i(sampler, 0);
            glUniform2i(origin, x, y);
            glBindTexture(GL_TEXTURE_2D, colorTexture);
            glBindVertexArray(vertexArray);
            glDrawArrays(GL_TRIANGLES, 0, 3);
        } finally
        {
            glBindVertexArray(vao);
            glUseProgram(program);
            glBindTexture(GL_TEXTURE_2D, texture);
            glActiveTexture(active);
            glBlendEquationSeparate(eqRgb, eqA);
            glBlendFuncSeparate(srcRgb, dstRgb, srcA, dstA);
            if (!blend)
            {
                glDisable(GL_BLEND);
            }
            if (depth)
            {
                glEnable(GL_DEPTH_TEST);
            }
        }
    }

    private static void release()
    {
        glDeleteFramebuffers(colorBuffer);
        glDeleteFramebuffers(depthBuffer);
        glDeleteTextures(colorTexture);
        glDeleteRenderbuffers(depthStorage);
        glDeleteVertexArrays(vertexArray);
        colorBuffer = depthBuffer = colorTexture = depthStorage = vertexArray = width = height = 0;
    }
}
