/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.capabilities;

import net.minecraft.world.phys.Vec3;
import leaf.cosmere.surgebinding.common.highstorm.HighstormExposure;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.blocks.entities.OathgateLampBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import leaf.cosmere.api.ISpiritwebSubmodule;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.helpers.EffectsHelper;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.client.gui.SpiritwebRegistry;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.items.CapWrapper;
import leaf.cosmere.surgebinding.client.gui.SurgebindingSpiritwebMenu;
import leaf.cosmere.surgebinding.common.capabilities.ideals.RadiantStateManager;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import leaf.cosmere.surgebinding.common.config.SurgebindingServerConfig;
import leaf.cosmere.surgebinding.common.gems.Gems;
import leaf.cosmere.surgebinding.common.investiture.Stormlight;
import leaf.cosmere.surgebinding.common.items.ShardplateCurioItem;
import leaf.cosmere.surgebinding.common.manifestation.SurgeGravitation;
import leaf.cosmere.surgebinding.common.registries.SurgebindingManifestations;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import leaf.cosmere.surgebinding.common.registries.SurgebindingTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.items.wrapper.PlayerInvWrapper;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class SurgebindingSpiritwebSubmodule implements ISpiritwebSubmodule
{

	//stormlight held, in investiture units
	private long stormlightStored = 0L;

	private boolean herald = false;

	//Lashings on ourselves, not saved: gravitation clears the leftover gravity after a relog
	private final List<SurgeGravitation.Lashing> selfLashings = new ArrayList<>();

	//a little ew, I'd rather this in an enum utils, but it's the only place that needs it
	RadiantStateManager idealsManager = new RadiantStateManager();
	private ISpiritweb spiritweb;

	public static SurgebindingSpiritwebSubmodule getSubmodule(ISpiritweb data)
	{
		return (SurgebindingSpiritwebSubmodule) data.getSubmodule(Manifestations.ManifestationTypes.SURGEBINDING);
	}

	public List<SurgeGravitation.Lashing> selfLashings()
	{
		return selfLashings;
	}

	public boolean isHerald()
	{
		return herald;
	}

	public boolean isOathed()
	{
		//boolean anySurges = SurgebindingManifestations.SURGEBINDING_POWERS.values().stream().anyMatch((manifestation -> spiritweb.hasManifestation(manifestation.getManifestation())));
		return idealsManager.getOrder() != null;
	}

	//null until an ideal is sworn
	public Roshar.RadiantOrder getOrder()
	{
		return idealsManager.getOrder();
	}

	public boolean canSurgebind()
	{
		return herald || hasAnySurge();
	}

	public boolean surgesFromHonorblade()
	{
		return !herald && !isOathed() && hasAnySurge();
	}

	private boolean hasAnySurge()
	{
		return spiritweb != null && SurgebindingManifestations.SURGEBINDING_POWERS.values().stream()
				.anyMatch(power -> spiritweb.hasManifestation(power.getManifestation()));
	}

	public int getIdeal()
	{
		return idealsManager.getIdeal();
	}

	@Override
	public void deserialize(ISpiritweb spiritweb)
	{
		this.spiritweb = spiritweb;
		final CompoundTag compoundTag = spiritweb.getCompoundTag();
		stormlightStored = compoundTag.getLong("stored_stormlight");
		idealsManager.deserialize(spiritweb);

		this.herald = compoundTag.contains("herald") && compoundTag.getBoolean("herald");
	}

	@Override
	public void serialize(ISpiritweb spiritweb)
	{
		final CompoundTag compoundTag = spiritweb.getCompoundTag();

		compoundTag.putLong("stored_stormlight", stormlightStored);
		idealsManager.serialize(spiritweb);

		//don't store extra data if we don't need to
		if (herald)
		{
			compoundTag.putBoolean("herald", true);
		}
		else if (compoundTag.contains("herald"))
		{
			compoundTag.remove("herald");
		}
	}


	@Override
	public void tickServer(ISpiritweb spiritweb)
	{
		//a brand new player has nothing saved to load, so this is the first place they get it
		this.spiritweb = spiritweb;
		final LivingEntity livingEntity = spiritweb.getLiving();
		final boolean surgebindingActiveTick = (livingEntity.tickCount + Manifestations.ManifestationTypes.SURGEBINDING.getID()) % 20 == 0;

		SurgeGravitation.tickSelfLashings(spiritweb, this);

		//healing has its own pace, can't wait for the once a second tick
		//no healing through death
		final boolean hurt = livingEntity.isAlive()
				&& livingEntity.getHealth() < livingEntity.getMaxHealth();
		if (hurt && stormlightStored > 0 && livingEntity.tickCount % healInterval() == 0 && canSurgebind())
		{
			passiveHeal(livingEntity);
		}

		if (!surgebindingActiveTick)
		{
			return;
		}
		syncToOwner();
		if (stormlightStored <= 0)
		{
			return;
		}

		if (livingEntity instanceof Player player)
		{
			refillOwnPlate(player, Math.min(stormlightStored, SurgebindingServerConfig.units(SurgebindingConfigs.SERVER.PLATE_LEECH_BEU_PER_SECOND)));
		}

		//tick stormlight
		if (isOathed())
		{
			//being hurt takes priority, healing happens above
			if (livingEntity.getHealth() >= livingEntity.getMaxHealth())
			{
				if (livingEntity.getLastHurtByMob() != null)
				{
					//todo replace with non-vanilla effects
					if (spendStormlight(SurgebindingServerConfig.units(SurgebindingConfigs.SERVER.COMBAT_BUFF_BEU_PER_SECOND), true))
					{
						livingEntity.addEffect(EffectsHelper.getNewEffect(MobEffects.DAMAGE_BOOST, 0));
						livingEntity.addEffect(EffectsHelper.getNewEffect(MobEffects.MOVEMENT_SPEED, 0));
						livingEntity.addEffect(EffectsHelper.getNewEffect(MobEffects.JUMP, 0));
					}
				}
				else if (livingEntity.isUnderWater())
				{
					//todo replace with non-vanilla effects
					if (spendStormlight(SurgebindingServerConfig.units(SurgebindingConfigs.SERVER.WATER_BREATHING_BEU_PER_SECOND), true))
					{
						livingEntity.addEffect(EffectsHelper.getNewEffect(MobEffects.WATER_BREATHING, 0));
					}
				}
				else
				{
					//todo detect better based on what the player is doing? mining means haste,
					//travelling means movement etc. Not sure if that's really feasible though
					//todo replace with non-vanilla effects
					if (spendStormlight(SurgebindingServerConfig.units(SurgebindingConfigs.SERVER.IDLE_BUFF_BEU_PER_SECOND), true))
					{
						livingEntity.addEffect(EffectsHelper.getNewEffect(MobEffects.DIG_SPEED, 0));
						livingEntity.addEffect(EffectsHelper.getNewEffect(MobEffects.MOVEMENT_SPEED, 0));
						livingEntity.addEffect(EffectsHelper.getNewEffect(MobEffects.JUMP, 0));
					}
				}
			}

			//leak from the body
			final double leakBeu = SurgebindingServerConfig.byIdeal(SurgebindingConfigs.SERVER.LEAK_BEU_PER_SECOND_BY_IDEAL, getIdeal());
			adjustStormlight(-Math.min(stormlightStored, InvestitureUnits.fromBeu(leakBeu)), true);
		}

		//special effects for wearing shardplate.
		// now handled in ShardplateCurioItem.

	}

	//heals a half heart, or what's left of one, each time healInterval comes round
	private void passiveHeal(LivingEntity livingEntity)
	{
		final float hp = Math.min(1, livingEntity.getMaxHealth() - livingEntity.getHealth());
		if (spendStormlight(InvestitureUnits.fromBeu(hp * healBeuPerHalfHeart()), true))
		{
			//no particles, they'd spray every heal tick
			livingEntity.setHealth(livingEntity.getHealth() + hp);
		}
	}

	//healing speed level from how much light is held, never past 10
	public int healLevel()
	{
		final double level = SurgebindingServerConfig.at(SurgebindingConfigs.SERVER.HEAL_LEVEL_BY_TIER, regenTier());
		return Math.clamp((int) level, 1, 10);
	}

	//ticks between half hearts, the same curve gold tapping uses
	public int healInterval()
	{
		return Math.max(1, (int) Math.floor(200 * Math.pow(healLevel(), -1.5D)));
	}

	//running low makes healing cost more
	public double healBeuPerHalfHeart()
	{
		final double cost = SurgebindingConfigs.SERVER.HEAL_BEU_PER_HALF_HEART.get();
		final double lowLine = maxStormlight() * SurgebindingConfigs.SERVER.LOW_LIGHT_FRACTION.get();
		return stormlightStored < lowLine
		       ? cost * SurgebindingConfigs.SERVER.LOW_LIGHT_HEAL_COST_MULTIPLIER.get()
		       : cost;
	}

	//how many healing speed tiers the stored amount reaches, 0 below the first
	public int regenTier()
	{
		return tiersReached(SurgebindingConfigs.SERVER.REGEN_TIERS_BEU.get());
	}

	//how many damage resistance tiers the stored amount reaches, 0 below the first
	public int toughnessTier()
	{
		return tiersReached(SurgebindingConfigs.SERVER.TOUGHNESS_TIERS_BEU.get());
	}

	private int tiersReached(List<? extends Number> thresholds)
	{
		int tier = 0;
		for (Number threshold : thresholds)
		{
			if (stormlightStored >= InvestitureUnits.fromBeu(threshold.doubleValue()))
			{
				tier++;
			}
		}
		return tier;
	}

	//share of incoming damage that held light shrugs off
	public double damageResistance()
	{
		if (stormlightStored <= 0)
		{
			return 0;
		}
		return Math.min(1.0, toughnessTier() * SurgebindingConfigs.SERVER.DAMAGE_RESISTANCE_PER_TIER.get());
	}


	@Override
	public void drainInvestiture(ISpiritweb data, double strength)
	{
		//todo drain based on strength
		stormlightStored = (long) (stormlightStored * 0.1);
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public void registerMenu()
	{
		SpiritwebCapability.get(Minecraft.getInstance().player).ifPresent((spiritweb ->
		{
			if (spiritweb.hasManifestationOfType(Manifestations.ManifestationTypes.SURGEBINDING))
			{
				SpiritwebRegistry.getInstance().register(Manifestations.ManifestationTypes.SURGEBINDING, SurgebindingSpiritwebMenu::new);
			}
		}));
	}

	//the most this radiant can hold, set by their ideal
	public long maxStormlight()
	{
		return InvestitureUnits.fromBeu(SurgebindingServerConfig.byIdeal(SurgebindingConfigs.SERVER.MAX_STORMLIGHT_BEU_BY_IDEAL, getIdeal()));
	}

	public long space()
	{
		return Math.max(0L, maxStormlight() - stormlightStored);
	}

	//one press draws in all the light that fits, from the held gem first and then the rest
	//Called by RequestStormlight packet.
	public void requestStormlight()
	{
		final LivingEntity entity = spiritweb.getLiving();

		if (isInHighstorm(entity))
		{
			stormlightStored = maxStormlight();
		}
		else if (entity instanceof Player player)
		{
			ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
			if (Gems.isGem(held))
			{
				drawFrom(held);
			}
			for (ItemStack gem : getGemItems(player))
			{
				if (space() <= 0)
				{
					break;
				}
				drawFrom(gem);
			}
		}
		syncToOwner();
	}

	public boolean investFromHighstorm()
	{
		if (spiritweb == null || !(herald || isOathed() || hasAnySurge()))
		{
			return false;
		}
		stormlightStored = maxStormlight();
		syncToOwner();
		return true;
	}

	private void drawFrom(ItemStack gem)
	{
		stormlightStored += Stormlight.extract(gem, space(), false);
	}

	//one press breathes everything held back out, into the held gem or fabrial, then your own plate, then other gems
	//Called by DispatchStormlight packet.
	public void dispatchStormlight()
	{
		if (spiritweb.getLiving() instanceof Player player)
		{
			if (infuseLookedAtLamp(player) || growLookedAtPlant(player))
			{
				syncToOwner();
				return;
			}
			ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
			if (Stormlight.chargesInHighstorm(held))
			{
				infuse(held);
			}
			refillOwnPlate(player, stormlightStored);
			for (ItemStack gem : getGemItems(player))
			{
				if (stormlightStored <= 0)
				{
					break;
				}
				infuse(gem);
			}
			//nothing left to hold it, so it goes into the air
			adjustStormlight(-stormlightStored, true);
		}
		syncToOwner();
	}

	private boolean infuseLookedAtLamp(Player player)
	{
		HitResult hit = player.pick(player.blockInteractionRange(), 0, false);
		if (hit instanceof BlockHitResult blockHit
				&& player.level().getBlockEntity(blockHit.getBlockPos()) instanceof OathgateLampBlockEntity lamp)
		{
			adjustStormlight(-lamp.infuse(stormlightStored), true);
			return true;
		}
		return false;
	}

	//transfer light into a rosharan plant
	public boolean growLookedAtPlant(Player player)
	{
		if (!(player.level() instanceof ServerLevel level)
				|| !(player.pick(player.blockInteractionRange(), 1, false) instanceof BlockHitResult hit))
		{
			return false;
		}
		final BlockPos pos = hit.getBlockPos();
		final BlockState state = level.getBlockState(pos);
		final long cost = SurgebindingServerConfig.units(SurgebindingConfigs.SERVER.PROGRESSION_BONEMEAL_COST);
		if (!state.is(SurgebindingTags.Blocks.ROSHAR_PLANTS)
				|| !(state.getBlock() instanceof BonemealableBlock plant)
				|| !plant.isValidBonemealTarget(level, pos, state)
				|| !spendStormlight(cost, true))
		{
			return false;
		}
		plant.performBonemeal(level, level.random, pos, state);
		level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, pos, 15);
		return true;
	}

	private void infuse(ItemStack item)
	{
		adjustStormlight(-Stormlight.insert(item, stormlightStored, false), true);
	}

	//the owner's client decides when they can take off, so it needs to know what they hold
	private long lastSynced = -1;

	private void syncToOwner()
	{
		if (spiritweb.getLiving() instanceof ServerPlayer player && stormlightStored != lastSynced)
		{
			lastSynced = stormlightStored;
			spiritweb.syncToClients(player);
		}
	}

	//returns true if a worn plate this radiant owns took light
	private boolean refillOwnPlate(Player player, long breath)
	{
		final ItemStack plate = CuriosApi.getCuriosInventory(player)
				.flatMap(curios -> curios.findFirstCurio(stack -> stack.getItem() instanceof ShardplateCurioItem))
				.map(SlotResult::stack)
				.orElse(ItemStack.EMPTY);
		if (!(plate.getItem() instanceof ShardplateCurioItem plateItem) || plateItem.isFullCharged(plate) || !ShardplateCurioItem.canRechargeFrom(plate, player))
		{
			return false;
		}
		return plateItem.chargeWithRadiant(spiritweb, plate, breath) > 0;
	}

	public static boolean isInHighstorm(Entity entity)
	{
		return isInHighstorm(entity.level(), BlockPos.containing(entity.getEyePosition()), entity.getEyePosition());
	}

	public static boolean isInHighstorm(Level level, BlockPos pos)
	{
		return isInHighstorm(level, pos, Vec3.atCenterOf(pos));
	}

	//in the storm's path and out in the open
	private static boolean isInHighstorm(Level level, BlockPos pos, Vec3 from)
	{
		return RosharCapability.get(level)
				.map(roshar -> roshar.stormAt(pos).inStorm()
						&& HighstormExposure.isExposed(level, from))
				.orElse(false);
	}

	public static List<ItemStack> getGemItems(Player player)
	{
		if (player == null)
		{
			return Collections.emptyList();
		}

		Container acc = new CapWrapper(new PlayerInvWrapper(player.getInventory()));

		List<ItemStack> toReturn = new ArrayList<>(acc.getContainerSize());

		for (int slot = 0; slot < acc.getContainerSize(); slot++)
		{
			ItemStack stackInSlot = acc.getItem(slot);

			if (Gems.isGem(stackInSlot))
			{
				toReturn.add(stackInSlot);
			}
		}
		return toReturn;
	}


	//in investiture units
	public long getStormlight()
	{
		return stormlightStored;
	}

	//using stormlight on an effect, a radiant of a low ideal wastes some of it
	public boolean spendStormlight(long cost, boolean doAdjust)
	{
		return cost <= 0 || adjustStormlight(-stormlightNeededFor(cost), doAdjust);
	}

	public long stormlightNeededFor(long cost)
	{
		return (long) Math.ceil(cost / stormlightEfficiency());
	}

	//what the stored stormlight can pay for once efficiency is counted
	public long effectiveStormlight()
	{
		return (long) Math.floor(getStormlight() * stormlightEfficiency());
	}

	//how many of something costing this much the stored stormlight can pay for
	public long affordable(long cost)
	{
		return cost <= 0 ? Long.MAX_VALUE : effectiveStormlight() / cost;
	}

	public double stormlightEfficiency()
	{
		if (surgesFromHonorblade())
		{
			return SurgebindingConfigs.SERVER.HONORBLADE_EFFICIENCY.get();
		}
		return SurgebindingServerConfig.byIdeal(SurgebindingConfigs.SERVER.EFFICIENCY_BY_IDEAL, getIdeal());
	}

	public boolean adjustStormlight(long amountToAdjust, boolean doAdjust)
	{
		final long newValue = getStormlight() + amountToAdjust;
		if (newValue >= 0)
		{
			if (doAdjust)
			{
				setStormlight(newValue);
			}

			return true;
		}

		return false;
	}

	public void setStormlight(long amount)
	{
		stormlightStored = Math.clamp(amount, 0L, maxStormlight());
	}

	public void onChatMessageReceived(ServerChatEvent event)
	{
		idealsManager.onChatMessageReceived(event);
	}

	public void setHerald(boolean isHerald)
	{
		herald = isHerald;
	}
}
