package karashokleo.spell_wheel;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.*;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.spell_engine.client.input.SpellHotbar;
import net.spell_engine.client.util.SpellRender;
import org.joml.Matrix4f;

import java.util.List;

public final class SpellWheelPanels
{
    private static final int BACKDROP_ALPHA = 0xAA;
    private static final int HINT_BACKDROP_ALPHA = 0x78;
    private static final int BODY_COLOR = 0xFFD8DCE6;
    private static final int MUTED_COLOR = 0xFF9BA3B0;
    private static final int INACTIVE_HINT_COLOR = 0x809BA3B0;
    private static final int KEY_COLOR = 0xFFD0D6E0;
    private static final int GOLD_R = 223;
    private static final int GOLD_G = 201;
    private static final int GOLD_B = 155;
    private static final int GOLD_MAX_ALPHA = 0xCC;
    private static final int FEATHER_STEPS = 12;
    private static final float BODY_SCALE = 0.72f;

    private SpellWheelPanels()
    {
    }

    private record HintRow(Text key, Text action, boolean active)
    {
    }

    public static void draw(
        DrawContext context,
        MinecraftClient client,
        TextRenderer font,
        int width,
        int height,
        float wheelOuter,
        SpellHotbar.Slot inspected,
        SpellHotbar.Slot selected,
        KeyBinding trigger,
        int pageCount
    )
    {
        if (client.player == null)
        {
            return;
        }
        int cx = width / 2;
        int cy = height / 2;
        int wheelClearance = (int) Math.ceil(wheelOuter + SpellWheelLayout.POINTER_MARGIN) + 10;
        int sideMargin = 6;

        if (inspected != null)
        {
            if (SpellWheelConfig.showDetailsPanel())
            {
                int leftSpace = cx - wheelClearance - sideMargin;
                if (leftSpace >= 75)
                {
                    drawLeftPanel(context, client, font, sideMargin, cy, leftSpace, inspected, selected);
                }
            } else
            {
                var label = SpellWheelClient.spellName(inspected);
                int y = Math.max(1, cy - (int) Math.ceil(wheelOuter) - (int) SpellWheelLayout.POINTER_MARGIN - font.fontHeight);
                SpellHud.centerLabel(context, font, label, cx, y, width - 18, SpellWheelClient.schoolColor(inspected));
            }
        }

        drawControlHints(context, font, width, height, trigger, pageCount);
    }

