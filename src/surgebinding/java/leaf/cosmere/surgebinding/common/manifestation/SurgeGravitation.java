/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.manifestation;

import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.surgebinding.common.capabilities.SurgebindingSpiritwebSubmodule;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.HighstormExposure;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.highstorm.StormSample;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import leaf.cosmere.surgebinding.common.config.SurgebindingServerConfig;
import leaf.cosmere.surgebinding.common.registries.SurgebindingManifestations;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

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
		boolean lashing = (entity.isFallFlying() && !hasWorkingElytra(entity))
				|| (entity instanceof Player player && player.getAbilities().flying && !player.isCreative() && !player.isSpectator());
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
						entity.setPos(event.getEntity().getX(), event.getEntity().getY() + 0.1d, event.getEntity().getZ());
						entity.setOnGround(false);
						entity.setJumping(true);

						entity.setDeltaMovement(0, 50, 0);


						entity.hurtMarked = true;
					}
				}
			});
		}
	}

	public static boolean canFly(LivingEntity entity)
	{
		boolean canFly = false;
		var spiritwebCapability = SpiritwebCapability.get(entity);
		if (spiritwebCapability.isPresent() && spiritwebCapability.get() instanceof SpiritwebCapability data)
		{
			canFly = SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.GRAVITATION).get().isActive(data);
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
				Vec3 lookAngle = entity.getLookAngle();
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
