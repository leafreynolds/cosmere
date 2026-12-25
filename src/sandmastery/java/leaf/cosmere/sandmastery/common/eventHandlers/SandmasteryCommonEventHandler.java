/*
 * File updated ~ 18 - 11 - 2023 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.eventHandlers;

import dev.munebase.gravity_api.api.GravityChangerAPI;
import dev.munebase.gravity_api.util.RotationUtil;
import leaf.cosmere.sandmastery.common.utils.MiscHelper;
import leaf.cosmere.sandmastery.common.utils.RibbonRules;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.commands.SandmasteryCommands;
import leaf.cosmere.sandmastery.common.config.SandmasteryConfigs;
import leaf.cosmere.sandmastery.common.datamaps.HydrationProperties;
import leaf.cosmere.sandmastery.common.datamaps.SandmasteryDataMaps;
import leaf.cosmere.sandmastery.common.diem.DiemIntroduction;
import leaf.cosmere.sandmastery.common.diem.trial.DiemTrials;
import leaf.cosmere.sandmastery.common.diem.trial.OutsideHelp;
import leaf.cosmere.sandmastery.common.diem.trial.TrialScouting;
import leaf.cosmere.sandmastery.common.registries.SandmasteryBlocks;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Sandmastery.MODID)
public class SandmasteryCommonEventHandler
{
	@SubscribeEvent
	public static void registerCommands(RegisterCommandsEvent event)
	{
		SandmasteryCommands.register(event.getDispatcher());
	}

	@SubscribeEvent
	public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event)
	{
		SpiritwebCapability.get(event.getEntity()).ifPresent(spiritweb ->
		{
			SandmasterySpiritwebSubmodule submodule = SandmasterySpiritwebSubmodule.get(spiritweb);
			if (submodule.isPreDiemSave())
			{
				submodule.resetForDiem(spiritweb);
				spiritweb.syncToClients(null);
			}
		});
	}

	@SubscribeEvent
	public static void onPlayerTick(PlayerTickEvent.Post event)
	{
		if (event.getEntity() instanceof ServerPlayer player)
		{
			DiemTrials.tick(player);
			TrialScouting.tick(player);
			DiemIntroduction.tick(player);
		}
	}

	@SubscribeEvent
	public static void onPlayerDeath(LivingDeathEvent event)
	{
		if (event.getEntity() instanceof ServerPlayer player)
		{
			DiemTrials.fail(player, Component.translatable("diem.sandmastery.trial.fail.died"));
		}
	}

	@SubscribeEvent
	public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event)
	{
		if (event.getEntity() instanceof ServerPlayer player)
		{
			DiemTrials.fail(player, Component.translatable("diem.sandmastery.trial.fail.left_area"));
			TrialScouting.stop(player);
			DiemIntroduction.stop(player);
		}
	}

	@SubscribeEvent
	public static void onTeleport(EntityTeleportEvent event)
	{
		if (event.getEntity() instanceof ServerPlayer player)
		{
			DiemTrials.onOutsideHelp(player, "teleport");
		}
	}

	@SubscribeEvent
	public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event)
	{
		boolean masteredSand = event.getPlacedBlock().is(SandmasteryBlocks.TEMPORARY_SAND_BLOCK.getBlock());
		if (event.getEntity() instanceof ServerPlayer player && !masteredSand)
		{
			DiemTrials.onOutsideHelp(player, "placed_block");
		}
	}

	@SubscribeEvent
	public static void onEffectAdded(MobEffectEvent.Added event)
	{
		if (event.getEntity() instanceof ServerPlayer player && OutsideHelp.isBeneficial(event.getEffectInstance()))
		{
			DiemTrials.onOutsideHelp(player, "effects");
		}
	}


	@SubscribeEvent
	public static void onFinishUsingItem(LivingEntityUseItemEvent.Finish event)
	{
		final HydrationProperties hydration = SandmasteryDataMaps.getHydration(event.getItem());
		if (hydration == null)
		{
			return;
		}

		SpiritwebCapability.get(event.getEntity()).ifPresent(spiritweb ->
		{
			SpiritwebCapability data = (SpiritwebCapability) spiritweb;
			SandmasterySpiritwebSubmodule sb = (SandmasterySpiritwebSubmodule) data.getSubmodule(Manifestations.ManifestationTypes.SANDMASTERY);
			if (sb.getHydrationLevel() < SandmasteryConfigs.SERVER.MAX_HYDRATION.get())
			{
				sb.adjustHydration(hydration.amount());
			}
		});
	}

	// the defensive field: ribbons orbiting the master knock projectiles away
	@SubscribeEvent
	public static void onProjectileImpact(ProjectileImpactEvent event)
	{
		final Projectile projectile = event.getProjectile();
		if (projectile.level().isClientSide
				|| !(event.getRayTraceResult() instanceof EntityHitResult hit)
				|| !(hit.getEntity() instanceof LivingEntity target)
				|| projectile.getOwner() == target)
		{
			return;
		}
		SpiritwebCapability.get(target).ifPresent(spiritweb ->
		{
			SandmasterySpiritwebSubmodule submodule = SandmasterySpiritwebSubmodule.get(spiritweb);
			final double speed = projectile.getDeltaMovement().length();
			final double maxSpeed = SandmasteryConfigs.SERVER.MAX_DEFLECT_SPEED.get();
			//a raised shield catches what comes at its front, the rest of the field barely guards while the master holds it
			final boolean shielded = submodule.isShieldRaised() && MiscHelper.inShieldCone(target.getLookAngle(), projectile.getDeltaMovement().reverse());
			final double chance = shielded
			                      ? RibbonRules.deflectChance(2 * submodule.getShieldRibbons(), speed, maxSpeed * 2)
			                      : RibbonRules.deflectChance(submodule.fieldCount(), speed, maxSpeed) * passiveFactor(submodule);
			if (chance <= 0 || target.getRandom().nextDouble() >= chance || !submodule.spend(spiritweb, 1))
			{
				return;
			}
			event.setCanceled(true);
			projectile.setDeltaMovement(projectile.getDeltaMovement().scale(-0.3));
			projectile.hurtMarked = true;
		});
	}

	// the defensive field soaks melee hits, less of the harder ones, and shoves the attacker back
	@SubscribeEvent
	public static void onIncomingDamage(LivingIncomingDamageEvent event)
	{
		final LivingEntity target = event.getEntity();
		final DamageSource source = event.getSource();
		if (target.level().isClientSide
				|| !(source.getDirectEntity() instanceof LivingEntity attacker)
				|| source.getEntity() != attacker
				|| attacker == target
				|| source.is(DamageTypeTags.IS_PROJECTILE))
		{
			return;
		}
		SpiritwebCapability.get(target).ifPresent(spiritweb ->
		{
			SandmasterySpiritwebSubmodule submodule = SandmasterySpiritwebSubmodule.get(spiritweb);
			final boolean shielded = submodule.isShieldRaised() && MiscHelper.inShieldCone(target.getLookAngle(), attacker.position().subtract(target.position()));
			final int field = shielded ? 2 * submodule.getShieldRibbons() : submodule.fieldCount();
			final double maxAbsorb = SandmasteryConfigs.SERVER.MAX_ABSORB.get() * (shielded ? 1.5 : 1);
			final double factor = shielded ? 1 : passiveFactor(submodule);
			final float absorbed = (float) (RibbonRules.meleeAbsorbed(event.getAmount(), field, maxAbsorb) * factor);
			if (absorbed <= 0 || !submodule.spend(spiritweb, absorbed * 0.5))
			{
				return;
			}
			event.setAmount(event.getAmount() - absorbed);
			//knockback() pushes in the attacker's own frame, so give it the direction in that frame
			final Vec3 away = RotationUtil.vecWorldToPlayer(target.position().subtract(attacker.position()), GravityChangerAPI.getGravityDirection(attacker));
			attacker.knockback(0.2 * Math.sqrt(field) * factor, away.x, away.z);
		});
	}

	//holding a shield takes the master's focus off the rest of the field
	private static double passiveFactor(SandmasterySpiritwebSubmodule submodule)
	{
		return submodule.isShieldRaised() ? SandmasteryConfigs.SERVER.SHIELD_PASSIVE_FACTOR.get() : 1;
	}
}
