package leaf.cosmere.allomancy.common.mists;

import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.config.AllomancyConfigs;
import dev.munebase.gravity_api.api.GravityChangerAPI;
import dev.munebase.gravity_api.util.RotationUtil;
import leaf.cosmere.allomancy.common.registries.AllomancyItems;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import top.theillusivec4.curios.api.CuriosApi;

//mist combat effects
@EventBusSubscriber(modid = Allomancy.MODID)
public final class MistGameplayEvents
{
	private MistGameplayEvents()
	{
	}

	@SubscribeEvent
	public static void onVisibility(LivingEvent.LivingVisibilityEvent event)
	{
		LivingEntity target = event.getEntity();
		//cheap checks first
		//overworld players only
		if (!(target instanceof Player) || target.level().dimension() != Level.OVERWORLD)
		{
			return;
		}
		double loss = AllomancyConfigs.SERVER.MOB_DETECTION_LOSS.get();
		if (loss <= 0D)
		{
			return;
		}
		event.modifyVisibility(1D - loss * MistField.densityAtEyes(target));
	}

	@SubscribeEvent
	public static void onIncomingDamage(LivingIncomingDamageEvent event)
	{
		onIncomingDamage(event, event.getEntity().getRandom());
	}

	public static void onIncomingDamage(LivingIncomingDamageEvent event, RandomSource random)
	{
		LivingEntity victim = event.getEntity();
		Level level = victim.level();
		if (level.isClientSide || level.dimension() != Level.OVERWORLD)
		{
			return;
		}
		if (!isDirectHit(event.getSource()) || !wearsMistcloak(victim))
		{
			return;
		}
		double chance = AllomancyConfigs.SERVER.MISTCLOAK_DODGE.get();
		if (chance <= 0D)
		{
			return;
		}
		if (random.nextDouble() >= chance * MistField.densityAtEyes(victim))
		{
			return;
		}

		event.setCanceled(true);
		if (level instanceof ServerLevel server)
		{
			//centre and scatter follow the victim's gravity: the scatter is built in the body frame, then turned onto world axes
			final Vec3 centre = victim.getBoundingBox().getCenter();
			final Direction gravity = GravityChangerAPI.getGravityDirection(victim);
			final Vec3 spread = RotationUtil.vecPlayerToWorld(victim.getBbWidth() * 0.5D, victim.getBbHeight() * 0.3D, victim.getBbWidth() * 0.5D, gravity);
			server.sendParticles(
					ParticleTypes.CLOUD,
					centre.x, centre.y, centre.z,
					8,
					Math.abs(spread.x), Math.abs(spread.y), Math.abs(spread.z),
					0.02D);
		}
		level.playSound(null, victim.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.6F, 1F);
	}

	private static boolean wearsMistcloak(LivingEntity victim)
	{
		return CuriosApi.getCuriosInventory(victim)
				.flatMap(curios -> curios.findFirstCurio(AllomancyItems.MISTCLOAK.get()))
				.isPresent();
	}

	//direct blows only
	private static boolean isDirectHit(DamageSource source)
	{
		return source.getDirectEntity() != null
				&& !source.is(DamageTypeTags.BYPASSES_ARMOR)
				&& !source.is(DamageTypeTags.IS_FALL)
				&& !source.is(DamageTypeTags.IS_FIRE)
				&& !source.is(DamageTypeTags.IS_DROWNING)
				&& !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
				&& !source.is(DamageTypes.MAGIC)
				&& !source.is(DamageTypes.INDIRECT_MAGIC);
	}
}
