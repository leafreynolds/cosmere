/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.client.gui;

import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.client.gui.GuiUtils;
import leaf.cosmere.common.Cosmere;
import leaf.cosmere.common.network.packets.ChangeManifestationModeMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.ResourceLocation;

import java.awt.*;
import java.util.List;
import java.util.function.Consumer;

public class CircleButton extends Button
{
	private static final Color STORMLIGHT_GLOW = new Color(190, 225, 255);
	private final ResourceLocation iconLocation;
	private final Color tint;
	private final List<GuiUtils.CachedQuad> rimQuads;
	private final List<GuiUtils.CachedQuad> discQuads;
	private final Consumer<Manifestation> manifestationConsumer;
	final ISpiritweb spiritweb;
	final Manifestation manifestation;
	final int centerX, centerY;
	final int radius;

	public CircleButton(int pX, int pY, int radius,
	                    ISpiritweb spiritweb,
	                    Manifestation manifestation,
	                    Color tint,
	                    Consumer<Manifestation> maniConsumer)
	{
		super(pX, pY, radius, radius, CommonComponents.EMPTY, (button) ->
		{
		}, DEFAULT_NARRATION);

		this.spiritweb = spiritweb;
		this.centerX = pX;
		this.centerY = pY;
		this.radius = radius;
		this.manifestation = manifestation;
		this.tint = tint;

		String path = "textures/icon/"
				+ manifestation.getManifestationType().getName()
				+ "/" + manifestation.getName() + ".png";
		iconLocation = ResourceLocation.fromNamespaceAndPath(
				manifestation.getRegistryName().getNamespace(), path);

		manifestationConsumer = maniConsumer;

		rimQuads = GlyphCircles.disc(centerX, centerY, radius + 1);
		discQuads = GlyphCircles.disc(centerX, centerY, radius);
	}

	private boolean isAvailable()
	{
		return spiritweb.hasManifestation(manifestation);
	}

	@Override
	public boolean isMouseOver(double mouseX, double mouseY)
	{
		double distanceX = mouseX - centerX;
		double distanceY = mouseY - centerY;

		if ((distanceX * distanceX + distanceY * distanceY) <= (radius * radius))
		{
			//only select surges you have
			if (isAvailable())
			{
				manifestationConsumer.accept(manifestation);
			}
			return true;
		}

		return false;
	}

	//left click turns the surge up, right click turns it down, same as the allomancy wheel
	@Override
	public boolean mouseClicked(double pMouseX, double pMouseY, int pButton)
	{
		boolean isMouseOver = isMouseOver(pMouseX, pMouseY);
		if (isMouseOver && isAvailable())
		{
			Cosmere.packetHandler().sendToServer(new ChangeManifestationModeMessage(manifestation,
					pButton == 0 ? 1 : -1));
			playDownSound(Minecraft.getInstance().getSoundManager());
		}
		return isMouseOver;
	}

	@Override
	protected void renderWidget(GuiGraphics pGuiGraphics, int pMouseX, int pMouseY, float pPartialTick)
	{
		boolean available = isAvailable();
		boolean isHovered = available && isMouseOver(pMouseX, pMouseY);

		GlyphCircles.fill(pGuiGraphics, rimQuads, GlyphCircles.FRAME_COLOR);
		GlyphCircles.fill(pGuiGraphics, discQuads, discColor(available, isHovered));

		int iconSize = radius * 3 / 2;
		GlyphCircles.icon(pGuiGraphics, iconLocation,
				centerX, centerY, iconSize,
				available ? tint : GlyphCircles.dim(tint),
				available);
	}

	private Color discColor(boolean available, boolean isHovered)
	{
		Color color = GuiUtils.BACKGROUND_COLOR;
		if (!available)
		{
			return color.darker();
		}

		if (manifestation.isActive(spiritweb))
		{
			color = GuiUtils.shiftColor(color, 0.6f, STORMLIGHT_GLOW);
		}
		else if (manifestation.getMode(spiritweb) > 0)
		{
			color = GuiUtils.shiftColor(color, 0.2f, STORMLIGHT_GLOW);
		}

		if (isHovered)
		{
			color = new Color(
					Math.min(255, (int) (color.getRed() * 1.1f)),
					Math.min(255, (int) (color.getGreen() * 1.1f)),
					Math.min(255, (int) (color.getBlue() * 1.1f)));
		}
		return color;
	}

	public void renderLabel(GuiGraphics pGuiGraphics)
	{
		Font font = Minecraft.getInstance().font;
		String text = I18n.get(manifestation.getTranslationKey());
		int colour = isAvailable() ? 0xFFFFFFFF : 0xFF808080;
		int windowWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();

		int x = centerX < windowWidth / 2
		        ? centerX - radius - 5 - font.width(text)
		        : centerX + radius + 5;

		pGuiGraphics.drawString(font, text, x, centerY - font.lineHeight / 2, colour);
	}
}