    private static void drawLeftPanel(
        DrawContext context,
        MinecraftClient client,
        TextRenderer font,
        int x,
        int cy,
        int maxWidth,
        SpellHotbar.Slot inspected,
        SpellHotbar.Slot selected
    )
    {
        var stack = client.player.getMainHandStack();
        var spellId = inspected.spell().id();
        Text title = SpellWheelClient.spellName(inspected);
        Text description = SpellTooltipHelper.getSpellDescription(spellId, client.player, stack);
        List<Text> castInfo = SpellTooltipHelper.getSpellCastInfo(spellId, client.player, stack);
        Text selectedPrefix = selected != null ? Text.translatable("spell_wheel.selected") : Text.empty();
        Text selectedName = selected != null ? SpellWheelClient.spellName(selected) : Text.empty();

        int iconSize = 14;
        int headerGap = 5;
        float titleScale = 1.35f;
        int titleHeight = Math.round(font.fontHeight * titleScale);
        int headerHeight = Math.max(iconSize, titleHeight);
        int headerWidth = iconSize + headerGap + (int) Math.ceil(font.getWidth(title) * titleScale);

        int maxCastWidth = 0;
        for (var line : castInfo)
        {
            maxCastWidth = Math.max(maxCastWidth, (int) Math.ceil(font.getWidth(line) * BODY_SCALE));
        }

        int scaledFontHeight = Math.round(font.fontHeight * BODY_SCALE);
        int smallIcon = 8;
        int prefixWidth = selected != null ? Math.round(font.getWidth(selectedPrefix) * BODY_SCALE) : 0;
        int footerWidth = selected != null ? prefixWidth + 3 + smallIcon + 3 + (int) Math.ceil(font.getWidth(selectedName) * BODY_SCALE) : 0;
        int footerHeight = selected != null ? Math.max(scaledFontHeight, smallIcon) : 0;

        int width = Math.min(Math.max(96, Math.max(headerWidth, Math.max(maxCastWidth, footerWidth))), maxWidth);

        int wrapWidth = Math.max(40, Math.round(width / BODY_SCALE));
        List<OrderedText> descLines = description.getString().isEmpty() ? List.of() : font.wrapLines(description, wrapWidth);
        int descLineStep = font.fontHeight + 2;
        int descHeight = descLines.isEmpty() ? 0 : Math.round((descLines.size() * descLineStep - 2) * BODY_SCALE);

        int rowStep = font.fontHeight + 3;
        int infoHeight = castInfo.isEmpty() ? 0 : Math.round((castInfo.size() * rowStep - 3) * BODY_SCALE);

        int dividerGap = 5;
        int dividerBlock = dividerGap + 1 + dividerGap;

        boolean hasDesc = descHeight > 0;
        boolean hasInfo = infoHeight > 0;
        boolean hasFooter = selected != null;
        boolean hasHeaderDivider = hasDesc || hasInfo;
        boolean hasInfoDivider = hasDesc && hasInfo;

        int totalHeight = headerHeight
            + (hasHeaderDivider ? dividerBlock : 0) + descHeight
            + (hasInfoDivider ? dividerBlock : 0) + infoHeight
            + (hasFooter ? dividerBlock + footerHeight : 0);

        int y = cy - totalHeight / 2;
        float coreTop = Math.min(cy, y + 6f);
        float coreBottom = Math.max(cy, y + totalHeight - 6f);
        float coreRight = Math.max(x + 16f, x + width - 10f);
        drawSoftBackdrop(context, 0, coreTop, coreRight, coreBottom, 0, 38, 28, 28, BACKDROP_ALPHA);

        // 1. Header: Icon + Title
        int iconY = y + (headerHeight - iconSize) / 2;
        drawSpellIcon(context, client, inspected, x, iconY, iconSize);

        int textX = x + iconSize + headerGap;
        float textY = centeredTextY(font, y, headerHeight, titleScale);
        int titleColor = 0xFF000000 | SpellWheelClient.schoolColor(inspected);
        var matrices = context.getMatrices();
        matrices.push();
        matrices.translate(textX, textY, 0);
        matrices.scale(titleScale, titleScale, 1f);
        context.drawTextWithShadow(font, title, 0, 0, titleColor);
        matrices.pop();

        int cursorY = y + headerHeight;

        // Divider between header and description (or info)
        if (hasHeaderDivider)
        {
            cursorY += dividerGap;
            drawGoldDivider(context, x, cursorY, width);
            cursorY += 1 + dividerGap;
        }

        // 2. Description
        if (hasDesc)
        {
            matrices.push();
            matrices.translate(x, cursorY, 0);
            matrices.scale(BODY_SCALE, BODY_SCALE, 1f);
            for (int i = 0; i < descLines.size(); i++)
            {
                context.drawTextWithShadow(font, descLines.get(i), 0, i * descLineStep, BODY_COLOR);
            }
            matrices.pop();
            cursorY += descHeight;
        }

        // Divider between description and cast info
        if (hasInfoDivider)
        {
            cursorY += dividerGap;
            drawGoldDivider(context, x, cursorY, width);
            cursorY += 1 + dividerGap;
        }

        // 3. Cast info
        if (hasInfo)
        {
            matrices.push();
            matrices.translate(x, cursorY, 0);
            matrices.scale(BODY_SCALE, BODY_SCALE, 1f);
            for (int i = 0; i < castInfo.size(); i++)
            {
                context.drawTextWithShadow(font, castInfo.get(i), 0, i * rowStep, 0xFFFFFFFF);
            }
            matrices.pop();
            cursorY += infoHeight;
        }

        // 4. Selected footer
        if (hasFooter)
        {
            cursorY += dividerGap;
            drawGoldDivider(context, x, cursorY, width);
            cursorY += 1 + dividerGap;
            float footerTextY = centeredTextY(font, cursorY, footerHeight, BODY_SCALE);
            matrices.push();
            matrices.translate(x, footerTextY, 0);
            matrices.scale(BODY_SCALE, BODY_SCALE, 1f);
            context.drawTextWithShadow(font, selectedPrefix, 0, 0, MUTED_COLOR);
            matrices.pop();

            int iconX = x + prefixWidth + 3;
            int smallIconY = cursorY + (footerHeight - smallIcon) / 2;
            drawSpellIcon(context, client, selected, iconX, smallIconY, smallIcon);

            int nameX = iconX + smallIcon + 3;
            int selectedColor = 0xFF000000 | SpellWheelClient.schoolColor(selected);
            matrices.push();
            matrices.translate(nameX, footerTextY, 0);
            matrices.scale(BODY_SCALE, BODY_SCALE, 1f);
            context.drawTextWithShadow(font, selectedName, 0, 0, selectedColor);
            matrices.pop();
        }
    }

