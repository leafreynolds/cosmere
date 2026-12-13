package leaf.cosmere.sandmastery.client.render;

import leaf.cosmere.sandmastery.common.manifestation.MasteryBuilding;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.LevelRenderer;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.helpers.LashPose;
import leaf.cosmere.api.helpers.RotationHelper;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.manifestation.MasteryLaunch;
import leaf.cosmere.sandmastery.common.manifestation.MasteryStrike;
import leaf.cosmere.sandmastery.common.registries.SandmasteryBlocks;
import leaf.cosmere.sandmastery.common.utils.MiscHelper;
import leaf.cosmere.sandmastery.common.utils.RibbonRules;
import leaf.cosmere.sandmastery.common.utils.SandmasteryConstants;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

//draws every nearby master's ribbons, ours and other players' alike, from their synced ribbon state
@EventBusSubscriber(modid = Sandmastery.MODID, value = Dist.CLIENT)
public final class RibbonRenderer
{
	private static final ResourceLocation SAND = Sandmastery.rl("textures/block/glowing_sand.png");
	private static final RenderType RIBBON = RenderType.entityTranslucent(SAND);
	private static final int POINTS = 16;
	private static final Vec3 UP = new Vec3(0, 1, 0);
	private static final double RENDER_RANGE = 64;
	private static final double RIBBON_SHEEN = 0.55;
	//group a rope is shaped by: a power's ordinal, or the orbiting field
	private static final int FIELD = -1;
	private static final Map<Integer, Map<Integer, Rope>> ROPES = new HashMap<>();
	private static long lastNanos = 0;

	private RibbonRenderer()
	{
	}

	@SubscribeEvent
	public static void onRenderLevelStage(RenderLevelStageEvent event)
	{
		final Minecraft mc = Minecraft.getInstance();
		final ClientLevel level = mc.level;
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || level == null)
		{
			return;
		}
		final long nanos = System.nanoTime();
		//how far the ropes catch up with where they should be this frame, the same at any frame rate
		final float dt = lastNanos == 0 ? 0 : Math.min(0.1F, (nanos - lastNanos) / 1.0e9F);
		lastNanos = nanos;

		final float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
		final double time = level.getGameTime() + partial;
		final Camera camera = event.getCamera();
		final Vec3 cam = camera.getPosition();

		final PoseStack poseStack = event.getPoseStack();
		poseStack.pushPose();
		poseStack.translate(-cam.x, -cam.y, -cam.z);
		final MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
		final Matrix4f pose = poseStack.last().pose();
		final List<Drawn> drawn = new ArrayList<>();
		final List<Carried> carried = new ArrayList<>();

		final Set<Integer> seen = new HashSet<>();
		for (Player player : level.players())
		{
			if (player.isInvisible() || player.isSpectator() || player.distanceToSqr(cam) > RENDER_RANGE * RENDER_RANGE)
			{
				continue;
			}
			SpiritwebCapability.get(player).ifPresent(spiritweb ->
			{
				final SandmasterySpiritwebSubmodule ribbons = SandmasterySpiritwebSubmodule.get(spiritweb);
				final Map<Integer, Target> targets = ribbons.ribbonsFormed() ? targetCurves(player, ribbons, time, partial) : Map.of();
				if (targets.isEmpty())
				{
					return;
				}
				seen.add(player.getId());
				final Map<Integer, Rope> ropes = follow(ROPES.computeIfAbsent(player.getId(), id -> new HashMap<>()), targets, dt);
				//in first person our own ribbons right by our eyes would fill the screen
				final boolean ours = player == mc.player && !camera.isDetached();
				final int light = mc.getEntityRenderDispatcher().getPackedLightCoords(player, partial);
				for (Rope rope : ropes.values())
				{
					drawn.add(new Drawn(rope.points, ours, light, rope.widthScale, rope.tabs));
					if (rope.carried != null)
					{
						carried.add(new Carried(rope.points[POINTS - 1], rope.carried));
					}
					shedDust(level, rope.points[POINTS - 1]);
				}
			});
		}

