package leaf.cosmere.surgebinding.client;

import com.mojang.blaze3d.systems.RenderSystem;
import leaf.cosmere.api.helpers.LashPose;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.config.SurgebindingClientConfig;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import leaf.cosmere.surgebinding.common.manifestation.SurgeGravitation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = Surgebinding.MODID, value = Dist.CLIENT)
public final class LashingMarkers
{
	//the white gravitation glyph, tinted
	private static final ResourceLocation ICON = Surgebinding.rl("textures/icon/surgebinding/gravitation.png");
	private static final int ICON_TEXTURE_SIZE = 128;
	private static final int ICON_SIZE = 12;
	private static final int DOT_RADIUS = 2;
	private static final int COLOUR = 0xFFB8F0FF;
	private static final int OUTLINE = 0xC0000000;

	private static List<SurgeGravitation.Lashing> lashings = List.of();
	private static final Matrix4f viewProjection = new Matrix4f();

	private LashingMarkers()
	{
	}

	public static void set(List<SurgeGravitation.Lashing> synced)
	{
		lashings = synced;
	}

	@SubscribeEvent
	public static void onRenderLevel(RenderLevelStageEvent event)
	{
		if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL)
		{
			viewProjection.set(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
		}
	}

	public static void render(GuiGraphics graphics)
	{
		final Minecraft minecraft = Minecraft.getInstance();
		//the synced list can be stale after leaving a world, so only trust it while our gravity says we're lashed
		if (lashings.isEmpty() || minecraft.player == null || minecraft.options.hideGui || !LashPose.hasSelfLashing(minecraft.player))
		{
			return;
		}

		final boolean dots = SurgebindingConfigs.CLIENT.lashingMarkerStyle.get() == SurgebindingClientConfig.LashingMarkerStyle.DOT;
		//markers that would overlap merge into one, so it reads as a single marker with the total strength by it
		final int markerSize = dots ? DOT_RADIUS * 2 + 3 : ICON_SIZE;
		for (Marker marker : group(lashings, graphics.guiWidth(), graphics.guiHeight(), markerSize))
		{
			final int x = Math.round(marker.x);
			final int y = Math.round(marker.y);
			final int labelX = dots ? drawDot(graphics, x, y) : drawIcon(graphics, x, y);
			if (marker.weight != 1)
			{
				graphics.drawString(minecraft.font, formatWeight(marker.weight), labelX, y - 4, COLOUR);
			}
		}
	}

	//both return where a strength label can go, just right of the marker
	private static int drawDot(GuiGraphics graphics, int x, int y)
	{
		graphics.fill(x - DOT_RADIUS - 1, y - DOT_RADIUS - 1, x + DOT_RADIUS + 2, y + DOT_RADIUS + 2, OUTLINE);
		graphics.fill(x - DOT_RADIUS, y - DOT_RADIUS, x + DOT_RADIUS + 1, y + DOT_RADIUS + 1, COLOUR);
		return x + DOT_RADIUS + 3;
	}

	private static int drawIcon(GuiGraphics graphics, int x, int y)
	{
		final int size = ICON_SIZE;
		final int left = x - size / 2;
		final int top = y - size / 2;
		RenderSystem.enableBlend();
		//a soft shadow keeps the glyph readable against a bright sky
		graphics.setColor(0, 0, 0, 0.6F);
		graphics.blit(ICON, left + 1, top + 1, size, size, 0, 0, ICON_TEXTURE_SIZE, ICON_TEXTURE_SIZE, ICON_TEXTURE_SIZE, ICON_TEXTURE_SIZE);
		graphics.setColor(0.72F, 0.94F, 1, 1);
		graphics.blit(ICON, left, top, size, size, 0, 0, ICON_TEXTURE_SIZE, ICON_TEXTURE_SIZE, ICON_TEXTURE_SIZE, ICON_TEXTURE_SIZE);
		graphics.setColor(1, 1, 1, 1);
		RenderSystem.disableBlend();
		return left + size + 2;
	}

	private static String formatWeight(double weight)
	{
		return weight == Math.rint(weight) ? Integer.toString((int) weight) : Double.toString(weight);
	}

	//where on screen, in gui units, and the total strength there
	private record Marker(float x, float y, double weight)
	{
	}

	private static List<Marker> group(List<SurgeGravitation.Lashing> lashings, int width, int height, int markerSize)
	{
		final List<Marker> markers = new ArrayList<>();
		for (SurgeGravitation.Lashing lashing : lashings)
		{
			final Vec3 direction = lashing.direction();
			final Vector4f clip = viewProjection.transform(new Vector4f((float) direction.x, (float) direction.y, (float) direction.z, 0));
			if (clip.w <= 0)
			{
				//behind the camera
				continue;
			}
			final float ndcX = clip.x / clip.w;
			final float ndcY = clip.y / clip.w;
			if (Math.abs(ndcX) > 1 || Math.abs(ndcY) > 1)
			{
				continue;
			}
			final float x = (ndcX + 1) / 2 * width;
			final float y = (1 - ndcY) / 2 * height;

			int overlapping = -1;
			for (int i = 0; i < markers.size(); i++)
			{
				final Marker marker = markers.get(i);
				final float dx = marker.x - x;
				final float dy = marker.y - y;
				if (dx * dx + dy * dy < markerSize * markerSize)
				{
					overlapping = i;
					break;
				}
			}
			if (overlapping < 0)
			{
				markers.add(new Marker(x, y, lashing.weight()));
			}
			else
			{
				//the merged marker sits at the strength-weighted middle of what it took in
				final Marker marker = markers.get(overlapping);
				final double weight = marker.weight + lashing.weight();
				markers.set(overlapping, new Marker(
						(float) ((marker.x * marker.weight + x * lashing.weight()) / weight),
						(float) ((marker.y * marker.weight + y * lashing.weight()) / weight),
						weight));
			}
		}
		return markers;
	}
}