    private static void drawControlHints(
        DrawContext context,
        TextRenderer font,
        int width,
        int height,
        KeyBinding trigger,
        int pageCount
    )
    {
        List<HintRow> hints = List.of(
            new HintRow(bracketKey(trigger.getBoundKeyLocalizedText()), Text.translatable("spell_wheel.hint.select"), true),
            new HintRow(bracketKey(Text.translatable("key.mouse.right")), ScreenTexts.CANCEL, true),
            new HintRow(bracketKey(Text.translatable("spell_wheel.hint.scroll")), Text.translatable("spell_wheel.hint.page"), pageCount > 1)
        );

        int maxKeyWidth = 0;
        int maxActionWidth = 0;
        for (var hint : hints)
        {
            maxKeyWidth = Math.max(maxKeyWidth, font.getWidth(hint.key()));
            maxActionWidth = Math.max(maxActionWidth, font.getWidth(hint.action()));
        }
        int colGap = 8;
        int rowStep = font.fontHeight + 3;
        int rawWidth = maxKeyWidth + colGap + maxActionWidth;
        int rawHeight = hints.size() * rowStep - 3;

        float scale = 0.62f;
        int scaledWidth = (int) Math.ceil(rawWidth * scale);
        int scaledHeight = (int) Math.ceil(rawHeight * scale);

        int rightMargin = 4;
        int bottomMargin = 4;
        int x = width - rightMargin - scaledWidth;
        int y = height - bottomMargin - scaledHeight;

        float hintCoreLeft = Math.min(width, x + 4f);
        float hintCoreTop = Math.min(height, y + 2f);
        drawSoftBackdrop(context, hintCoreLeft, hintCoreTop, width, height, 24, 0, 16, 0, HINT_BACKDROP_ALPHA);

        var matrices = context.getMatrices();
        matrices.push();
        matrices.translate(x, y, 0);
        matrices.scale(scale, scale, 1f);
        for (int i = 0; i < hints.size(); i++)
        {
            var hint = hints.get(i);
            int rowY = i * rowStep;
            int keyColor = hint.active() ? KEY_COLOR : INACTIVE_HINT_COLOR;
            int actionColor = hint.active() ? BODY_COLOR : INACTIVE_HINT_COLOR;
            context.drawTextWithShadow(font, hint.key(), 0, rowY, keyColor);
            context.drawTextWithShadow(font, hint.action(), maxKeyWidth + colGap, rowY, actionColor);
        }
        matrices.pop();
    }

    private static Text bracketKey(Text key)
    {
        return Text.literal("[").append(key).append("]");
    }

    private static void drawSpellIcon(DrawContext context, MinecraftClient client, SpellHotbar.Slot slot, int x, int y, int size)
    {
        var id = slot.spell().id();
        var itemUse = slot.spell().spell().item_use;
        var stack = itemUse != null && itemUse.shows_item_as_icon ? SpellHotbar.expectedUseStack(client.player) : ItemStack.EMPTY;
        float scale = size / 16f;
        var matrices = context.getMatrices();
        matrices.push();
        matrices.translate(x, y, 0);
        matrices.scale(scale, scale, 1f);
        if (stack.isEmpty())
        {
            context.drawTexture(SpellRender.iconTexture(id), 0, 0, 0, 0, 16, 16, 16, 16);
        } else
        {
            context.drawItem(stack, 0, 0);
        }
        matrices.pop();
    }

    private static void drawGoldDivider(DrawContext context, int x, int y, int width)
    {
        context.draw();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        var matrix = context.getMatrices().peek().getPositionMatrix();
        var buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        // Fades from the wheel-facing side (right) toward the screen edge (left).
        float x0 = x;
        float x1 = x + width;
        float y0 = y;
        float y1 = y + 1f;
        buffer.vertex(matrix, x0, y0, 0).color(GOLD_R, GOLD_G, GOLD_B, 0).next();
        buffer.vertex(matrix, x0, y1, 0).color(GOLD_R, GOLD_G, GOLD_B, 0).next();
        buffer.vertex(matrix, x1, y1, 0).color(GOLD_R, GOLD_G, GOLD_B, GOLD_MAX_ALPHA).next();
        buffer.vertex(matrix, x1, y0, 0).color(GOLD_R, GOLD_G, GOLD_B, GOLD_MAX_ALPHA).next();
        BufferRenderer.drawWithGlobalProgram(buffer.end());
    }

