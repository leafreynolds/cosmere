/*
 * File created ~ 23 - 12 - 2026 ~ Leaf
 */

package leaf.cosmere.allomancy.common.utils;

import dev.munebase.gravity_api.api.GravityChangerAPI;
import dev.munebase.gravity_api.util.RotationUtil;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import leaf.cosmere.allomancy.client.AllomancyKeybindings;
import leaf.cosmere.allomancy.client.metalScanning.BlockScanResult;
import leaf.cosmere.allomancy.client.metalScanning.IronSteelLinesThread;
import leaf.cosmere.allomancy.client.metalScanning.ScanResult;
import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.capabilities.AllomancySpiritwebSubmodule;
import leaf.cosmere.allomancy.common.config.AllomancyConfigs;
import leaf.cosmere.allomancy.common.manifestation.AllomancyIronSteel;
import leaf.cosmere.allomancy.common.network.packets.PlayerShootProjectileMessage;
import leaf.cosmere.allomancy.common.network.packets.SyncSteelFlightMessage;
import leaf.cosmere.allomancy.common.registries.AllomancyManifestations;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.math.VectorHelper;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.client.PowerKeyMappings;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.registry.CosmereAttachmentsRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SteelFlightHelper
{
	public static final int FULL_CONTROL_ANCHOR_COUNT = 3;
	public static final int MAX_SYNCED_ANCHORS = 32;
	public static final double COIN_BALANCE_REFERENCE_DISTANCE = 2.0D;
	private static final double STRAIGHT_UP_DEADZONE = 0.5D;
	private static final double MIN_VERTICAL_OFFSET = 0.1D;
	private static final double CONE_EDGE_INSET = 0.95D;
	private static final double EPSILON_SQR = 1.0E-8D;

	private static final int DOUBLE_TAP_WINDOW_TICKS = 7;
	private static final double SYNC_VEC_EPSILON_SQR = 1.0E-4D;

	private static boolean flightModeActive = false;
	private static boolean prevJumpDown = false;
	private static int jumpTapTimer = 0;
	private static boolean waitForAirborne = false;

	private static boolean lastSentActive = false;
	private static boolean lastSentPushing = false;
	private static Vec3 lastSentDesiredDir = Vec3.ZERO;
	private static List<Vec3> lastSentBlockAnchors = Collections.emptyList();
	private static List<Integer> lastSentEntityAnchors = Collections.emptyList();
	private static int lastSentWeight = 1;

	private SteelFlightHelper()
	{
	}

	public static Vec3 computeDesiredDirection(float yRot, Direction gravity, boolean forward, boolean backward, boolean left, boolean right, boolean up)
	{
		int fwd = (forward ? 1 : 0) - (backward ? 1 : 0);
		int strafe = (right ? 1 : 0) - (left ? 1 : 0);
		int vert = up ? 1 : 0;

		if (fwd == 0 && strafe == 0 && vert == 0)
		{
			return Vec3.ZERO;
		}

		Vec3 localForward = Vec3.directionFromRotation(0F, yRot);
		Vec3 localRight = Vec3.directionFromRotation(0F, yRot + 90F);
		Vec3 localDesired = localForward.scale(fwd).add(localRight.scale(strafe)).add(0D, vert, 0D);

		Vec3 worldDesired = RotationUtil.vecPlayerToWorld(localDesired, gravity);
		return worldDesired.lengthSqr() > EPSILON_SQR ? worldDesired.normalize() : Vec3.ZERO;
	}

	public static boolean isInPushCone(Vec3 playerCenter, Vec3 anchorPos, Vec3 desiredDir, double maxRange, double cosHalfAngle)
	{
		if (desiredDir.lengthSqr() <= EPSILON_SQR || maxRange <= 0D)
		{
			return false;
		}

		Vec3 toAnchor = anchorPos.subtract(playerCenter);
		double distSqr = toAnchor.lengthSqr();
		if (distSqr <= EPSILON_SQR || distSqr > maxRange * maxRange)
		{
			return false;
		}

		// push direction vector
		double invDist = 1.0D / Math.sqrt(distSqr);
		Vec3 pushDir = toAnchor.scale(-invDist);
		return pushDir.dot(desiredDir) >= cosHalfAngle;
	}

	public static Vec3 computeThrustDirection(Vec3 playerCenter, Vec3 desiredDir, Direction gravity, List<Vec3> anchorPositions, double maxRange)
	{
		if (anchorPositions.isEmpty() || desiredDir.lengthSqr() <= EPSILON_SQR || maxRange <= 0D)
		{
			return Vec3.ZERO;
		}

		Vec3 unitDesired = desiredDir.normalize();
		if (anchorPositions.size() >= FULL_CONTROL_ANCHOR_COUNT)
		{
			return unitDesired;
		}

		Vec3 combinedDir = accumulateWeightedPush(playerCenter, gravity, anchorPositions, maxRange);
		if (combinedDir.lengthSqr() <= EPSILON_SQR)
		{
			return Vec3.ZERO;
		}

		Vec3 thrustDir = combinedDir.normalize();
		return thrustDir.dot(unitDesired) > 0.0D ? thrustDir : Vec3.ZERO;
	}

	public static Vec3 computeBalancingCoinDropDirection(Vec3 playerCenter, Vec3 desiredDir, Direction gravity, List<Vec3> anchorPositions, double maxRange, double cosHalfAngle)
	{
		if (desiredDir.lengthSqr() <= EPSILON_SQR || maxRange <= 0D)
		{
			return Vec3.ZERO;
		}

		Vec3 unitDesired = desiredDir.normalize();
		if (anchorPositions.isEmpty() || anchorPositions.size() >= FULL_CONTROL_ANCHOR_COUNT)
		{
			return unitDesired.scale(-1.0D);
		}

		Vec3 existingPush = accumulateWeightedPush(playerCenter, gravity, anchorPositions, maxRange);
		Vec3 lateralDrift = existingPush.subtract(unitDesired.scale(existingPush.dot(unitDesired)));
		if (lateralDrift.lengthSqr() <= EPSILON_SQR)
		{
			return unitDesired.scale(-1.0D);
		}

		double refDist = Math.min(COIN_BALANCE_REFERENCE_DISTANCE, maxRange * 0.25D);
		double coinWeight = distanceFalloff(refDist, maxRange);
		if (coinWeight <= EPSILON_SQR)
		{
			return unitDesired.scale(-1.0D);
		}

		// coin evens out the push to match desired direction
		Vec3 neededPerp = lateralDrift.scale(-1.0D / coinWeight);
		double maxSin = Math.sqrt(Math.max(0.0D, 1.0D - cosHalfAngle * cosHalfAngle)) * CONE_EDGE_INSET;
		double perpLen = neededPerp.length();
		if (perpLen > maxSin && perpLen > EPSILON_SQR)
		{
			neededPerp = neededPerp.scale(maxSin / perpLen);
		}

		double forwardComp = Math.sqrt(Math.max(0.0D, 1.0D - neededPerp.lengthSqr()));
		Vec3 coinPushDir = unitDesired.scale(forwardComp).add(neededPerp).normalize();
		return coinPushDir.scale(-1.0D);
	}

	private static Vec3 accumulateWeightedPush(Vec3 playerCenter, Direction gravity, List<Vec3> anchorPositions, double maxRange)
	{
		Vec3 combinedDir = Vec3.ZERO;
		for (Vec3 anchorPos : anchorPositions)
		{
			Vec3 away = playerCenter.subtract(anchorPos);
			double distSqr = away.lengthSqr();
			if (distSqr <= EPSILON_SQR)
			{
				continue;
			}

			double distWeight = distanceFalloff(Math.sqrt(distSqr), maxRange);
			if (distWeight <= 0D)
			{
				continue;
			}

			Vec3 localAway = RotationUtil.vecWorldToPlayer(away, gravity);

			// if in .5 block margin above anchor, go straight up
			if (Math.abs(localAway.y) > MIN_VERTICAL_OFFSET
					&& Math.abs(localAway.x) < STRAIGHT_UP_DEADZONE
					&& Math.abs(localAway.z) < STRAIGHT_UP_DEADZONE)
			{
				away = RotationUtil.vecPlayerToWorld(new Vec3(0D, localAway.y, 0D), gravity);
			}

			double lenSqr = away.lengthSqr();
			if (lenSqr > EPSILON_SQR)
			{
				combinedDir = combinedDir.add(away.scale(distWeight / Math.sqrt(lenSqr)));
			}
		}
		return combinedDir;
	}

	public static double distanceFalloff(double distance, double maxRange)
	{
		if (maxRange <= 0D || distance >= maxRange)
		{
			return 0D;
		}
		return Mth.clamp(1.0D - (distance / maxRange), 0.0D, 1.0D);
	}

	public static boolean isFlightAnchorEntity(Entity entity)
	{
		if (entity == null || !entity.isAlive() || entity.isSpectator() || entity instanceof ItemEntity)
		{
			return false;
		}
		return AllomancyIronSteel.entityContainsMetal(entity);
	}

	public static double cosConeHalfAngle(double degrees)
	{
		return Math.cos(Math.toRadians(Mth.clamp(degrees, 1.0D, 89.0D)));
	}

	public static boolean isFinite(Vec3 vec)
	{
		return vec != null
				&& Double.isFinite(vec.x)
				&& Double.isFinite(vec.y)
				&& Double.isFinite(vec.z);
	}

	public static boolean isFlightActive(Player player)
	{
		if (player == null)
		{
			return false;
		}
		if (player.level().isClientSide)
		{
			return flightModeActive;
		}
		return SpiritwebCapability.get(player)
				.map(AllomancySpiritwebSubmodule::getSubmodule)
				.map(AllomancySpiritwebSubmodule::isSteelFlightActive)
				.orElse(false);
	}

	public static void applyFlightVelocity(LivingEntity living, Vec3 thrustDir, int weight)
	{
		double baseAccel = AllomancyConfigs.SERVER.STEEL_PUSH_ACCELERATION.get();
		double adjustedWeight = AllomancyIronSteel.getAdjustedWeight(weight);

		Vec3 currentWorldVel = GravityChangerAPI.getWorldVelocity(living);
		Vec3 nextWorldVel = VectorHelper.ClampMagnitude(
				currentWorldVel.add(thrustDir.scale(baseAccel * adjustedWeight)),
				(float) adjustedWeight);

		living.stopRiding();
		GravityChangerAPI.setWorldVelocity(living, nextWorldVel);
	}

	@OnlyIn(Dist.CLIENT)
	public static boolean isClientActive()
	{
		return flightModeActive;
	}

	@OnlyIn(Dist.CLIENT)
	public static PlayerShootProjectileMessage createCoinShootMessage()
	{
		if (!flightModeActive)
		{
			return new PlayerShootProjectileMessage();
		}

		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		Level level = mc.level;
		if (player == null || level == null || !player.hasData(CosmereAttachmentsRegistry.SPIRITWEB))
		{
			return new PlayerShootProjectileMessage();
		}

		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElse(null);
		if (spiritweb == null)
		{
			return new PlayerShootProjectileMessage();
		}

		AllomancyIronSteel steel = (AllomancyIronSteel) AllomancyManifestations.ALLOMANCY_POWERS.get(Metals.MetalType.STEEL).get();
		int range = steel.getRange(spiritweb);
		if (range <= 0)
		{
			return new PlayerShootProjectileMessage();
		}

		Options options = mc.options;
		Direction gravity = GravityChangerAPI.getGravityDirection(player);
		Vec3 desiredDir = computeDesiredDirection(
				player.getYRot(),
				gravity,
				options.keyUp.isDown(),
				options.keyDown.isDown(),
				options.keyLeft.isDown(),
				options.keyRight.isDown(),
				options.keyJump.isDown());

		if (desiredDir.lengthSqr() <= EPSILON_SQR)
		{
			return new PlayerShootProjectileMessage();
		}

		double cosHalfAngle = cosConeHalfAngle(AllomancyConfigs.SERVER.STEEL_FLIGHT_CONE_ANGLE.get());
		Vec3 playerCenter = player.getBoundingBox().getCenter();
		ScanResult scanResult = IronSteelLinesThread.getInstance().requestScanResult();

		List<Vec3> anchorPositions = gatherConeAnchorPositions(level, scanResult, playerCenter, desiredDir, range, cosHalfAngle);
		Vec3 dropDir = computeBalancingCoinDropDirection(playerCenter, desiredDir, gravity, anchorPositions, range, cosHalfAngle);
		if (dropDir.lengthSqr() <= EPSILON_SQR)
		{
			return new PlayerShootProjectileMessage();
		}

		return new PlayerShootProjectileMessage(true, dropDir);
	}

	@OnlyIn(Dist.CLIENT)
	private static List<Vec3> gatherConeAnchorPositions(Level level, ScanResult scanResult, Vec3 playerCenter, Vec3 desiredDir, double range, double cosHalfAngle)
	{
		List<Vec3> anchors = new ArrayList<>();

		for (BlockScanResult cluster : scanResult.clusterResults)
		{
			if (!cluster.isRoot())
			{
				continue;
			}
			Vec3 center = cluster.getPosition();
			if (isInPushCone(playerCenter, center, desiredDir, range, cosHalfAngle))
			{
				anchors.add(center);
				if (anchors.size() >= FULL_CONTROL_ANCHOR_COUNT)
				{
					return anchors;
				}
			}
		}

		IntOpenHashSet seenEntityIds = new IntOpenHashSet();
		gatherEntityAnchorPositions(level, scanResult.foundFullEntities, seenEntityIds, playerCenter, desiredDir, range, cosHalfAngle, anchors);
		if (anchors.size() >= FULL_CONTROL_ANCHOR_COUNT)
		{
			return anchors;
		}
		gatherEntityAnchorPositions(level, scanResult.foundEquipmentEntities, seenEntityIds, playerCenter, desiredDir, range, cosHalfAngle, anchors);
		return anchors;
	}

	@OnlyIn(Dist.CLIENT)
	private static void gatherEntityAnchorPositions(Level level, List<ScanResult.EntityScanResult> entries, IntOpenHashSet seenEntityIds, Vec3 playerCenter, Vec3 desiredDir, double range, double cosHalfAngle, List<Vec3> anchors)
	{
		for (ScanResult.EntityScanResult entry : entries)
		{
			if (anchors.size() >= FULL_CONTROL_ANCHOR_COUNT)
			{
				return;
			}
			int entityId = entry.entityId();
			if (!seenEntityIds.add(entityId))
			{
				continue;
			}
			Entity entity = level.getEntity(entityId);
			if (!isFlightAnchorEntity(entity))
			{
				continue;
			}
			Vec3 entityCenter = entity.getBoundingBox().getCenter();
			if (isInPushCone(playerCenter, entityCenter, desiredDir, range, cosHalfAngle))
			{
				anchors.add(entityCenter);
			}
		}
	}

	@OnlyIn(Dist.CLIENT)
	public static void resetClient()
	{
		flightModeActive = false;
		prevJumpDown = false;
		jumpTapTimer = 0;
		waitForAirborne = false;
		clearLastSent();
	}

	@OnlyIn(Dist.CLIENT)
	public static void deactivateClient(boolean notifyServer)
	{
		if (!flightModeActive && !lastSentActive && !lastSentPushing)
		{
			return;
		}
		flightModeActive = false;
		waitForAirborne = false;
		if (notifyServer)
		{
			sendIfChanged(false, false, Vec3.ZERO, Collections.emptyList(), Collections.emptyList(), 1);
		}
		else
		{
			clearLastSent();
		}
	}

	@OnlyIn(Dist.CLIENT)
	public static void onClientTick(Minecraft mc)
	{
		if (mc.isPaused())
		{
			return;
		}

		LocalPlayer player = mc.player;
		Level level = mc.level;
		if (player == null || level == null || !player.hasData(CosmereAttachmentsRegistry.SPIRITWEB))
		{
			resetClient();
			return;
		}

		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElse(null);
		if (spiritweb == null)
		{
			resetClient();
			return;
		}

		AllomancyIronSteel steel = (AllomancyIronSteel) AllomancyManifestations.ALLOMANCY_POWERS.get(Metals.MetalType.STEEL).get();
		boolean steelBurning = steel.isActive(spiritweb) && steel.isAllomanticBurn(spiritweb);
		boolean canUseFlight = steelBurning
				&& player.isAlive()
				&& !player.isSpectator()
				&& !player.isPassenger()
				&& !player.getAbilities().flying;

		if (!canUseFlight)
		{
			deactivateClient(true);
			jumpTapTimer = 0;
			prevJumpDown = mc.screen == null && mc.options.keyJump.isDown();
			return;
		}

		Options options = mc.options;
		boolean screenOpen = mc.screen != null;
		boolean jumpDown = !screenOpen && options.keyJump.isDown();
		boolean jumpPressed = jumpDown && !prevJumpDown;
		prevJumpDown = jumpDown;

		if (jumpTapTimer > 0)
		{
			jumpTapTimer--;
		}

		if (jumpPressed)
		{
			if (jumpTapTimer > 0)
			{
				jumpTapTimer = 0;
				if (flightModeActive)
				{
					deactivateClient(true);
				}
				else
				{
					flightModeActive = true;
					waitForAirborne = player.onGround();
				}
			}
			else
			{
				jumpTapTimer = DOUBLE_TAP_WINDOW_TICKS;
			}
		}

		if (!flightModeActive)
		{
			return;
		}

		// Auto-exit once the player touches the ground after having been airborne
		if (waitForAirborne)
		{
			if (!player.onGround())
			{
				waitForAirborne = false;
			}
		}
		else if (player.onGround())
		{
			deactivateClient(true);
			return;
		}

		int range = steel.getRange(spiritweb);
		if (range <= 0)
		{
			deactivateClient(true);
			return;
		}

		// make sure that background scanner always has a range
		IronSteelLinesThread.getInstance().setScanRange(range);

		boolean pushKeyDown = !screenOpen && PowerKeyMappings.isDown(AllomancyKeybindings.ALLOMANCY_STEEL_PUSH);
		if (!pushKeyDown)
		{
			sendIfChanged(true, false, Vec3.ZERO, Collections.emptyList(), Collections.emptyList(), 1);
			return;
		}

		Direction gravity = GravityChangerAPI.getGravityDirection(player);
		Vec3 desiredDir = computeDesiredDirection(
				player.getYRot(),
				gravity,
				options.keyUp.isDown(),
				options.keyDown.isDown(),
				options.keyLeft.isDown(),
				options.keyRight.isDown(),
				options.keyJump.isDown());

		if (desiredDir.lengthSqr() <= EPSILON_SQR)
		{
			sendIfChanged(true, false, Vec3.ZERO, Collections.emptyList(), Collections.emptyList(), 1);
			return;
		}

		double cosHalfAngle = cosConeHalfAngle(AllomancyConfigs.SERVER.STEEL_FLIGHT_CONE_ANGLE.get());
		Vec3 playerCenter = player.getBoundingBox().getCenter();
		ScanResult scanResult = IronSteelLinesThread.getInstance().requestScanResult();

		List<Vec3> syncedBlockAnchors = new ArrayList<>();
		List<Integer> syncedEntityAnchors = new ArrayList<>();
		List<Vec3> allAnchorPositions = new ArrayList<>();
		double weightedTotal = 0D;

		for (BlockScanResult cluster : scanResult.clusterResults)
		{
			if (!cluster.isRoot())
			{
				continue;
			}
			Vec3 center = cluster.getPosition();
			if (isInPushCone(playerCenter, center, desiredDir, range, cosHalfAngle))
			{
				syncedBlockAnchors.add(center);
				allAnchorPositions.add(center);
				double distWeight = distanceFalloff(playerCenter.distanceTo(center), range);
				weightedTotal += Math.max(1, cluster.getBlocks().size()) * distWeight;
				if (syncedBlockAnchors.size() >= MAX_SYNCED_ANCHORS)
				{
					break;
				}
			}
		}

		IntOpenHashSet seenEntityIds = new IntOpenHashSet();
		weightedTotal += collectEntityAnchors(
				level,
				scanResult.foundFullEntities,
				seenEntityIds,
				playerCenter,
				desiredDir,
				range,
				cosHalfAngle,
				syncedEntityAnchors,
				allAnchorPositions);
		weightedTotal += collectEntityAnchors(
				level,
				scanResult.foundEquipmentEntities,
				seenEntityIds,
				playerCenter,
				desiredDir,
				range,
				cosHalfAngle,
				syncedEntityAnchors,
				allAnchorPositions);

		int finalWeight = Math.max(1, (int) Math.round(weightedTotal));

		if (!allAnchorPositions.isEmpty())
		{
			Vec3 thrustDir = computeThrustDirection(
					playerCenter,
					desiredDir,
					gravity,
					allAnchorPositions,
					range);
			if (thrustDir.lengthSqr() > EPSILON_SQR)
			{
				applyFlightVelocity(player, thrustDir, finalWeight);
			}
			sendIfChanged(true, true, desiredDir, syncedBlockAnchors, syncedEntityAnchors, finalWeight);
		}
		else
		{
			sendIfChanged(true, false, Vec3.ZERO, Collections.emptyList(), Collections.emptyList(), 1);
		}
	}

	@OnlyIn(Dist.CLIENT)
	private static double collectEntityAnchors(Level level, List<ScanResult.EntityScanResult> entries, IntOpenHashSet seenEntityIds, Vec3 playerCenter, Vec3 desiredDir, double range, double cosHalfAngle, List<Integer> syncedEntityAnchors, List<Vec3> allAnchorPositions)
	{
		double weightedEntities = 0D;
		for (ScanResult.EntityScanResult entry : entries)
		{
			if (syncedEntityAnchors.size() >= MAX_SYNCED_ANCHORS)
			{
				return weightedEntities;
			}
			int entityId = entry.entityId();
			if (!seenEntityIds.add(entityId))
			{
				continue;
			}
			Entity entity = level.getEntity(entityId);
			if (!isFlightAnchorEntity(entity))
			{
				continue;
			}
			Vec3 entityCenter = entity.getBoundingBox().getCenter();
			if (isInPushCone(playerCenter, entityCenter, desiredDir, range, cosHalfAngle))
			{
				syncedEntityAnchors.add(entityId);
				allAnchorPositions.add(entityCenter);
				weightedEntities += distanceFalloff(playerCenter.distanceTo(entityCenter), range);
			}
		}
		return weightedEntities;
	}

	@OnlyIn(Dist.CLIENT)
	private static void sendIfChanged(
			boolean active,
			boolean pushing,
			Vec3 desiredDir,
			List<Vec3> blockAnchors,
			List<Integer> entityAnchors,
			int weight)
	{
		if (Minecraft.getInstance().getConnection() == null)
		{
			clearLastSent();
			return;
		}

		boolean changed = active != lastSentActive
				|| pushing != lastSentPushing
				|| weight != lastSentWeight
				|| desiredDir.distanceToSqr(lastSentDesiredDir) > SYNC_VEC_EPSILON_SQR
				|| !anchorsEqual(blockAnchors, lastSentBlockAnchors)
				|| !entityAnchors.equals(lastSentEntityAnchors);

		if (!changed)
		{
			return;
		}

		lastSentActive = active;
		lastSentPushing = pushing;
		lastSentDesiredDir = desiredDir;
		lastSentBlockAnchors = List.copyOf(blockAnchors);
		lastSentEntityAnchors = List.copyOf(entityAnchors);
		lastSentWeight = weight;

		Allomancy.packetHandler().sendToServer(new SyncSteelFlightMessage(
				active,
				pushing,
				desiredDir,
				lastSentBlockAnchors,
				lastSentEntityAnchors,
				weight));
	}

	private static boolean anchorsEqual(List<Vec3> a, List<Vec3> b)
	{
		if (a.size() != b.size())
		{
			return false;
		}
		for (int i = 0; i < a.size(); i++)
		{
			if (a.get(i).distanceToSqr(b.get(i)) > SYNC_VEC_EPSILON_SQR)
			{
				return false;
			}
		}
		return true;
	}

	private static void clearLastSent()
	{
		lastSentActive = false;
		lastSentPushing = false;
		lastSentDesiredDir = Vec3.ZERO;
		lastSentBlockAnchors = Collections.emptyList();
		lastSentEntityAnchors = Collections.emptyList();
		lastSentWeight = 1;
	}
}
