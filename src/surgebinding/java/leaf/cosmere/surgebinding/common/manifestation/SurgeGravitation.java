/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.manifestation;

import dev.munebase.gravity_api.api.GravityChangerAPI;
import dev.munebase.gravity_api.api.RotationParameters;
import dev.munebase.gravity_api.util.Gravity;
import dev.munebase.gravity_api.util.RotationUtil;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.helpers.LashPose;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.capabilities.SurgebindingSpiritwebSubmodule;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.HighstormExposure;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.highstorm.StormSample;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import leaf.cosmere.surgebinding.common.config.SurgebindingServerConfig;
import leaf.cosmere.surgebinding.common.network.packets.SyncSelfLashings;
import leaf.cosmere.surgebinding.common.registries.SurgebindingManifestations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class SurgeGravitation extends SurgebindingManifestation
{
	public SurgeGravitation(Roshar.Surges surge)
	{
		super(surge);
	}

	//gravitational attraction

	//server side, every tick while active
	@Override
	public boolean tick(ISpiritweb data)
	{
		LivingEntity entity = data.getLiving();
		boolean lashing = SurgebindingConfigs.SERVER.GRAVITATION_LEGACY_FLIGHT.get() && ((entity.isFallFlying() && !hasWorkingElytra(entity))
				|| (entity instanceof Player player && player.getAbilities().flying && !player.isCreative() && !player.isSpectator()));
		if (lashing)
		{
			SurgebindingSpiritwebSubmodule submodule = SurgebindingSpiritwebSubmodule.getSubmodule(data);
			if (!submodule.spendStormlight(SurgebindingServerConfig.units(SurgebindingConfigs.SERVER.GRAVITATION_FLIGHT_BEU_PER_TICK), true))
			{
				//out of light, the lashing ends and the radiant falls
				data.setMode(this, 0);
				if (entity instanceof Player player)
				{
					player.getAbilities().flying = false;
					player.onUpdateAbilities();
				}
			}
		}
		return super.tick(data);
	}

	private static final String LASH_SOURCE = "cosmere:lashed";
	private static final int LASH_PRIORITY = 10;

	public static void onLivingAttackEvent(LivingIncomingDamageEvent event)
	{
		if (event.getSource().getEntity() instanceof Player player && !event.getSource().is(DamageTypeTags.IS_PROJECTILE) && player.getMainHandItem().isEmpty())
		{
			SpiritwebCapability.get(player).ifPresent(iSpiritweb ->
			{
				//windrunners like Szeth could launch enemies into the air to die cruelly by fall damage
				if (iSpiritweb.hasManifestation(SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.GRAVITATION).get()) &&
						SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.GRAVITATION).get().isActive(iSpiritweb))
				{

					SurgebindingSpiritwebSubmodule submodule = (SurgebindingSpiritwebSubmodule) iSpiritweb.getSubmodule(Manifestations.ManifestationTypes.SURGEBINDING);

					if (submodule.spendStormlight(SurgebindingServerConfig.units(SurgebindingConfigs.SERVER.GRAVITATION_LASH_BEU), true))
					{
						final LivingEntity entity = event.getEntity();
						CosmereAPI.logger.info("%s has launched %s into the sky".formatted(player.getName().getString(), entity.getName().getString()));

						entity.stopRiding();
						GravityChangerAPI.addGravity(entity, new Gravity(Direction.UP, LASH_PRIORITY, 1, SurgebindingConfigs.SERVER.GRAVITATION_LASH_TICKS.get(), LASH_SOURCE, keepLook()));
					}
				}
			});
		}
	}


	//a Basic Lashing on yourself: weight 1 is a Full Lashing, 0.5 a Half Lashing
	public record Lashing(Vec3 direction, double weight)
	{
	}

	public enum LashAction
	{
		//new actions go on the end, the packet sends the ordinal
		FULL, HALF, REMOVE_CLOSEST, REMOVE_ALL, REDIRECT
	}

	public static final String SELF_LASH_SOURCE = LashPose.SELF_LASH_SOURCE;
	private static final int SELF_LASH_PRIORITY = 10;

	//keep looking where we were in the world rather than turning with gravity, lashings feel smoother that way
	private static RotationParameters keepLook()
	{
		return new RotationParameters().rotateView(false);
	}

	private static Manifestation gravitation()
	{
		return SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.GRAVITATION).get();
	}

	public static final double DEFAULT_SNAP_DEGREES = 10;

	public static void lashSelf(ISpiritweb data, LashAction action)
	{
		lashSelf(data, action, 0, DEFAULT_SNAP_DEGREES);
	}

	//turn: quarter turns left of where we look, 0 ahead, 1 left, -1 right, 2 straight back
	//snapDegrees comes from the lasher's client config
	public static void lashSelf(ISpiritweb data, LashAction action, int turn, double snapDegrees)
	{
		if (!gravitation().isActive(data))
		{
			return;
		}
		LivingEntity entity = data.getLiving();
		List<Lashing> lashings = SurgebindingSpiritwebSubmodule.getSubmodule(data).selfLashings();
		Vec3 look = entity.getLookAngle();
		Vec3 heading = snapToAxis(switch (turn)
		{
			case 1, -1 -> RotationUtil.viewPlayerToWorld(Vec3.directionFromRotation(0, entity.getYRot() - 90 * turn), entity);
			case 2 -> look.reverse();
			default -> look;
		}, snapDegrees);
		switch (action)
		{
			case FULL, HALF ->
			{
				double weight = action == LashAction.FULL ? 1 : 0.5;
				if (totalWeight(lashings) + weight > SurgebindingConfigs.SERVER.GRAVITATION_MAX_SELF_LASHINGS.get() + 1e-9)
				{
					return;
				}
				lashings.add(new Lashing(heading, weight));
			}
			//swap every lashing for one the same weight in the new direction, as a single gravity change so there's no fall between
			case REDIRECT ->
			{
				double weight = Math.min(Math.max(1, totalWeight(lashings)), SurgebindingConfigs.SERVER.GRAVITATION_MAX_SELF_LASHINGS.get());
				lashings.clear();
				lashings.add(new Lashing(heading, weight));
			}
			case REMOVE_CLOSEST -> lashings.stream()
					.max(Comparator.comparingDouble(lashing -> lashing.direction().dot(look)))
					.ifPresent(lashings::remove);
			case REMOVE_ALL -> lashings.clear();
		}
		applySelfLashings(entity, lashings);
		syncSelfLashings(entity, lashings);
	}

	//the owner's client marks their Lashings on screen
	private static void syncSelfLashings(LivingEntity entity, List<Lashing> lashings)
	{
		if (entity instanceof ServerPlayer player)
		{
			Surgebinding.packetHandler().sendTo(new SyncSelfLashings(List.copyOf(lashings)), player);
		}
	}

	public static Vec3 snapToAxis(Vec3 direction, double snapDegrees)
	{
		Vec3 axis = Vec3.atLowerCornerOf(Direction.getNearest(direction.x, direction.y, direction.z).getNormal());
		return direction.dot(axis) >= Math.cos(Math.toRadians(Mth.clamp(snapDegrees, 0, 45))) ? axis : direction;
	}

	public static double totalWeight(List<Lashing> lashings)
	{
		return lashings.stream().mapToDouble(Lashing::weight).sum();
	}

	//whatever weight isn't lashed somewhere else still falls the usual way, so a Half Lashing up hovers
	public static Vec3 netPull(List<Lashing> lashings, Vec3 usualDown)
	{
		Vec3 pull = usualDown.scale(Math.max(0, 1 - totalWeight(lashings)));
		for (Lashing lashing : lashings)
		{
			pull = pull.add(lashing.direction().scale(lashing.weight()));
		}
		return pull;
	}

	private static void applySelfLashings(LivingEntity entity, List<Lashing> lashings)
	{
		if (lashings.isEmpty())
		{
			removeSelfLashing(entity);
			return;
		}
		Vec3 pull = netPull(lashings, Vec3.atLowerCornerOf(GravityChangerAPI.getDefaultGravityDirection(entity).getNormal()));
		double strength = pull.length();
		//balanced Lashings have no direction of their own, so keep facing the way we were
		boolean hovering = strength < 1e-3;
		Vec3 direction = hovering ? GravityChangerAPI.getGravityVector(entity) : pull;
		GravityChangerAPI.addGravity(entity, new Gravity(direction, SELF_LASH_PRIORITY, hovering ? 0 : strength, -1, SELF_LASH_SOURCE, keepLook()));
	}

	public static boolean hasSelfLashing(LivingEntity entity)
	{
		return LashPose.hasSelfLashing(entity);
	}

	//only takes off our own entry, gravity from commands or other mods stays
	private static void removeSelfLashing(LivingEntity entity)
	{
		if (hasSelfLashing(entity))
		{
			ArrayList<Gravity> kept = new ArrayList<>(GravityChangerAPI.getGravityList(entity));
			kept.removeIf(gravity -> SELF_LASH_SOURCE.equals(gravity.source()));
			GravityChangerAPI.setGravity(entity, kept);
		}
	}

	//server side, every tick, active or not, so Lashings can't outlive the light or the surge
	public static void tickSelfLashings(ISpiritweb data, SurgebindingSpiritwebSubmodule submodule)
	{
		LivingEntity entity = data.getLiving();
		List<Lashing> lashings = submodule.selfLashings();
		if (lashings.isEmpty())
		{
			//Lashings aren't saved, so after a relog or respawn the leftover gravity goes
			removeSelfLashing(entity);
			return;
		}
		if (!hasSelfLashing(entity))
		{
			//something else cleared our gravity, like a command
			lashings.clear();
			syncSelfLashings(entity, lashings);
			return;
		}
		long cost = InvestitureUnits.fromBeu(SurgebindingConfigs.SERVER.GRAVITATION_FLIGHT_BEU_PER_TICK.get() * totalWeight(lashings));
		if (!entity.isAlive() || !gravitation().isActive(data) || !submodule.spendStormlight(cost, true))
		{
			//out of light or the surge let go, the radiant falls
			lashings.clear();
			removeSelfLashing(entity);
			syncSelfLashings(entity, lashings);
		}
	}

	//held light lets a radiant walk away from any landing with half a heart, if they can pay for it
	public static void onLivingDamage(LivingDamageEvent.Pre event)
	{
		LivingEntity entity = event.getEntity();
		float survivable = Math.max(0, entity.getHealth() - 1);
		if (entity.level().isClientSide || !event.getSource().is(DamageTypes.FALL) || event.getNewDamage() <= survivable)
		{
			return;
		}
		SpiritwebCapability.get(entity).ifPresent(data ->
		{
			if (gravitation().isActive(data)
					&& SurgebindingSpiritwebSubmodule.getSubmodule(data).spendStormlight(SurgebindingServerConfig.units(SurgebindingConfigs.SERVER.GRAVITATION_LANDING_BEU), true))
			{
				event.setNewDamage(survivable);
			}
		});
	}

	public static boolean canFly(LivingEntity entity)
	{
		boolean canFly = false;
		var spiritwebCapability = SpiritwebCapability.get(entity);
		if (spiritwebCapability.isPresent() && spiritwebCapability.get() instanceof SpiritwebCapability data)
		{
			//the old elytra style flight is opt in, self Lashings replace it
			canFly = SurgebindingConfigs.SERVER.GRAVITATION_LEGACY_FLIGHT.get() && gravitation().isActive(data);
		}

		if (entity instanceof Player player)
		{
			player.getAbilities().mayfly = player.isCreative() || canFly;
		}

		return canFly;
	}


	//use elytra item instead if they have it
	//todo may need to check the elytra curio that some mods have
	private static boolean hasWorkingElytra(LivingEntity entity)
	{
		return entity.getItemBySlot(EquipmentSlot.CHEST).canElytraFly(entity);
	}

	/**
	 * gravitation version of {@link FireworkRocketEntity#tick()}.
	 */
	public static boolean flyTick(LivingEntity entity)
	{
		if (!entity.isFallFlying() || hasWorkingElytra(entity) || !canFly(entity))
		{
			//if we aren't flying, everything else is irrelevant
			return false;
		}
		else
		{
			var spiritwebCapability = SpiritwebCapability.get(entity);
			if (spiritwebCapability.isPresent() && spiritwebCapability.get() instanceof SpiritwebCapability data)
			{
				Vec3 lookAngle = RotationUtil.vecWorldToPlayer(entity.getLookAngle(), GravityChangerAPI.getGravityDirection(entity));
				Vec3 deltaMovement = entity.getDeltaMovement();
				final Vec3 flown = deltaMovement.add(lookAngle.x * 0.1D + (lookAngle.x * 1.5D - deltaMovement.x) * 0.5D, lookAngle.y * 0.1D + (lookAngle.y * 1.5D - deltaMovement.y) * 0.5D, lookAngle.z * 0.1D + (lookAngle.z * 1.5D - deltaMovement.z) * 0.5D);
				entity.setDeltaMovement(rideStorm(entity, deltaMovement, flown));
				return true;
			}
		}

		return true;
	}

	private static final double CARRY_BLEND = 0.1;

	//the storm carries windrunners flying west
	private static Vec3 rideStorm(LivingEntity entity, Vec3 before, Vec3 flown)
	{
		if (entity.getLookAngle().x >= 0)
		{
			return flown;
		}
		return RosharCapability.get(entity.level()).map(roshar ->
		{
			final Vec3 eye = entity.getEyePosition();
			final StormSample sample = roshar.stormAt(BlockPos.containing(eye));
			if (!sample.inStorm() || !HighstormExposure.isExposed(entity.level(), eye))
			{
				return flown;
			}
			final double cap = SurgebindingConfigs.SERVER.WINDRUNNER_CARRY_CAP.get() / 20.0;
			final double front = HighstormSchedule.frontSpeedPerTick(sample.lap());
			final Vec3 carried = stormCarry(before, front, cap);
			//wind wins when it's faster
			return carried != before && carried.x < flown.x
			       ? new Vec3(carried.x, flown.y, flown.z)
			       : flown;
		}).orElse(flown);
	}

	public static Vec3 stormCarry(Vec3 motion, double frontPerTick, double capPerTick)
	{
		final double target = -Math.min(frontPerTick, capPerTick);
		if (motion.x >= 0 || motion.x <= target)
		{
			return motion;
		}
		return new Vec3(motion.x + (target - motion.x) * CARRY_BLEND, motion.y, motion.z);
	}
}