		//pale sand first, then the pearl sheen over the same strips, each as one batch
		for (RenderType type : List.of(RIBBON, PearlRenderType.RIBBON_PEARL))
		{
			final VertexConsumer consumer = buffers.getBuffer(type);
			for (Drawn ribbon : drawn)
			{
				draw(consumer, pose, ribbon, cam, type == PearlRenderType.RIBBON_PEARL ? time : Double.NaN);
			}
			buffers.endBatch(type);
		}
		drawCarried(poseStack, buffers, level, carried, time);
		poseStack.popPose();
		ROPES.keySet().retainAll(seen);
	}

	@SubscribeEvent
	public static void onLevelUnload(LevelEvent.Unload event)
	{
		if (event.getLevel().isClientSide())
		{
			ROPES.clear();
		}
	}

	//blocks the building ribbons are carrying, held at their tips
	private record Carried(Vec3 at, BlockState block)
	{
	}

	private static void drawCarried(PoseStack poseStack, MultiBufferSource.BufferSource buffers, ClientLevel level, List<Carried> carried, double time)
	{
		if (carried.isEmpty())
		{
			return;
		}
		final BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
		for (Carried block : carried)
		{
			poseStack.pushPose();
			poseStack.translate(block.at().x, block.at().y, block.at().z);
			//a slow tumble, so it reads as held by the ribbon rather than placed
			poseStack.mulPose(Axis.YP.rotationDegrees((float) (time * 6 % 360)));
			poseStack.scale(0.6F, 0.6F, 0.6F);
			poseStack.translate(-0.5, -0.5, -0.5);
			blocks.renderSingleBlock(block.block(), poseStack, buffers, LevelRenderer.getLightColor(level, BlockPos.containing(block.at())), OverlayTexture.NO_OVERLAY);
			poseStack.popPose();
		}
		buffers.endBatch();
	}

	private record Drawn(Vec3[] points, boolean skipNearEye, int light, double widthScale, @Nullable Tabs tabs)
	{
	}

	//foothold tabs stick out of the block face, lit from the master's up
	private record Tabs(Vec3 face, Vec3 up)
	{
	}

	//tabs, when set, give the ribbon small foothold tabs sticking out of the face
	private record Target(Vec3[] curve, int group, double widthScale, @Nullable Tabs tabs, @Nullable BlockState carried)
	{
		private Target(Vec3[] curve, int group)
		{
			this(curve, group, 1, null, null);
		}

		private Target(Vec3[] curve, int group, double widthScale, @Nullable Tabs tabs)
		{
			this(curve, group, widthScale, tabs, null);
		}
	}

	private static final class Rope
	{
		private Vec3[] points;
		private int group;
		private double widthScale = 1;
		@Nullable
		private Tabs tabs;
		@Nullable
		private BlockState carried;
	}

	//rope keys stay with the ribbon, so a ribbon flows from the orbit to its power and back instead of the ropes swapping places
	private static int reserveKey(int index)
	{
		return index;
	}

	private static int allocatedKey(Taldain.Mastery mastery, int index)
	{
		return 1000 * (mastery.ordinal() + 1) + index;
	}

	//where each visible ribbon should lie right now, by rope key
	private static Map<Integer, Target> targetCurves(Player player, SandmasterySpiritwebSubmodule ribbons, double time, float partial)
	{
		final Map<Integer, Target> targets = new HashMap<>();
		final Vec3 feet = player.getPosition(partial);
		final float bodyYaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
		final float height = player.getBbHeight();
		//body-frame offsets (+Y up the body) are turned by this, so the ribbons follow the master's gravity as the model does
		final Quaternionf body = RotationHelper.bodyRotation(player, partial);
		final Vec3 up = turn(body, UP);
		final Vec3 right = turn(body, Vec3.directionFromRotation(0, bodyYaw + 90));

		final List<Integer> field = new ArrayList<>();
		int nextReserve = 0;
		for (Taldain.Mastery mastery : SandmasterySpiritwebSubmodule.POWERS)
		{
			final int allocated = ribbons.getAllocated(mastery);
			if (!ribbons.isInUse(mastery))
			{
				for (int k = 0; k < allocated; k++)
				{
					field.add(allocatedKey(mastery, k));
				}
				continue;
			}
			//its own ribbons, then any reserve ribbons the booster lends it
			final List<Integer> keys = new ArrayList<>();
			for (int k = 0; k < allocated; k++)
			{
				keys.add(allocatedKey(mastery, k));
			}
			for (int lent = ribbons.ribbonsFor(mastery) - allocated; lent > 0 && nextReserve < ribbons.getReserve(); lent--)
			{
				keys.add(reserveKey(nextReserve++));
			}
			final double reach = reachFraction(ribbons, mastery, time);
			final Vec3 end = powerTarget(player, ribbons, mastery, feet, body);
			final Vec3 socket = feet.add(turn(body, LashPose.posed(player, partial, RibbonRules.socket(bodyYaw, height, mastery))));
			final int n = keys.size();
			for (int k = 0; k < n; k++)
			{
				final Vec3 spread = right.scale((k - (n - 1) / 2.0) * 0.12);
				targets.put(keys.get(k), switch (mastery)
				{
					case CUSHION -> new Target(cushionCurve(end, feet, body, k, n, time), mastery.ordinal());
					case STAIR ->
					{
						final Tabs tabs = new Tabs(Vec3.atLowerCornerOf(ribbons.getStairFace().getNormal()), up);
						yield new Target(stairCurve(end, tabs, k, n), mastery.ordinal(), 0.35, tabs);
					}
					case SHIELD -> new Target(shieldCurve(feet.add(turn(body, LashPose.posed(player, partial, new Vec3(0, height * 0.7, 0)))), player.getViewVector(partial), body, k, n, time), mastery.ordinal());
					case BUILDING -> buildingTarget(ribbons.getCarry(k), socket.add(spread), end.add(spread), time, time + k * 7);
					case DECOY -> new Target(powerCurve(socket.add(spread), end.add(spread), reach, time + k * 7), mastery.ordinal(), 0.35, null);
					default -> new Target(powerCurve(socket.add(spread), end.add(spread), reach, time + k * 7), mastery.ordinal());
				});
			}
		}
		//reserve the booster didn't lend keeps guarding, unless boosting pulled it all out of the field
		if (!ribbons.isBoosting() || nextReserve == 0)
		{
			for (int j = nextReserve; j < ribbons.getReserve(); j++)
			{
				field.add(0, reserveKey(j));
			}
		}

		//fizzled ribbons are missing from the field until they re-form
		final int shown = Math.max(0, field.size() - ribbons.getFizzled());
		final Vec3 back = feet.add(turn(body, LashPose.posed(player, partial, RibbonRules.socket(bodyYaw, height, Taldain.Mastery.LAUNCH))));
		final Vec3 centre = feet.add(turn(body, LashPose.posed(player, partial, new Vec3(0, height * 0.55, 0))));
		for (int j = 0; j < shown; j++)
		{
			targets.put(field.get(j), new Target(orbitCurve(back, centre, body, j, shown, time), FIELD));
		}
		return targets;
	}

	//a ribbon carrying a block reaches out with it from the shoulder, sets it down as it lands, and coils back for the next.
	//Between blocks it stays coiled; with none carried lately it reaches to where the guide was placed
	private static Target buildingTarget(@Nullable SandmasterySpiritwebSubmodule.Carry carry, Vec3 socket, Vec3 placed, double time, double phase)
	{
		final int group = Taldain.Mastery.BUILDING.ordinal();
		if (carry == null || time >= carry.start() + MasteryBuilding.CARRY_LINGER)
		{
			return new Target(powerCurve(socket, placed, 1, phase), group);
		}
		final Vec3 cell = Vec3.atCenterOf(carry.pos());
		final double out = carry.land() - carry.start();
		final double age = time - carry.start();
		if (age < out)
		{
			return new Target(powerCurve(socket, cell, Mth.smoothstep(age / out), phase), group, 1, null, carry.block());
		}
		final double back = Mth.clamp((age - out) / (MasteryBuilding.CARRY_CYCLE - out), 0, 1);
		return new Target(powerCurve(socket, cell, 1 - Mth.smoothstep(back), phase), group);
	}

	//canon cushioning: a ribbon rises from the sand below and cups the falling master's feet
	private static Vec3[] cushionCurve(Vec3 ground, Vec3 feet, Quaternionf body, int index, int count, double time)
	{
		final Vec3[] curve = new Vec3[POINTS];
		final double angle = index * Math.PI * 2 / count;
		final Vec3 base = RotationHelper.bodyPoint(ground, body, Math.cos(angle) * 0.5, 0, Math.sin(angle) * 0.5);
		final Vec3 cup = RotationHelper.bodyPoint(feet, body, Math.cos(angle) * 0.25, -0.05, Math.sin(angle) * 0.25);
		for (int i = 0; i < POINTS; i++)
		{
			final double along = i / (double) (POINTS - 1);
			final double swirl = angle + along * 1.5 + time * 0.1;
			final double bulge = Math.sin(along * Math.PI) * 0.15;
			curve[i] = RotationHelper.bodyPoint(base.lerp(cup, along), body, Math.cos(swirl) * bulge, 0, Math.sin(swirl) * bulge);
		}
		return curve;
	}

	//a thin ribbon pressed flat up the face of the block stepped onto, from its foot to the top edge
	private static Vec3[] stairCurve(Vec3 topEdge, Tabs tabs, int index, int count)
	{
		final Vec3[] curve = new Vec3[POINTS];
		final Vec3 face = tabs.face();
		final Vec3 across = across(tabs);
		final Vec3 top = topEdge.add(face.scale(0.02)).add(across.scale((index - (count - 1) / 2.0) * 0.2));
		final Vec3 bottom = top.subtract(tabs.up());
		for (int i = 0; i < POINTS; i++)
		{
			final double along = i / (double) (POINTS - 1);
			curve[i] = bottom.lerp(top, along).add(across.scale(Math.sin(along * Math.PI * 2) * 0.08));
		}
		return curve;
	}

	//concentric arcs spinning in a disc before the chest, facing where the master looks
	private static Vec3[] shieldCurve(Vec3 chest, Vec3 look, Quaternionf body, int index, int count, double time)
	{
		final Vec3[] curve = new Vec3[POINTS];
		final Vec3 facing = look.normalize();
		final Vec3 up = turn(body, UP);
		final Vec3 u = Math.abs(facing.dot(up)) > 0.95 ? facing.cross(turn(body, new Vec3(1, 0, 0))).normalize() : facing.cross(up).normalize();
		final Vec3 v = u.cross(facing);
		final Vec3 centre = chest.add(facing);
		final double radius = 0.35 + 0.55 * (index + 1) / count;
		final double spin = time * 0.15 * (index % 2 == 0 ? 1 : -1) + index * 1.3;
		for (int i = 0; i < POINTS; i++)
		{
			//most of the way round, so each ring reads as a ribbon rather than a hoop
			final double angle = spin + i / (double) (POINTS - 1) * Math.PI * 1.7;
			curve[i] = centre.add(u.scale(Math.cos(angle) * radius)).add(v.scale(Math.sin(angle) * radius));
		}
		return curve;
	}

	//how far out an action's ribbons are, 0 coiled at the socket to 1 reaching the target
	private static double reachFraction(SandmasterySpiritwebSubmodule ribbons, Taldain.Mastery mastery, double time)
	{
		final double age = time - ribbons.getActionTick(mastery);
		return switch (mastery)
		{
			case STRIKE -> age < MasteryStrike.EXTEND_TICKS
			               ? age / MasteryStrike.EXTEND_TICKS
			               : Mth.clamp(1 - (age - MasteryStrike.EXTEND_TICKS) / MasteryStrike.EXTEND_TICKS, 0, 1);
			case LAUNCH -> age < 2 ? age / 2 : Mth.clamp(1 - (age - 2) / (MasteryLaunch.ACTION_TICKS - 2), 0, 1);
			//held powers stay reaching while in use
			default -> 1;
		};
	}

	private static Vec3 powerTarget(Player player, SandmasterySpiritwebSubmodule ribbons, Taldain.Mastery mastery, Vec3 feet, Quaternionf body)
	{
		return switch (mastery)
		{
			case STRIKE, LAUNCH, STAIR, WALL, BUILDING, DECOY -> ribbons.getActionTarget(mastery);
			//the shield draws its own disc
			case SHIELD -> feet;
			case PLATFORM -> RotationHelper.bodyPoint(feet, body, 0, -0.9, 0);
			//straight down the body to the top of the ground below
			case CUSHION, ELEVATE -> RotationHelper.bodyPoint(feet, body, 0, -MiscHelper.heightAboveGround(player), 0);
		};
	}

	private static Vec3[] powerCurve(Vec3 socket, Vec3 end, double reach, double phase)
	{
		final Vec3[] curve = new Vec3[POINTS];
		final Vec3 reached = socket.lerp(end, reach);
		for (int i = 0; i < POINTS; i++)
		{
			final double along = i / (double) (POINTS - 1);
			//a little coil that unwinds as the ribbon reaches out
			final double coil = 0.15 * (1 - reach) * along;
			final double angle = along * 9 + phase * 0.2;
			final double wiggle = Math.sin(along * 6 + phase * 0.3) * 0.05 * reach;
			curve[i] = socket.lerp(reached, along).add(Math.cos(angle) * coil + wiggle, Math.sin(angle * 0.5) * coil, Math.sin(angle) * coil - wiggle);
		}
		return curve;
	}

	//rooted at the back, spiralling outwards around the master
	private static Vec3[] orbitCurve(Vec3 back, Vec3 centre, Quaternionf body, int index, int count, double time)
	{
		final Vec3[] curve = new Vec3[POINTS];
		final double phase = index * Math.PI * 2 / count;
		final double tier = (index % 3 - 1) * 0.35;
		for (int i = 0; i < POINTS; i++)
		{
			final double along = i / (double) (POINTS - 1);
			final double angle = phase + time * 0.08 + along * 2.2;
			final double radius = SandmasteryConstants.FIELD_RADIUS * (0.6 + 0.4 * along);
			final Vec3 orbit = RotationHelper.bodyPoint(centre, body, Math.cos(angle) * radius, tier + Math.sin(phase * 2 + time * 0.05 + along * 3) * 0.3, Math.sin(angle) * radius);
			curve[i] = back.lerp(orbit, Mth.smoothstep(Math.min(1, along * 4)));
		}
		return curve;
	}

	//ropes trail toward their target curves, the root stiff and the tip lagging, so ribbons flow when the master moves
	private static Map<Integer, Rope> follow(Map<Integer, Rope> ropes, Map<Integer, Target> targets, float dt)
	{
		ropes.keySet().retainAll(targets.keySet());
		for (Map.Entry<Integer, Target> entry : targets.entrySet())
		{
			final Target target = entry.getValue();
			final Rope rope = ropes.computeIfAbsent(entry.getKey(), key -> new Rope());
			//new ribbons, and ribbons turning into a cushion, grow out from their root instead of popping in
			final boolean growsFromRoot = target.group() == Taldain.Mastery.CUSHION.ordinal() || target.group() == Taldain.Mastery.STAIR.ordinal();
			if (rope.points == null || (rope.group != target.group() && growsFromRoot))
			{
				rope.points = new Vec3[POINTS];
				Arrays.fill(rope.points, target.curve()[0]);
			}
			rope.group = target.group();
			rope.widthScale = target.widthScale();
			rope.tabs = target.tabs();
			rope.carried = target.carried();
			for (int i = 0; i < POINTS; i++)
			{
				final double rate = 40 - 28 * (i / (double) (POINTS - 1));
				rope.points[i] = rope.points[i].lerp(target.curve()[i], 1 - Math.exp(-rate * dt));
			}
		}
		return ropes;
	}

	//time is NaN for the plain sand pass, which is lit evenly. Only the sheen pass reads the twist
	private static void draw(VertexConsumer consumer, Matrix4f pose, Drawn ribbon, Vec3 cam, double time)
	{
		final Vec3[] rope = ribbon.points();
		final boolean skipNearEye = ribbon.skipNearEye();
		final int light = ribbon.light();
		//one width vector per point, along the rope's direction there, so neighbouring segments meet at their joints
		final Vec3[] sides = new Vec3[POINTS];
		final Vec3[] normals = new Vec3[POINTS];
		for (int i = 0; i < POINTS; i++)
		{
			final Vec3 before = rope[Math.max(0, i - 1)];
			final Vec3 after = rope[Math.min(POINTS - 1, i + 1)];
			sides[i] = side(before, after, rope[i], cam, width(i) * ribbon.widthScale());
			normals[i] = Double.isNaN(time) ? UP : twistNormal(after.subtract(before), i / (double) (POINTS - 1), time);
		}
		final double sheen = Double.isNaN(time) ? 1 : RIBBON_SHEEN;
		for (int i = 0; i < POINTS - 1; i++)
		{
			final Vec3 a = rope[i];
			final Vec3 b = rope[i + 1];
			if (skipNearEye && a.distanceToSqr(cam) < 0.36)
			{
				continue;
			}
			final float vA = i / (float) (POINTS - 1);
			final float vB = (i + 1) / (float) (POINTS - 1);
			vertex(consumer, pose, a.add(sides[i]), 0, vA, normals[i], alpha(i, sheen), light);
			vertex(consumer, pose, a.subtract(sides[i]), 1, vA, normals[i], alpha(i, sheen), light);
			vertex(consumer, pose, b.subtract(sides[i + 1]), 1, vB, normals[i + 1], alpha(i + 1, sheen), light);
			vertex(consumer, pose, b.add(sides[i + 1]), 0, vB, normals[i + 1], alpha(i + 1, sheen), light);
		}
		if (ribbon.tabs() != null)
		{
			drawFootholds(consumer, pose, rope, ribbon.tabs(), light, (int) (230 * sheen));
		}
	}

	//small shelves sticking out of the block face, for the stair's footholds
	private static void drawFootholds(VertexConsumer consumer, Matrix4f pose, Vec3[] rope, Tabs tabs, int light, int alpha)
	{
		final Vec3 across = across(tabs).scale(0.12);
		final Vec3 out = tabs.face().scale(0.15);
		final Vec3 up = tabs.up();
		for (int i : new int[]{4, 8, 12})
		{
			final Vec3 at = rope[i];
			vertex(consumer, pose, at.add(across), 0, 0, up, alpha, light);
			vertex(consumer, pose, at.subtract(across), 1, 0, up, alpha, light);
			vertex(consumer, pose, at.subtract(across).add(out), 1, 1, up, alpha, light);
			vertex(consumer, pose, at.add(across).add(out), 0, 1, up, alpha, light);
		}
	}

	//sideways along the stair face. A face lying along the master's up has no sideways, so fall back to world up for it
	private static Vec3 across(Tabs tabs)
	{
		final Vec3 across = tabs.face().cross(tabs.up());
		return (across.lengthSqr() < 1.0e-6 ? tabs.face().cross(UP) : across).normalize();
	}

	//a body-frame direction in world space
	private static Vec3 turn(Quaternionf body, Vec3 local)
	{
		return RotationHelper.bodyPoint(Vec3.ZERO, body, local.x, local.y, local.z);
	}

	//the strip always turns to face the camera, so the sheen reads off a flat ribbon twisting along its length instead
	private static Vec3 twistNormal(Vec3 tangent, double along, double time)
	{
		if (tangent.lengthSqr() < 1.0e-8)
		{
			return new Vec3(0, 1, 0);
		}
		final Vec3 forward = tangent.normalize();
		final Vec3 across = Math.abs(forward.y) > 0.95 ? forward.cross(new Vec3(1, 0, 0)).normalize() : forward.cross(new Vec3(0, 1, 0)).normalize();
		final Vec3 flat = across.cross(forward);
		final double twist = along * Math.PI * 1.5 + time * 0.05;
		return flat.scale(Math.cos(twist)).add(across.scale(Math.sin(twist)));
	}

	//faces the camera, so the flat ribbon always shows its width
	private static Vec3 side(Vec3 before, Vec3 after, Vec3 at, Vec3 cam, double halfWidth)
	{
		final Vec3 cross = after.subtract(before).cross(cam.subtract(at));
		return cross.lengthSqr() < 1.0e-8 ? Vec3.ZERO : cross.normalize().scale(halfWidth);
	}

	private static double width(int i)
	{
		return 0.09 * (1 - 0.7 * i / (POINTS - 1));
	}

	private static int alpha(int i, double strength)
	{
		return (int) (235 * strength * (1 - 0.8 * i / (POINTS - 1)));
	}

	private static void vertex(VertexConsumer consumer, Matrix4f pose, Vec3 at, float u, float v, Vec3 normal, int alpha, int light)
	{
		consumer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z)
				.setColor(245, 242, 238, alpha)
				.setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(light)
				.setNormal((float) normal.x, (float) normal.y, (float) normal.z);
	}

	private static void shedDust(ClientLevel level, Vec3 tip)
	{
		if (level.random.nextFloat() < 0.02F)
		{
			level.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, SandmasteryBlocks.TEMPORARY_SAND_BLOCK.getBlock().defaultBlockState()), tip.x, tip.y, tip.z, 0, 0, 0);
		}
	}
}
