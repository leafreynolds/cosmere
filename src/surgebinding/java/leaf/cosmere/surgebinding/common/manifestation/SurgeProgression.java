/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.manifestation;

import dev.munebase.gravity_api.api.GravityChangerAPI;
import dev.munebase.gravity_api.util.RotationUtil;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.surgebinding.common.capabilities.SurgebindingSpiritwebSubmodule;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import leaf.cosmere.surgebinding.common.config.SurgebindingServerConfig;
import leaf.cosmere.surgebinding.common.registries.SurgebindingManifestations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.HashMap;

public class SurgeProgression extends SurgebindingManifestation
{
	public SurgeProgression(Roshar.Surges surge)
	{
		super(surge);
	}

	private static final HashMap<Block, Block> progressionBlockMap = new HashMap<>();


	//alter growth and healing
	public static void onEntityInteract(PlayerInteractEvent.EntityInteract event)
	{
		if (event.getTarget() instanceof LivingEntity eventTarget)
		{
			final float eventTargetHealth = eventTarget.getHealth();
			final float eventTargetMaxHealth = eventTarget.getMaxHealth();
			int healthMissing = Mth.floor(eventTargetMaxHealth - eventTargetHealth);

			//no healing through death
			if (healthMissing > 0 && eventTarget.isAlive())
			{
				SpiritwebCapability.get(event.getEntity()).ifPresent(iSpiritweb ->
				{
					if (iSpiritweb.hasManifestation(SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.PROGRESSION).get()) &&
							SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.PROGRESSION).getManifestation().isActive(iSpiritweb))
					{
						SpiritwebCapability playerSpiritweb = (SpiritwebCapability) iSpiritweb;
						SurgebindingSpiritwebSubmodule submodule = (SurgebindingSpiritwebSubmodule) playerSpiritweb.getSubmodule(Manifestations.ManifestationTypes.SURGEBINDING);

						//a half heart is one point of health
						final long costPerHalfHeart = SurgebindingServerConfig.units(SurgebindingConfigs.SERVER.PROGRESSION_HEAL_COST);
						final long healed = Math.min(healthMissing, submodule.affordable(costPerHalfHeart));
						if (healed > 0 && submodule.spendStormlight(healed * costPerHalfHeart, true))
						{
							heal(eventTarget,
									healed >= healthMissing
									? eventTargetMaxHealth
									: eventTargetHealth + healed);
						}
					}
				});
			}
		}

		if (event.getTarget() instanceof AgeableMob ageableMob && ageableMob.level() instanceof ServerLevel)
		{
			if (ageableMob.isBaby())
			{
				SpiritwebCapability.get(event.getEntity()).ifPresent(iSpiritweb ->
				{
					if (iSpiritweb.hasManifestation(SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.PROGRESSION).get()) &&
							SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.PROGRESSION).getManifestation().isActive(iSpiritweb))
					{
						int ageUpAmount = (int) Math.floor(-(ageableMob.getAge() / 20D) * 0.1);       // get age in seconds, then 10% of that
						SpiritwebCapability playerSpiritweb = (SpiritwebCapability) iSpiritweb;
						SurgebindingSpiritwebSubmodule submodule = (SurgebindingSpiritwebSubmodule) playerSpiritweb.getSubmodule(Manifestations.ManifestationTypes.SURGEBINDING);

						if (submodule.spendStormlight(SurgebindingServerConfig.units(SurgebindingConfigs.SERVER.PROGRESSION_AGE_UP_COST), true))
						{
							ageUp(ageableMob, ageUpAmount);
						}
					}
				});
			}
		}
	}

	public static void heal(LivingEntity livingEntity, float setHealthTo)
	{
		livingEntity.setHealth(setHealthTo);

		if (livingEntity.level() instanceof ServerLevel serverLevel)
		{
			spawnGrowthParticles(serverLevel, livingEntity);
		}

		//this gets very annoying quick
		/*livingEntity.level.playSound(
				(Player) null,
				livingEntity.getX(),
				livingEntity.getY(),
				livingEntity.getZ(),
				SoundEvents.PLAYER_LEVELUP,
				livingEntity.getSoundSource(),
				0.25F,
				1.0F);*/
	}

	private static void spawnGrowthParticles(ServerLevel serverLevel, LivingEntity entity)
	{
		final Vec3 centre = entity.getBoundingBox().getCenter();
		final Vec3 spread = RotationUtil.vecPlayerToWorld(entity.getBbWidth() / 2.0D, entity.getBbHeight() / 2.0D, entity.getBbWidth() / 2.0D, GravityChangerAPI.getGravityDirection(entity));
		serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
				centre.x, centre.y, centre.z,
				20,
				Math.abs(spread.x), Math.abs(spread.y), Math.abs(spread.z),
				0.02D);
	}

	public static void ageUp(AgeableMob ageableMob, int ageUpAmount)
	{
		ageableMob.ageUp(ageUpAmount);

		if (ageableMob.level() instanceof ServerLevel serverLevel)
		{
			spawnGrowthParticles(serverLevel, ageableMob);
		}
	}

	//bonemeal crops
	public static void onBlockInteract(PlayerInteractEvent.RightClickBlock event)
	{
		if (!event.getEntity().getMainHandItem().isEmpty())
		{
			return;
		}

		final BlockPos blockPos = event.getHitVec().getBlockPos();
		final BlockState blockState = event.getLevel().getBlockState(blockPos);
		if (blockState.getBlock() instanceof BonemealableBlock bonemealableBlock)
		{
			//nothing left to grow
			if (!bonemealableBlock.isValidBonemealTarget(event.getLevel(), blockPos, blockState))
			{
				return;
			}
			SpiritwebCapability.get(event.getEntity()).ifPresent(iSpiritweb ->
			{
				if (iSpiritweb.hasManifestation(SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.PROGRESSION).get()) && SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.PROGRESSION).getManifestation().isActive(iSpiritweb))
				{
					SpiritwebCapability playerSpiritweb = (SpiritwebCapability) iSpiritweb;
					SurgebindingSpiritwebSubmodule submodule = (SurgebindingSpiritwebSubmodule) playerSpiritweb.getSubmodule(Manifestations.ManifestationTypes.SURGEBINDING);

					final long bonemealCost = SurgebindingServerConfig.units(SurgebindingConfigs.SERVER.PROGRESSION_BONEMEAL_COST);
					if (submodule.spendStormlight(bonemealCost, true))
					{
						if (event.getLevel() instanceof ServerLevel serverLevel)
						{
							bonemealableBlock.performBonemeal(serverLevel, serverLevel.random, blockPos, blockState);
						}
						else
						{
							BoneMealItem.addGrowthParticles(event.getLevel(), blockPos, 0);
						}
					}
				}
			});
		}
		else
		{
			if (progressionBlockMap.isEmpty())
			{
				progressionBlockMap.put(Blocks.DIRT, Blocks.GRASS_BLOCK);
				progressionBlockMap.put(Blocks.COARSE_DIRT, Blocks.DIRT);
				progressionBlockMap.put(Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE);
				progressionBlockMap.put(Blocks.COBBLESTONE_SLAB, Blocks.MOSSY_COBBLESTONE_SLAB);
				progressionBlockMap.put(Blocks.COBBLESTONE_STAIRS, Blocks.MOSSY_COBBLESTONE_STAIRS);
				progressionBlockMap.put(Blocks.COBBLESTONE_WALL, Blocks.MOSSY_COBBLESTONE_WALL);
			}

			final Block targetBlockType = progressionBlockMap.getOrDefault(blockState.getBlock(), null);

			if (targetBlockType != null)
			{
				SpiritwebCapability.get(event.getEntity()).ifPresent(iSpiritweb ->
				{
					if (iSpiritweb.hasManifestation(SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.PROGRESSION).get()) && SurgebindingManifestations.SURGEBINDING_POWERS.get(Roshar.Surges.PROGRESSION).getManifestation().isActive(iSpiritweb))
					{
						SpiritwebCapability playerSpiritweb = (SpiritwebCapability) iSpiritweb;
						SurgebindingSpiritwebSubmodule submodule = (SurgebindingSpiritwebSubmodule) playerSpiritweb.getSubmodule(Manifestations.ManifestationTypes.SURGEBINDING);

						final long bonemealCost = SurgebindingServerConfig.units(SurgebindingConfigs.SERVER.PROGRESSION_BONEMEAL_COST);
						if (submodule.spendStormlight(bonemealCost, true))
						{
							if (event.getLevel() instanceof ServerLevel)
							{
								BlockState newState = targetBlockType.defaultBlockState();

								// copy over all block properties
								for (Property<?> prop : blockState.getProperties())
								{
									if (newState.hasProperty(prop))
									{
										newState = copyProperty(blockState, newState, prop);
									}
								}

								event.getLevel().setBlock(blockPos, newState, 3);
							}
							else
							{
								BoneMealItem.addGrowthParticles(event.getLevel(), blockPos, 0);
							}
						}
					}
				});
			}
		}
	}

	// forge forums were useful for once
	// borrowed from https://forums.minecraftforge.net/topic/117047-copy-all-property-values-from-one-blockstate-to-another/
	// required because the compiler can't otherwise be sure ? and ? are the same type
	private static <T extends Comparable<T>> BlockState copyProperty(BlockState from, BlockState to, Property<T> property)
	{
		return to.setValue(property, from.getValue(property));
	}
}
