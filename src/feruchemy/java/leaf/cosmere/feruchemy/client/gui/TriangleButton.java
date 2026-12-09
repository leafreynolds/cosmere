package leaf.cosmere.feruchemy.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import leaf.cosmere.api.IHasMetalType;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.client.gui.GuiUtils;
import leaf.cosmere.common.Cosmere;
import leaf.cosmere.common.network.packets.ChangeManifestationModeMessage;
import leaf.cosmere.feruchemy.common.manifestation.FeruchemyManifestation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class TriangleButton extends Button
{
	private static final float MAX_TEXT_WIDTH_RATIO = (2.0f * (float) Math.sqrt(2)) / 3.0f;

	private final ResourceLocation iconLocation;
	private final List<GuiUtils.CachedQuad> cachedQuads = new ArrayList<>();
	private final Consumer<Manifestation> manifestationConsumer;
	private final ISpiritweb spiritweb;
	private final Manifestation manifestation;
	private final Metals.MetalType metal;
	private final boolean hasManifestation;
	private final float rotation;

	// Animation
	private static final float ANIMATION_SPEED = 0.8f;
	private static final float HOVER_SHIFT_FACTOR = 2.75f;
	private float animationProgress = 0.f;

	public TriangleButton(int pX, int pY, int distance, float rotation, Metals.MetalType metal, ISpiritweb spiritweb, Consumer<Manifestation> maniConsumer)
	{
		super(pX, pY, distance, distance, CommonComponents.EMPTY, (button) ->
		{
		}, DEFAULT_NARRATION);
		this.rotation = rotation;
		this.spiritweb = spiritweb;
		this.metal = metal;
		manifestation = Manifestations.ManifestationTypes.FERUCHEMY.getManifestation(metal.getID());
		hasManifestation = spiritweb.hasManifestation(manifestation);

		StringBuilder stringBuilder = new StringBuilder();
		stringBuilder.setLength(0);
		stringBuilder.append("textures/icon/")
				.append(manifestation.getManifestationType().getName())
				.append("/");

		// no need for a switch case, always allomancy
		if (manifestation instanceof IHasMetalType metalType)
		{
			stringBuilder.append(metalType.getMetalType().getName());
		}

		stringBuilder.append(".png");
		iconLocation = ResourceLocation.fromNamespaceAndPath(manifestation.getRegistryName().getNamespace(), stringBuilder.toString());

		manifestationConsumer = maniConsumer;

		calculateVertexes(pX, pY, getWidth(), rotation);
	}

	@Override
	protected void renderWidget(GuiGraphics pGuiGraphics, int pMouseX, int pMouseY, float pPartialTick)
	{
		boolean isHover = isMouseOver(pMouseX, pMouseY);
		renderTriangle(pGuiGraphics, isHover);
		renderIcon(pGuiGraphics, isHover, pPartialTick);
		renderText(pGuiGraphics, isHover);
		renderInfoText(pGuiGraphics, isHover);
	}

	@Override
	public boolean isMouseOver(double mouseX, double mouseY)
	{
		boolean retVal;

		float radius = getWidth() / 2.0f;
		float centerX = getX() + radius;
		float centerY = getY() + radius;

		float dx = (float) mouseX - centerX;
		float dy = (float) mouseY - centerY;

		float cos = (float) Math.cos(-rotation);
		float sin = (float) Math.sin(-rotation);

		float px = dx * cos - dy * sin;
		float py = dx * sin + dy * cos;

		retVal = (px <= radius && py <= radius && (px + py) >= 0);

		if (hasManifestation)
		{
			if (retVal)
			{
				manifestationConsumer.accept(manifestation);
			}
		}

		return retVal;
	}

	@Override
	public boolean mouseClicked(double pMouseX, double pMouseY, int pButton)
	{
		boolean isMouseOver = isMouseOver(pMouseX, pMouseY);
		if (isMouseOver && hasManifestation)
		{
			if (manifestation.hasMenu())
			{
				manifestation.openMenu();
			}
			else
			{
				if (pButton == 0)
				{
					Cosmere.packetHandler().sendToServer(new ChangeManifestationModeMessage(manifestation, 1));
				}
				else
				{
					Cosmere.packetHandler().sendToServer(new ChangeManifestationModeMessage(manifestation, -1));
				}
			}

			playDownSound(Minecraft.getInstance().getSoundManager());
		}
		return isMouseOver;
	}

	private void renderTriangle(GuiGraphics pGuiGraphics, boolean isHovered)
	{
		Color color = GuiUtils.BACKGROUND_COLOR;

		if (!hasManifestation)
		{
			color = color.darker();
		}

		if (isHovered && hasManifestation)
		{
			color = color.brighter();
		}

		if (manifestation instanceof FeruchemyManifestation feruchemyManifestation)
		{
			int mode = feruchemyManifestation.getMode(spiritweb);
			float intensity = 0;
			if (mode < 0)
			{
				intensity = Math.min(Math.abs(mode) * (1f / 16f), 1.0f);
			}
			if (mode > 0)
			{
				intensity = Math.min(Math.abs(mode) * (1f / 5f), 1.0f);
			}

			if (mode > 0)
			{
				color = GuiUtils.shiftColor(color, intensity, GuiUtils.POSITIVE_USE_COLOR);
			}
			else if (mode < 0)
			{
				color = GuiUtils.shiftColor(color, intensity, GuiUtils.NEGATIVE_USE_COLOR);
			}
		}

		RenderSystem.disableCull();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.setShader(GameRenderer::getPositionColorShader);

		Matrix4f pose = pGuiGraphics.pose().last().pose();

		Tesselator tess = Tesselator.getInstance();
		BufferBuilder buf = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

		for (GuiUtils.CachedQuad quad : cachedQuads)
		{
			float px = quad.px();
			float py = quad.py();
			float size = quad.size();

			buf.addVertex(pose, px, py, 0).setColor(color.getRGB());
			buf.addVertex(pose, px, py + size, 0).setColor(color.getRGB());
			buf.addVertex(pose, px + size, py + size, 0).setColor(color.getRGB());
			buf.addVertex(pose, px + size, py, 0).setColor(color.getRGB());
		}

		BufferUploader.drawWithShader(buf.buildOrThrow());
		RenderSystem.disableBlend();
	}

	private void renderIcon(GuiGraphics pGuiGraphics, boolean isHovered, float partialTick)
	{
		Color metalColor = metal.getColor();
		float r = metalColor.getRed() / 255.f, g = metalColor.getGreen() / 255.f, b = metalColor.getBlue() / 255.f;

		if (!hasManifestation)
		{
			r *= 0.1f;
			g *= 0.1f;
			b *= 0.1f;
		}

		float alpha = hasManifestation ? 1.0f : 0.25f;
		RenderSystem.setShaderTexture(0, iconLocation);
		RenderSystem.enableBlend();
		RenderSystem.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);

		int iconSize = width / 4;

		float radius = width / 2.0f;
		float centerX = getX() + radius;
		float centerY = getY() + radius;

		float localCx = radius / 3.0f;
		float localCy = radius / 3.0f;

		float cos = (float) Math.cos(rotation);
		float sin = (float) Math.sin(rotation);

		float cx = centerX + localCx * cos - localCy * sin;
		float cy = centerY + localCx * sin + localCy * cos;

		if (hasManifestation)
		{
			float screenCx = Minecraft.getInstance().getWindow().getGuiScaledWidth() / 2.0f;
			float screenCy = Minecraft.getInstance().getWindow().getGuiScaledHeight() / 2.0f;
			float dx = cx - screenCx;
			float dy = cy - screenCy;

			boolean isAtium = metal == Metals.MetalType.ATIUM;
			if (isAtium)
			{
				dx = -dx;
				dy = -dy;
			}

			float targetProgress = isHovered ? 1.f : 0.f;
			animationProgress = Mth.lerp(ANIMATION_SPEED * partialTick, animationProgress, targetProgress);

			float shift = getHoverShift(HOVER_SHIFT_FACTOR - (isAtium ? 0.45f : 0.f), width, dx, dy) * animationProgress;
			cx += (int) Math.copySign(shift, dx);
			cy += (int) Math.copySign(shift, dy);
		}

		int posX = (int) cx - iconSize / 2;
		int posY = (int) cy - iconSize / 2;

		//no shadow on dimmed icons
		if (hasManifestation)
		{
			RenderSystem.setShaderColor(0f, 0f, 0f, alpha);
			pGuiGraphics.blit(iconLocation,
					posX + 1,
					posY + 1,
					iconSize,
					iconSize,
					0,
					0,
					width,
					height,
					width,
					height);
		}

		RenderSystem.setShaderColor(r, g, b, alpha);
		pGuiGraphics.blit(iconLocation,
				posX,
				posY,
				iconSize,
				iconSize,
				0,
				0,
				width,
				height,
				width,
				height);

		RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
	}

	private void renderText(GuiGraphics pGuiGraphics, boolean isHovered)
	{
		if (hasManifestation && isHovered)
		{
			Font font = Minecraft.getInstance().font;
			String text = I18n.get("metal.cosmere." + metal.getName()).toUpperCase();

			float baseScale = (width*0.125f) / font.lineHeight; // 0.125f from font.lineHeight/width
			float maxAllowedWidth = width * MAX_TEXT_WIDTH_RATIO * baseScale;
			float scale = Math.min(baseScale, maxAllowedWidth / font.width(text));
			int textWidth = (int)(font.width(text) * scale);
			int textHeight = (int)(font.lineHeight * scale);

			float radius = width / 2.0f;
			float cX = getX() + radius;
			float cY = getY() + radius;

			float localCx = radius / 3.0f;
			float localCy = radius / 3.0f;
			float cos = (float) Math.cos(rotation);
			float sin = (float) Math.sin(rotation);

			float textX = cX + localCx * cos - localCy * sin;
			float textY = cY + localCx * sin + localCy * cos;

			float textAngle = rotation - (float) (Math.PI / 4);

			// normalize to 0-2PI
			textAngle = textAngle % (float) (Math.PI * 2);
			if (textAngle < 0)
			{
				textAngle += (float) (Math.PI * 2);
			}

			if (textAngle > Math.PI / 2 && textAngle < 3 * Math.PI / 2)
			{
				textAngle -= (float) Math.PI;
			}

			PoseStack pose = pGuiGraphics.pose();
			pose.pushPose();
			pose.translate(textX, textY, 0);
			pose.mulPose(Axis.ZP.rotation(textAngle));

			int alpha = (int) (animationProgress * 255.0f);
			int rgb = 0xFFFFFF;
			int textColor = (alpha << 24) | rgb;

			GuiUtils.drawScaledString(font, pGuiGraphics, text, -textWidth / 2, -textHeight / 2, scale, textColor, false);

			pose.popPose();
		}
	}

	private void renderInfoText(GuiGraphics pGuiGraphics, boolean isHovered)
	{
		if (hasManifestation && isHovered)
		{
			Font font = Minecraft.getInstance().font;
			String text = "Empty";
			int seconds = manifestation.getInvestitureRemaining(spiritweb);
			int hours = seconds / 3600;
			int minutes = (seconds % 3600) / 60;
			seconds = seconds % 60;

			if (hours > 0)
			{
				text = String.format("%d:%02d:%02d", hours, minutes, seconds);
			}
			else if (minutes > 0)
			{
				text = String.format("%d:%02d", minutes, seconds);
			}
			else if (seconds > 0)
			{
				text = String.format("%02d", seconds);
			}

			int textWidth = font.width(text);
			int textHeight = font.lineHeight;

			float scale = (width*0.125f) / font.lineHeight; // 0.125f from font.lineHeight/width

			float radius = width / 2.f;
			float cX = getX() + radius;
			float cY = getY() + radius;

			float localCx = radius / 3.f;
			float localCy = radius / 3.f;

			float cos = (float) Math.cos(rotation);
			float sin = (float) Math.sin(rotation);

			float baseCx = cX + localCx * cos - localCy * sin;
			float baseCy = cY + localCx * sin + localCy * cos;

			float screenCx = Minecraft.getInstance().getWindow().getGuiScaledWidth() / 2.f;
			float screenCy = Minecraft.getInstance().getWindow().getGuiScaledHeight() / 2.f;
			float dx = baseCx - screenCx;
			float dy = baseCy - screenCy;

			boolean isAtium = metal == Metals.MetalType.ATIUM;
			if (isAtium)
			{
				dx = -dx;
				dy = -dy;
			}

			float textShift = getHoverShift(HOVER_SHIFT_FACTOR - (isAtium ? 0.f : 0.45f), width, dx, dy) * animationProgress;
			float textX = baseCx + Math.copySign(textShift, dx);
			float textY = baseCy + Math.copySign(textShift, dy);

			float textAngle = (Math.signum(dx) == Math.signum(dy)) ? (float) -Math.PI / 4 : (float) Math.PI / 4;

			PoseStack pose = pGuiGraphics.pose();
			pose.pushPose();
			pose.translate(textX, textY, 0);
			pose.mulPose(Axis.ZP.rotation(textAngle));

			pose.scale(scale, scale, 1f);

			int alpha = (int) (animationProgress * 255.0f);
			int rgb = 0xFFFFFF;
			int textColor = (alpha << 24) | rgb;
			pGuiGraphics.drawString(font, text, -textWidth / 2, -textHeight / 2, textColor, false);

			pose.popPose();
		}
	}

	private float getHoverShift(float factor, int width, float dx, float dy)
	{
		return (factor * width - (Math.abs(dx) + Math.abs(dy))) / 2.0f;
	}

	private void calculateVertexes(float posX, float posY, float size, float rotation)
	{
		cachedQuads.clear();

		float radius = size / 2.0f;
		int pixelSize = 1;
		float centerX = posX + radius;
		float centerY = posY + radius;
		int maxR = (int) Math.ceil(Math.sqrt(radius * radius + radius * radius));

		float cos = (float) Math.cos(-rotation);
		float sin = (float) Math.sin(-rotation);

		for (int x = -maxR; x <= maxR; x += pixelSize)
		{
			for (int y = -maxR; y <= maxR; y += pixelSize)
			{
				float pixelCenterX = x + (pixelSize / 2f);
				float pixelCenterY = y + (pixelSize / 2f);

				float px = pixelCenterX * cos - pixelCenterY * sin;
				float py = pixelCenterX * sin + pixelCenterY * cos;

				if (px <= radius && py <= radius && px + py >= 0)
				{
					cachedQuads.add(new GuiUtils.CachedQuad(centerX + x, centerY + y, pixelSize));
				}
			}
		}
	}
}
