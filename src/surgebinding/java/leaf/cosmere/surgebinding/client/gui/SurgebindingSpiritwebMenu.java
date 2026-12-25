/*
 * File updated ~ 1 - 12 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.client.gui.CosmereScreen;
import leaf.cosmere.client.gui.GuiUtils;
import leaf.cosmere.client.gui.SpiritwebMenu;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.surgebinding.common.capabilities.SurgebindingSpiritwebSubmodule;
import leaf.cosmere.surgebinding.common.registries.SurgebindingManifestations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;

import java.awt.*;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static leaf.cosmere.api.Roshar.RadiantOrder.*;
import static leaf.cosmere.api.Roshar.Surges.*;

//laid out like the double eye endsheet
public class SurgebindingSpiritwebMenu extends CosmereScreen
{
	//endsheet pixel positions
	private static final float POSTER_CENTER_X = 600f;
	private static final float POSTER_CENTER_Y = 397f;
	private static final float POSTER_WIDTH = 940f;
	private static final float POSTER_HEIGHT = 510f;
	private static final float ORDER_RADIUS = 60f;
	private static final float SURGE_RADIUS = 40f;

	//mirrored about the center
	private static final Map<Roshar.RadiantOrder, Point> ORDER_POS = Map.of(
			WINDRUNNER, new Point(878, 204),
			SKYBREAKER, new Point(1010, 325),
			DUSTBRINGER, new Point(1010, 469),
			EDGEDANCER, new Point(878, 590),
			TRUTHWATCHER, new Point(600, 487),
			LIGHTWEAVER, new Point(322, 590),
			ELSECALLER, new Point(190, 469),
			WILLSHAPER, new Point(190, 325),
			STONEWARD, new Point(322, 204),
			BONDSMITH, new Point(600, 307));

	//middle surges sit further out
	private static final Map<Roshar.Surges, Point> SURGE_POS = Map.of(
			TENSION, new Point(544, 184),
			ADHESION, new Point(656, 184),
			GRAVITATION, new Point(812, 311),
			DIVISION, new Point(836, 397),
			ABRASION, new Point(812, 483),
			PROGRESSION, new Point(656, 610),
			ILLUMINATION, new Point(544, 610),
			TRANSFORMATION, new Point(388, 483),
			TRANSPORTATION, new Point(364, 397),
			COHESION, new Point(388, 311));

	//endsheet web lines
	private static final List<Enum<?>[]> WEB = List.of(
			pair(TENSION, ADHESION),
			pair(WINDRUNNER, SKYBREAKER),
			pair(SKYBREAKER, DUSTBRINGER),
			pair(DUSTBRINGER, EDGEDANCER),
			pair(PROGRESSION, ILLUMINATION),
			pair(LIGHTWEAVER, ELSECALLER),
			pair(ELSECALLER, WILLSHAPER),
			pair(WILLSHAPER, STONEWARD),
			pair(COHESION, TRANSPORTATION),
			pair(TRANSPORTATION, TRANSFORMATION),
			pair(GRAVITATION, DIVISION),
			pair(DIVISION, ABRASION),
			pair(STONEWARD, LIGHTWEAVER),
			pair(WINDRUNNER, EDGEDANCER));

	private static final Color WEB_COLOR = new Color(
			GlyphCircles.FRAME_COLOR.getRed(),
			GlyphCircles.FRAME_COLOR.getGreen(),
			GlyphCircles.FRAME_COLOR.getBlue(),
			110);

	final LocalPlayer player;
	private Roshar.RadiantOrder ownOrder;
	private float scale;
	private float originX, originY;

	public SurgebindingSpiritwebMenu()
	{
		super(Component.literal("Surgebinding"), SpiritwebMenu::selectManiCallback);
		player = Minecraft.getInstance().player;
	}

	private static Enum<?>[] pair(Enum<?> a, Enum<?> b)
	{
		return new Enum<?>[]{a, b};
	}

	@Override
	protected void init()
	{
		super.init();

		scale = Math.min(width * 0.92f / POSTER_WIDTH,
				height * 0.86f / POSTER_HEIGHT);
		originX = width / 2f;
		originY = height / 2f;

		int orderRadius = Math.max(8, Math.round(ORDER_RADIUS * scale));
		int surgeRadius = Math.max(6, Math.round(SURGE_RADIUS * scale));

		SpiritwebCapability.get(player).ifPresent(spiritweb ->
		{
			ownOrder = SurgebindingSpiritwebSubmodule.getSubmodule(spiritweb).getOrder();

			for (Roshar.RadiantOrder order : Roshar.RadiantOrder.values())
			{
				addRenderableWidget(new OrderCircle(
						screenX(ORDER_POS.get(order)),
						screenY(ORDER_POS.get(order)),
						orderRadius, order, order == ownOrder));
			}

			for (Roshar.Surges surge : Roshar.Surges.values())
			{
				var power = SurgebindingManifestations.SURGEBINDING_POWERS.get(surge);
				addRenderableWidget(new CircleButton(
						screenX(SURGE_POS.get(surge)),
						screenY(SURGE_POS.get(surge)),
						surgeRadius, spiritweb, power.getManifestation(),
						surgeTint(surge), manifestationConsumer));
			}
		});
	}

	//blend of the two orders' gems
	private static Color surgeTint(Roshar.Surges surge)
	{
		List<Color> gems = Arrays.stream(Roshar.RadiantOrder.values())
				.filter(o -> o.getFirstSurge() == surge || o.getSecondSurge() == surge)
				.map(o -> o.getGemstone().getColor())
				.toList();

		return gems.size() == 2
		       ? GuiUtils.shiftColor(gems.get(0), 0.5f, gems.get(1))
		       : Color.WHITE;
	}

	private int screenX(Point p)
	{
		return Math.round(originX + (p.x - POSTER_CENTER_X) * scale);
	}

	private int screenY(Point p)
	{
		return Math.round(originY + (p.y - POSTER_CENTER_Y) * scale);
	}

	private Point pos(Enum<?> node)
	{
		return node instanceof Roshar.RadiantOrder order
		       ? ORDER_POS.get(order)
		       : SURGE_POS.get((Roshar.Surges) node);
	}

	//web goes under the circles
	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		super.renderBackground(graphics, mouseX, mouseY, partialTick);

		float thickness = Math.max(1f, 3f * scale);
		Matrix4f pose = graphics.pose().last().pose();

		RenderSystem.disableCull();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.setShader(GameRenderer::getPositionColorShader);

		BufferBuilder buf = Tesselator.getInstance().begin(
				VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

		Point center = new Point((int) POSTER_CENTER_X, (int) POSTER_CENTER_Y);
		for (Roshar.RadiantOrder order : Roshar.RadiantOrder.values())
		{
			webLine(buf, pose, center, ORDER_POS.get(order), thickness, WEB_COLOR);
		}

		for (Enum<?>[] link : WEB)
		{
			webLine(buf, pose, pos(link[0]), pos(link[1]), thickness, WEB_COLOR);
		}

		//own order's links on top
		for (Roshar.RadiantOrder order : Roshar.RadiantOrder.values())
		{
			if (order == ownOrder)
			{
				continue;
			}
			orderLinks(buf, pose, order, thickness, WEB_COLOR);
		}
		if (ownOrder != null)
		{
			orderLinks(buf, pose, ownOrder, thickness * 1.5f,
					ownOrder.getGemstone().getColor());
		}

		BufferUploader.drawWithShader(buf.buildOrThrow());
		RenderSystem.disableBlend();
	}

	private void orderLinks(BufferBuilder buf, Matrix4f pose,
	                        Roshar.RadiantOrder order,
	                        float thickness, Color color)
	{
		Point from = ORDER_POS.get(order);
		webLine(buf, pose, from, SURGE_POS.get(order.getFirstSurge()), thickness, color);
		webLine(buf, pose, from, SURGE_POS.get(order.getSecondSurge()), thickness, color);
	}

	private void webLine(BufferBuilder buf, Matrix4f pose,
	                     Point a, Point b, float thickness, Color color)
	{
		GlyphCircles.line(buf, pose,
				screenX(a), screenY(a), screenX(b), screenY(b),
				thickness, color);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		super.render(graphics, mouseX, mouseY, partialTick);

		//labels on top of every circle
		for (GuiEventListener child : children())
		{
			if (!child.isMouseOver(mouseX, mouseY))
			{
				continue;
			}
			if (child instanceof CircleButton surge)
			{
				surge.renderLabel(graphics);
			}
			else if (child instanceof OrderCircle order)
			{
				order.renderLabel(graphics);
			}
		}
	}
}