    private static void drawSoftBackdrop(
        DrawContext context,
        float ix1, float iy1, float ix2, float iy2,
        float fLeft, float fRight, float fTop, float fBottom,
        int centerAlpha
    )
    {
        context.draw();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        var matrix = context.getMatrices().peek().getPositionMatrix();
        var buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);

        // Solid inner region
        quad(buffer, matrix, ix1, iy1, ix2, iy2, centerAlpha, centerAlpha, centerAlpha, centerAlpha);

        // Edge strips
        for (int s = 0; s < FEATHER_STEPS; s++)
        {
            float t0 = s / (float) FEATHER_STEPS;
            float t1 = (s + 1) / (float) FEATHER_STEPS;
            int a0 = radialAlpha(centerAlpha, t0, 0);
            int a1 = radialAlpha(centerAlpha, t1, 0);

            if (fTop > 0)
            {
                quad(buffer, matrix, ix1, iy1 - fTop * t1, ix2, iy1 - fTop * t0, a1, a1, a0, a0);
            }
            if (fBottom > 0)
            {
                quad(buffer, matrix, ix1, iy2 + fBottom * t0, ix2, iy2 + fBottom * t1, a0, a0, a1, a1);
            }
            if (fLeft > 0)
            {
                quad(buffer, matrix, ix1 - fLeft * t1, iy1, ix1 - fLeft * t0, iy2, a1, a0, a0, a1);
            }
            if (fRight > 0)
            {
                quad(buffer, matrix, ix2 + fRight * t0, iy1, ix2 + fRight * t1, iy2, a0, a1, a1, a0);
            }
        }

        // Corner grids
        for (int sx = 0; sx < FEATHER_STEPS; sx++)
        {
            float tx0 = sx / (float) FEATHER_STEPS;
            float tx1 = (sx + 1) / (float) FEATHER_STEPS;
            for (int sy = 0; sy < FEATHER_STEPS; sy++)
            {
                float ty0 = sy / (float) FEATHER_STEPS;
                float ty1 = (sy + 1) / (float) FEATHER_STEPS;
                int a00 = radialAlpha(centerAlpha, tx0, ty0);
                int a10 = radialAlpha(centerAlpha, tx1, ty0);
                int a11 = radialAlpha(centerAlpha, tx1, ty1);
                int a01 = radialAlpha(centerAlpha, tx0, ty1);

                if (fLeft > 0 && fTop > 0)
                {
                    quad(buffer, matrix, ix1 - fLeft * tx1, iy1 - fTop * ty1, ix1 - fLeft * tx0, iy1 - fTop * ty0, a11, a01, a00, a10);
                }
                if (fRight > 0 && fTop > 0)
                {
                    quad(buffer, matrix, ix2 + fRight * tx0, iy1 - fTop * ty1, ix2 + fRight * tx1, iy1 - fTop * ty0, a01, a11, a10, a00);
                }
                if (fLeft > 0 && fBottom > 0)
                {
                    quad(buffer, matrix, ix1 - fLeft * tx1, iy2 + fBottom * ty0, ix1 - fLeft * tx0, iy2 + fBottom * ty1, a10, a00, a01, a11);
                }
                if (fRight > 0 && fBottom > 0)
                {
                    quad(buffer, matrix, ix2 + fRight * tx0, iy2 + fBottom * ty0, ix2 + fRight * tx1, iy2 + fBottom * ty1, a00, a10, a11, a01);
                }
            }
        }

        BufferRenderer.drawWithGlobalProgram(buffer.end());
    }

    private static float centeredTextY(TextRenderer font, int top, int boxHeight, float scale)
    {
        return top + (boxHeight - (font.fontHeight - 2) * scale) * 0.5f;
    }

    private static int radialAlpha(int centerAlpha, float tx, float ty)
    {
        float d = Math.min(1f, (float) Math.hypot(tx, ty));
        return Math.round(centerAlpha * 0.5f * (1f + (float) Math.cos(Math.PI * d)));
    }

    private static void quad(
        BufferBuilder buffer,
        Matrix4f matrix,
        float x0, float y0, float x1, float y1,
        int aTL, int aTR, int aBR, int aBL
    )
    {
        buffer.vertex(matrix, x0, y0, 0).color(0, 0, 0, aTL).next();
        buffer.vertex(matrix, x0, y1, 0).color(0, 0, 0, aBL).next();
        buffer.vertex(matrix, x1, y1, 0).color(0, 0, 0, aBR).next();
        buffer.vertex(matrix, x1, y0, 0).color(0, 0, 0, aTR).next();
    }
}
