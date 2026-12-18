package leaf.cosmere.surgebinding.common.highstorm;

import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.surgebinding.common.capabilities.SurgebindingSpiritwebSubmodule;
import leaf.cosmere.surgebinding.common.capabilities.world.IRoshar;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDamageTypes;
import leaf.cosmere.surgebinding.common.registries.SurgebindingTags;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

//what the storm does to anyone caught outside
public final class HighstormEffects
{
	public static final int CHECK_TICKS = 10;
	public static final int DEBRIS_TICKS = 40;

	//blocks a tick added each check
	private static final double PUSH = 0.08;
	private static final double WALL_PUSH = 0.8;
	private static final float WALL_DAMAGE = 4;
	private static final float DEBRIS_DAMAGE = 2;
	//caught in a chasm flood is a death sentence
	private static final double FLOOD_PUSH = 0.25;
	private static final float FLOOD_DAMAGE = 2;

	private static final Map<LivingEntity, StormPhase> FELT = new WeakHashMap<>();

	private HighstormEffects()
	{
	}

	public static boolean checkTick(LivingEntity entity)
	{
		return (entity.tickCount + entity.getId()) % CHECK_TICKS == 0;
	}

	public static boolean debrisTick(LivingEntity entity)
	{
		return (entity.tickCount + entity.getId()) % DEBRIS_TICKS == 0;
	}

	public static void apply(LivingEntity entity, IRoshar roshar, boolean debris)
	{
		final Vec3 eye = entity.getEyePosition();
		final BlockPos at = BlockPos.containing(eye);
		final StormSample sample = roshar.stormAt(at);
		if (floods(sample) && !isExempt(entity) && StormShelter.inFloodedChasm(entity.level(), at))
		{
			flood(entity);
		}
		if (!sample.inStorm() || !HighstormExposure.isExposed(entity.level(), eye))
		{
			FELT.remove(entity);
			return;
		}
		final StormPhase felt = FELT.put(entity, sample.phase());

		fillFromStorm(entity);
		if (isExempt(entity) || roshar.inCalmTop(at))
		{
			return;
		}
		final double intensity = roshar.intensity(at);
		if (intensity <= 0)
		{
			return;
		}

		final boolean wallHit = sample.phase() == StormPhase.STORMWALL
				&& felt != StormPhase.STORMWALL;
		final double push = (wallHit ? WALL_PUSH : PUSH) * intensity
				* SurgebindingConfigs.SERVER.HIGHSTORM_KNOCKBACK_SCALE.get();
		entity.setDeltaMovement(entity.getDeltaMovement().add(-push, 0, 0));
		entity.hasImpulse = true;
		entity.hurtMarked = true;

		float damage = (wallHit ? WALL_DAMAGE : 0) + (debris ? DEBRIS_DAMAGE : 0);
		damage *= (float) (intensity * SurgebindingConfigs.SERVER.HIGHSTORM_DAMAGE_SCALE.get());
		if (damage > 0)
		{
			final Vec3 east = entity.position().add(1, 0, 0);
			entity.hurt(SurgebindingDamageTypes.source(entity.level(), SurgebindingDamageTypes.HIGHSTORM, east), damage);
		}
	}

	private static boolean floods(StormSample sample)
	{
		return sample.inStorm() && sample.phase() != StormPhase.RIDDENS;
	}

	//walls don't shelter from floodwater
	private static void flood(LivingEntity entity)
	{
		final double push = FLOOD_PUSH * SurgebindingConfigs.SERVER.HIGHSTORM_KNOCKBACK_SCALE.get();
		entity.setDeltaMovement(entity.getDeltaMovement().add(-push, 0, 0));
		entity.hasImpulse = true;
		entity.hurtMarked = true;
		if (entity.canBreatheUnderwater() || entity.hasEffect(MobEffects.WATER_BREATHING))
		{
			return;
		}
		final float damage = (float) (FLOOD_DAMAGE * SurgebindingConfigs.SERVER.HIGHSTORM_DAMAGE_SCALE.get());
		if (damage > 0)
		{
			entity.hurt(entity.damageSources().drown(), damage);
		}
	}

	private static void fillFromStorm(LivingEntity entity)
	{
		SpiritwebCapability.get(entity).ifPresent(spiritweb ->
		{
			final SurgebindingSpiritwebSubmodule submodule = SurgebindingSpiritwebSubmodule.getSubmodule(spiritweb);
			if (submodule != null)
			{
				submodule.investFromHighstorm();
			}
		});
	}

	public static boolean isExempt(LivingEntity entity)
	{
		if (entity instanceof Player player)
		{
			return player.isCreative() || player.isSpectator();
		}
		return entity.getType().is(SurgebindingTags.EntityTypes.HIGHSTORM_IMMUNE)
				|| entity.hasCustomName()
				|| entity instanceof AbstractVillager
				|| (entity instanceof OwnableEntity pet && pet.getOwnerUUID() != null)
				|| (entity instanceof Leashable leashed && leashed.isLeashed());
	}
}
