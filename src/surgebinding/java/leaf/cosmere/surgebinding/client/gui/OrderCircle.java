/*
 * File updated ~ 1 - 12 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.client.gui;

import leaf.cosmere.api.Roshar;
import leaf.cosmere.client.gui.GuiUtils;
import leaf.cosmere.surgebinding.common.Surgebinding;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.apache.commons.lang3.StringUtils;

import java.awt.*;
import java.util.List;

//an order glyph on the double eye
public class OrderCircle extends AbstractWidget
{
	private final Roshar.RadiantOrder order;
	private final boolean own;
	private final ResourceLocation iconLocation;
	private final List<GuiUtils.CachedQuad> rimQuads;
	private final List<GuiUtils.CachedQuad> discQuads;
	private final int centerX, centerY, radius;

	public OrderCircle(int centerX, int centerY, int radius,
	                   Roshar.RadiantOrder order, boolean own)
	{
		super(centerX - radius, centerY - radius,
				radius * 2, radius * 2, orderName(order));
		this.order = order;
		this.own = own;
		this.centerX = centerX;
		this.centerY = centerY;
		this.radius = radius;
		this.iconLocation = Surgebinding.rl(
				"textures/icon/surgebinding/orders/" + order.getName() + ".png");

		//own order gets a thicker rim
		rimQuads = GlyphCircles.disc(centerX, centerY, radius + (own ? 2 : 1));
		discQuads = GlyphCircles.disc(centerX, centerY, radius);
		active = false;
	}

	//reuse the banner pattern names
	private static Component orderName(Roshar.RadiantOrder order)
	{
		return Component.translatableWithFallback(
				"block.minecraft.banner." + order.getName() + ".surgebinding",
				StringUtils.capitalize(order.getName()));
	}

	@Override
	public boolean isMouseOver(double mouseX, double mouseY)
	{
		double dx = mouseX - centerX;
		double dy = mouseY - centerY;
		return dx * dx + dy * dy <= radius * radius;
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		Color gem = order.getGemstone().getColor();

		GlyphCircles.fill(graphics, rimQuads,
				own ? gem : GlyphCircles.FRAME_COLOR);
		GlyphCircles.fill(graphics, discQuads,
				own ? GuiUtils.BACKGROUND_COLOR : GuiUtils.BACKGROUND_COLOR.darker());

		//every order gem colour
		GlyphCircles.icon(graphics, iconLocation,
				centerX, centerY, radius * 3 / 2,
				own ? gem : GlyphCircles.dim(gem), own);
	}

	public void renderLabel(GuiGraphics graphics)
	{
		Font font = Minecraft.getInstance().font;
		String text = getMessage().getString();
		int windowWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();

		int x = centerX < windowWidth / 2
		        ? centerX - radius - 5 - font.width(text)
		        : centerX + radius + 5;

		graphics.drawString(font, text, x, centerY - font.lineHeight / 2,
				own ? order.getGemstone().getColorValue() | 0xFF000000 : 0xFF808080);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output)
	{
		defaultButtonNarrationText(output);
	}
}
