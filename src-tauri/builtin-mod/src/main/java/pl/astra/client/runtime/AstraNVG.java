package pl.astra.client.runtime;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.nanovg.NanoVGGL3;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;

/**
 * Lightweight NanoVG (LWJGL 3.3.3 / GL3) vector renderer for Astra Client.
 *
 * Saves and restores OpenGL state around every frame so Minecraft's renderer
 * is unaffected. Falls back gracefully if NanoVG or its native library fails
 * to initialize on a given system.
 */
public final class AstraNVG {
    public static final String FONT_REGULAR = "astra-regular";
    public static final String FONT_MEDIUM = "astra-medium";

    private static long ctx;
    private static boolean initAttempted;
    private static boolean available;
    private static boolean inFrame;

    // Keep font buffers pinned for the lifetime of the NanoVG context.
    private static ByteBuffer regularFontData;
    private static ByteBuffer mediumFontData;

    // Reusable color/paint structs (render thread only).
    private static NVGColor colorA;
    private static NVGColor colorB;
    private static NVGPaint paint;

    // Saved OpenGL state
    private static int savedProgram;
    private static int savedVao;
    private static int savedArrayBuffer;
    private static int savedElementBuffer;
    private static int savedActiveTexture;
    private static int savedTexture2D;
    private static int savedBlendSrcRgb;
    private static int savedBlendDstRgb;
    private static int savedBlendSrcAlpha;
    private static int savedBlendDstAlpha;
    private static int savedPixelUnpackAlignment;
    private static boolean savedBlend;
    private static boolean savedCull;
    private static boolean savedDepth;
    private static boolean savedStencil;
    private static boolean savedScissor;
    private static final int[] SAVED_SCISSOR_BOX = new int[4];
    private static final boolean[] SAVED_COLOR_MASK = new boolean[4];

    private AstraNVG() {
    }

    public static boolean isAvailable() {
        if (!initAttempted) {
            init();
        }
        return available;
    }

    public static boolean inFrame() {
        return inFrame;
    }

    private static void init() {
        initAttempted = true;
        try {
            ctx = NanoVGGL3.nvgCreate(NanoVGGL3.NVG_ANTIALIAS | NanoVGGL3.NVG_STENCIL_STROKES);
            if (ctx == 0L) {
                return;
            }
            colorA = NVGColor.create();
            colorB = NVGColor.create();
            paint = NVGPaint.create();

            regularFontData = loadResourceBuffer("/assets/astra/font/inter-regular.ttf");
            mediumFontData = loadResourceBuffer("/assets/astra/font/inter-semibold.ttf");

            if (regularFontData != null) {
                NanoVG.nvgCreateFontMem(ctx, FONT_REGULAR, regularFontData, false);
            }
            if (mediumFontData != null) {
                NanoVG.nvgCreateFontMem(ctx, FONT_MEDIUM, mediumFontData, false);
            } else if (regularFontData != null) {
                NanoVG.nvgCreateFontMem(ctx, FONT_MEDIUM, regularFontData, false);
            }

            available = regularFontData != null;
            if (!available) {
                NanoVGGL3.nvgDelete(ctx);
                ctx = 0L;
            }
        } catch (Throwable ignored) {
            // UnsatisfiedLinkError / NoClassDefFoundError / GL errors -> fall back silently.
            available = false;
            ctx = 0L;
        }
    }

    private static ByteBuffer loadResourceBuffer(String path) {
        try (InputStream in = AstraNVG.class.getResourceAsStream(path)) {
            if (in == null) {
                return null;
            }
            byte[] bytes = in.readAllBytes();
            ByteBuffer buffer = BufferUtils.createByteBuffer(bytes.length);
            buffer.put(bytes);
            buffer.flip();
            return buffer;
        } catch (IOException ignored) {
            return null;
        }
    }

    public static boolean beginFrame(float logicalWidth, float logicalHeight, float pixelRatio) {
        if (!isAvailable() || inFrame || logicalWidth <= 0f || logicalHeight <= 0f) {
            return false;
        }
        saveGlState();
        try {
            NanoVG.nvgBeginFrame(ctx, logicalWidth, logicalHeight, Math.max(1f, pixelRatio));
            inFrame = true;
            return true;
        } catch (Throwable ignored) {
            restoreGlState();
            return false;
        }
    }

    public static void endFrame() {
        if (!inFrame) {
            return;
        }
        try {
            NanoVG.nvgEndFrame(ctx);
        } catch (Throwable ignored) {
            // Never let a vector overlay break Minecraft's frame.
        } finally {
            inFrame = false;
            restoreGlState();
        }
    }

    private static void saveGlState() {
        savedProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        savedVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        savedArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        savedElementBuffer = GL11.glGetInteger(GL15.GL_ELEMENT_ARRAY_BUFFER_BINDING);
        savedActiveTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        savedTexture2D = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

        savedBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        savedCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        savedDepth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        savedStencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        savedScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);

        savedBlendSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        savedBlendDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        savedBlendSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        savedBlendDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        savedPixelUnpackAlignment = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);

        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer box = stack.mallocInt(4);
            GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, box);
            for (int i = 0; i < 4; i++) {
                SAVED_SCISSOR_BOX[i] = box.get(i);
            }
            ByteBuffer mask = stack.malloc(4);
            GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, mask);
            for (int i = 0; i < 4; i++) {
                SAVED_COLOR_MASK[i] = mask.get(i) != 0;
            }
        }
    }

    private static void restoreGlState() {
        GL20.glUseProgram(savedProgram);
        GL30.glBindVertexArray(savedVao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, savedArrayBuffer);
        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, savedElementBuffer);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, savedTexture2D);
        GL13.glActiveTexture(savedActiveTexture);

        setEnabled(GL11.GL_BLEND, savedBlend);
        setEnabled(GL11.GL_CULL_FACE, savedCull);
        setEnabled(GL11.GL_DEPTH_TEST, savedDepth);
        setEnabled(GL11.GL_STENCIL_TEST, savedStencil);
        setEnabled(GL11.GL_SCISSOR_TEST, savedScissor);

        GL14.glBlendFuncSeparate(savedBlendSrcRgb, savedBlendDstRgb, savedBlendSrcAlpha, savedBlendDstAlpha);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, savedPixelUnpackAlignment);
        GL11.glScissor(SAVED_SCISSOR_BOX[0], SAVED_SCISSOR_BOX[1], SAVED_SCISSOR_BOX[2], SAVED_SCISSOR_BOX[3]);
        GL11.glColorMask(SAVED_COLOR_MASK[0], SAVED_COLOR_MASK[1], SAVED_COLOR_MASK[2], SAVED_COLOR_MASK[3]);
    }

    private static void setEnabled(int cap, boolean enabled) {
        if (enabled) {
            GL11.glEnable(cap);
        } else {
            GL11.glDisable(cap);
        }
    }

    private static NVGColor setColor(int argb, NVGColor out) {
        float a = ((argb >>> 24) & 0xff) / 255f;
        float r = ((argb >>> 16) & 0xff) / 255f;
        float g = ((argb >>> 8) & 0xff) / 255f;
        float b = (argb & 0xff) / 255f;
        NanoVG.nvgRGBAf(r, g, b, a, out);
        return out;
    }

    // ---- vector primitives --------------------------------------------------

    public static void roundedRect(float x, float y, float w, float h, float r, int argb) {
        if (!inFrame || w <= 0f || h <= 0f || (argb >>> 24) == 0) return;
        NanoVG.nvgBeginPath(ctx);
        NanoVG.nvgRoundedRect(ctx, x, y, w, h, Math.max(0f, r));
        NanoVG.nvgFillColor(ctx, setColor(argb, colorA));
        NanoVG.nvgFill(ctx);
    }

    public static void roundedStroke(float x, float y, float w, float h, float r, float strokeWidth, int argb) {
        if (!inFrame || w <= 0f || h <= 0f || (argb >>> 24) == 0) return;
        float half = strokeWidth * 0.5f;
        NanoVG.nvgBeginPath(ctx);
        NanoVG.nvgRoundedRect(ctx, x + half, y + half, w - strokeWidth, h - strokeWidth, Math.max(0f, r - half));
        NanoVG.nvgStrokeWidth(ctx, strokeWidth);
        NanoVG.nvgStrokeColor(ctx, setColor(argb, colorA));
        NanoVG.nvgStroke(ctx);
    }

    public static void panel(float x, float y, float w, float h, float r, int bgArgb, int borderArgb) {
        roundedRect(x, y, w, h, r, bgArgb);
        roundedStroke(x, y, w, h, r, 1f, borderArgb);
    }

    public static void gradientRect(float x, float y, float w, float h, float r, int fromArgb, int toArgb) {
        if (!inFrame || w <= 0f || h <= 0f) return;
        NanoVG.nvgLinearGradient(ctx, x, y, x, y + h, setColor(fromArgb, colorA), setColor(toArgb, colorB), paint);
        NanoVG.nvgBeginPath(ctx);
        NanoVG.nvgRoundedRect(ctx, x, y, w, h, Math.max(0f, r));
        NanoVG.nvgFillPaint(ctx, paint);
        NanoVG.nvgFill(ctx);
    }

    public static void circle(float cx, float cy, float r, int argb) {
        if (!inFrame || r <= 0f || (argb >>> 24) == 0) return;
        NanoVG.nvgBeginPath(ctx);
        NanoVG.nvgCircle(ctx, cx, cy, r);
        NanoVG.nvgFillColor(ctx, setColor(argb, colorA));
        NanoVG.nvgFill(ctx);
    }

    public static void line(float x1, float y1, float x2, float y2, float width, int argb) {
        if (!inFrame || (argb >>> 24) == 0) return;
        NanoVG.nvgBeginPath(ctx);
        NanoVG.nvgMoveTo(ctx, x1, y1);
        NanoVG.nvgLineTo(ctx, x2, y2);
        NanoVG.nvgStrokeWidth(ctx, width);
        NanoVG.nvgStrokeColor(ctx, setColor(argb, colorA));
        NanoVG.nvgStroke(ctx);
    }

    public static void text(String value, float x, float y, float size, String font, int argb) {
        if (!inFrame || value == null || value.isEmpty() || (argb >>> 24) == 0) return;
        NanoVG.nvgFontFace(ctx, font != null ? font : FONT_REGULAR);
        NanoVG.nvgFontSize(ctx, size);
        NanoVG.nvgTextAlign(ctx, NanoVG.NVG_ALIGN_LEFT | NanoVG.NVG_ALIGN_TOP);
        NanoVG.nvgFillColor(ctx, setColor(argb, colorA));
        NanoVG.nvgText(ctx, x, y, value);
    }

    public static float textWidth(String value, float size, String font) {
        if (!available || value == null || value.isEmpty()) return 0f;
        NanoVG.nvgFontFace(ctx, font != null ? font : FONT_REGULAR);
        NanoVG.nvgFontSize(ctx, size);
        return NanoVG.nvgTextBounds(ctx, 0f, 0f, value, (float[]) null);
    }
}
