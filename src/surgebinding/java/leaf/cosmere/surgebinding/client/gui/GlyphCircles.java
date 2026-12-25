package leaf.cosmere.surgebinding.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import leaf.cosmere.client.gui.GuiUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

//drawing helpers for the double eye menu
public final class GlyphCircles
{
	public static final Color FRAME_COLOR = new Color(155, 173, 183);

	private GlyphCircles()
	{
	}

	//fade toward the disc colour
	public static Color dim(Color color)
	{
		return GuiUtils.shiftColor(color, 0.6f, GuiUtils.BACKGROUND_COLOR.darker());
	}

	//blocky to match the allomancy wheel
	public static List<GuiUtils.CachedQuad> disc(float centerX, float centerY, int radius)
	{
		List<GuiUtils.CachedQuad> quads = new ArrayList<>();
		float radiusSq = radius * radius;

		for (int x = -radius; x <= radius; x++)
		{
			for (int y = -radius; y <= radius; y++)
			{
				float px = x + 0.5f;
				float py = y + 0.5f;
				if (px * px + py * py <= radiusSq)
				{
					quads.add(new GuiUtils.CachedQuad(
							centerX + x, centerY + y, 1));
				}
			}
		}
		return quads;
	}

	public static void fill(GuiGraphics graphics,
	                        List<GuiUtils.CachedQuad> quads,
	                        Color color)
	{
		float r = color.getRed() / 255f;
		float g = color.getGreen() / 255f;
		float b = color.getBlue() / 255f;

		RenderSystem.disableCull();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		Matrix4f pose = graphics.pose().last().pose();

		BufferBuilder buf = Tesselator.getInstance().begin(
				VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

		for (GuiUtils.CachedQuad quad : quads)
		{
			float px = quad.px();
			float py = quad.py();
			float size = quad.size();

			buf.addVertex(pose, px, py, 0).setColor(r, g, b, 1f);
			buf.addVertex(pose, px, py + size, 0).setColor(r, g, b, 1f);
			buf.addVertex(pose, px + size, py + size, 0).setColor(r, g, b, 1f);
			buf.addVertex(pose, px + size, py, 0).setColor(r, g, b, 1f);
		}

		BufferUploader.drawWithShader(buf.buildOrThrow());
		RenderSystem.disableBlend();
	}

	public static void icon(GuiGraphics graphics,
	                        ResourceLocation texture,
	                        int centerX, int centerY, int size,
	                        Color tint, boolean shadow)
	{
		RenderSystem.enableBlend();
		RenderSystem.blendFuncSeparate(
				GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);

		int x = centerX - size / 2;
		int y = centerY - size / 2;

		if (shadow)
		{
			RenderSystem.setShaderColor(0f, 0f, 0f, 1f);
			graphics.blit(texture, x + 1, y + 1, size, size,
					0, 0, size, size, size, size);
		}

		RenderSystem.setShaderColor(
				tint.getRed() / 255f,
				tint.getGreen() / 255f,
				tint.getBlue() / 255f,
				1f);
		graphics.blit(texture, x, y, size, size,
				0, 0, size, size, size, size);

		RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
	}

	//thin quad between two points
	public static void line(BufferBuilder buf, Matrix4f pose,
	                        float x1, float y1, float x2, float y2,
	                        float thickness, Color color)
	{
		float dx = x2 - x1;
		float dy = y2 - y1;
		float len = (float) Math.sqrt(dx * dx + dy * dy);
		if (len < 0.001f)
		{
			return;
		}

		float nx = -dy / len * thickness / 2f;
		float ny = dx / len * thickness / 2f;
		int argb = color.getRGB();

		buf.addVertex(pose, x1 + nx, y1 + ny, 0).setColor(argb);
		buf.addVertex(pose, x1 - nx, y1 - ny, 0).setColor(argb);
		buf.addVertex(pose, x2 - nx, y2 - ny, 0).setColor(argb);
		buf.addVertex(pose, x2 + nx, y2 + ny, 0).setColor(argb);
	}
}
