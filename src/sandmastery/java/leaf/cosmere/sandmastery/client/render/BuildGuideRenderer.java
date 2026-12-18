package leaf.cosmere.sandmastery.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import leaf.cosmere.api.Taldain;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.manifestation.MasteryBuilding;
import leaf.cosmere.sandmastery.common.utils.BuildGuide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Set;

//draws the master's own build guide: a faint inset cube of sand for each outline cell, the selected part brighter
@EventBusSubscriber(modid = Sandmastery.MODID, value = Dist.CLIENT)
public final class BuildGuideRenderer
{
	private static final RenderType GUIDE = RenderType.entityTranslucent(Sandmastery.rl("textures/block/white_sand.png"));
	private static final double INSET = 0.15;
	private static final double RANGE = 96;

	private static BuildGuide.Guide selectedFor = null;
	private static Set<BlockPos> selectedCells = Set.of();

	private BuildGuideRenderer()
	{
	}

	@SubscribeEvent
	public static void onRenderLevelStage(RenderLevelStageEvent event)
	{
		final LocalPlayer player = Minecraft.getInstance().player;
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || player == null)
		{
			return;
		}
		final SandmasterySpiritwebSubmodule ribbons = SpiritwebCapability.get(player).map(SandmasterySpiritwebSubmodule::get).orElse(null);
		if (ribbons == null || ribbons.getAllocated(Taldain.Mastery.BUILDING) <= 0 || !ribbons.ribbonsFormed())
		{
			return;
		}
		final BuildGuide.Guide guide = ribbons.getBuildGuide();
		if (!guide.anyPlaced() || !MasteryBuilding.inGuideDimension(player, guide))
		{
			return;
		}
		final Set<BlockPos> cells = ribbons.getGuideCells();
		if (selectedFor != guide)
		{
			selectedFor = guide;
			selectedCells = guide.selectedPart() == null ? Set.of() : BuildGuide.cells(guide.selectedPart());
		}

		final Vec3 cam = event.getCamera().getPosition();
		final PoseStack poseStack = event.getPoseStack();
		poseStack.pushPose();
		poseStack.translate(-cam.x, -cam.y, -cam.z);
		final Matrix4f pose = poseStack.last().pose();
		final MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
		for (RenderType type : List.of(GUIDE, PearlRenderType.RIBBON_PEARL))
		{
			final VertexConsumer consumer = buffers.getBuffer(type);
			for (BlockPos cell : cells)
			{
				if (cell.distToCenterSqr(cam) > RANGE * RANGE)
				{
					continue;
				}
				final int alpha = selectedCells.contains(cell) ? 140 : 70;
				for (Direction side : Direction.values())
				{
					//faces against a neighbouring cell are inside the outline
					if (!cells.contains(cell.relative(side)))
					{
						face(consumer, pose, cell, side, alpha);
					}
				}
			}
			buffers.endBatch(type);
		}
		poseStack.popPose();
	}

	private static void face(VertexConsumer consumer, Matrix4f pose, BlockPos cell, Direction side, int alpha)
	{
		final Vec3 normal = Vec3.atLowerCornerOf(side.getNormal());
		final Vec3 centre = Vec3.atCenterOf(cell).add(normal.scale(0.5 - INSET));
		//two directions across the face
		final Vec3 u = side.getAxis() == Direction.Axis.Y ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
		final Vec3 v = normal.cross(u);
		final double half = 0.5 - INSET;
		final Vec3[] corners = {
				centre.add(u.scale(-half)).add(v.scale(-half)),
				centre.add(u.scale(half)).add(v.scale(-half)),
				centre.add(u.scale(half)).add(v.scale(half)),
				centre.add(u.scale(-half)).add(v.scale(half))};
		final float[][] uv = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
		for (int i = 0; i < 4; i++)
		{
			consumer.addVertex(pose, (float) corners[i].x, (float) corners[i].y, (float) corners[i].z)
					.setColor(245, 242, 238, alpha)
					.setUv(uv[i][0], uv[i][1])
					.setOverlay(OverlayTexture.NO_OVERLAY)
					.setLight(LightTexture.FULL_BRIGHT)
					.setNormal((float) normal.x, (float) normal.y, (float) normal.z);
		}
	}
}
