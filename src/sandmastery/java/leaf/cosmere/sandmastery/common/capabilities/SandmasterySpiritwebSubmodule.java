/*
 * File updated ~ 26 - 7 - 2025 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.capabilities;

import leaf.cosmere.api.ISpiritwebSubmodule;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.helpers.CompoundNBTHelper;
import leaf.cosmere.api.helpers.EffectsHelper;
import leaf.cosmere.api.helpers.PlayerHelper;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.client.PowerKeyMappings;
import leaf.cosmere.client.gui.SpiritwebRegistry;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.sandmastery.client.SandmasteryKeybindings;
import leaf.cosmere.sandmastery.client.gui.BuildGuideScreen;
import leaf.cosmere.sandmastery.client.gui.SandmasteryRibbonScreen;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.config.SandmasteryConfigs;
import leaf.cosmere.sandmastery.common.diem.DiemProgression;
import leaf.cosmere.sandmastery.common.diem.DiemRank;
import leaf.cosmere.sandmastery.common.diem.trial.DiemTrials;
import leaf.cosmere.sandmastery.common.investiture.SandCharge;
import leaf.cosmere.sandmastery.common.manifestation.SandmasteryManifestation;
import leaf.cosmere.sandmastery.common.network.packets.SyncMasteryBindsMessage;
import leaf.cosmere.sandmastery.common.network.packets.SyncRibbonsMessage;
import leaf.cosmere.sandmastery.common.registries.SandmasteryAttributes;
import leaf.cosmere.sandmastery.common.registries.SandmasteryBlocks;
import leaf.cosmere.sandmastery.common.registries.SandmasteryEffects;
import leaf.cosmere.sandmastery.common.registries.SandmasteryItems;
import leaf.cosmere.sandmastery.common.registries.SandmasteryManifestations;
import leaf.cosmere.sandmastery.common.utils.BuildGuide;
import leaf.cosmere.sandmastery.common.utils.RibbonRules;
import leaf.cosmere.sandmastery.common.utils.RibbonSand;
import leaf.cosmere.sandmastery.common.utils.SandmasteryConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Block;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public class SandmasterySpiritwebSubmodule implements ISpiritwebSubmodule
{
	public static final Taldain.Mastery[] POWERS = Taldain.Mastery.values();
	//allocation target for ribbons in reserve, the ones that only guard
	public static final int RESERVE = -1;

	private CompoundTag sandmasteryTag = null;
	private int hydrationLevel = SandmasteryConfigs.SERVER.STARTING_HYDRATION.get();
	private int strikeCooldown = 0;
	private int launchCooldown = 0;
	private int launchesSinceLeftGround = 0;
	private int hotkeyFlags = 0;
	//last tick's keys, so a press can be told from a hold
	private int lastHotkeyFlags = 0;

	private int diemRank = DiemRank.UNTESTED;
	private int masteryXp = 0;
	private long trialCooldownUntil = 0;
	private boolean preDiemSave = false;

	// ribbons: dormant ones are whatever is neither in reserve nor allocated
	private int reserve = 0;
	private final int[] allocated = new int[POWERS.length];
	//in InvestitureUnits, the sand charge held by formed ribbons, dormant ones included
	private long ribbonCharge = 0;

	// live state, synced to watchers but not saved
	private int inUseMask = 0;
	private boolean boosting = false;
	private final long[] actionTick = new long[POWERS.length];
	private final Vec3[] actionTarget = new Vec3[POWERS.length];
	//game time each fizzled ribbon re-forms at. Clients only know how many there are
	private final List<Long> fizzledUntil = new ArrayList<>();
	private boolean strikeLive = false;
	private Vec3 strikeFrom = Vec3.ZERO;
	private Vec3 strikeTip = Vec3.ZERO;

	//where the master was last tick, to spot a stair step up, and the face of the block stepped onto
	private Vec3 lastPos = Vec3.ZERO;
	private boolean lastOnGround = false;
	private Direction stairFace = Direction.NORTH;

	private boolean shieldRaised = false;
	private int shieldRibbons = 0;

	//the wall's blocks bottom row first. Not saved: an unrefreshed wall crumbles on its own
	@Nullable
	private List<BlockPos> wall = null;
	private int wallWidth = 0;
	private int wallRows = 0;

	@Nullable
	private UUID decoy = null;

	private BuildGuide.Guide buildGuide = BuildGuide.Guide.EMPTY;
	private int buildingHeldTicks = 0;
	//one block in flight per building ribbon, by ribbon index. Only the server holds the item
	// shortcut: carries aren't saved, so blocks still in flight when the server stops are lost; save them if that bites
	private Carry[] carries = new Carry[0];
	//working out a guide's cells is too slow to do every tick, so they're kept until the guide changes
	@Nullable
	private BuildGuide.Guide cellsFor = null;
	private Set<BlockPos> guideCells = Set.of();
	private Set<BlockPos> guideScaffold = Set.of();

	// fractions of a hydration point and of a tenth of a layer, waiting until they are whole
	private double waterDebt = 0;
	private long xpDebt = 0;
	private boolean stateDirty = false;
	private boolean statsDirty = false;

	public SandmasterySpiritwebSubmodule()
	{
		Arrays.fill(actionTick, -1000L);
		Arrays.fill(actionTarget, Vec3.ZERO);
	}

	public static SandmasterySpiritwebSubmodule get(ISpiritweb data)
	{
		return (SandmasterySpiritwebSubmodule) data.getSubmodule(Manifestations.ManifestationTypes.SANDMASTERY);
	}

	public static SandmasteryManifestation power(Taldain.Mastery mastery)
	{
		return SandmasteryManifestations.SANDMASTERY_POWERS.get(mastery).get();
	}

	@Override
	public void tickClient(ISpiritweb spiritweb)
	{
		//every player's spiritweb ticks on the client, only ours reads the keyboard
		if (spiritweb.getLiving() != Minecraft.getInstance().player)
		{
			return;
		}

		int flags = 0;
		if (spiritweb.hasManifestationOfType(Manifestations.ManifestationTypes.SANDMASTERY))
		{
			flags |= PowerKeyMappings.isDown(SandmasteryKeybindings.SANDMASTERY_ELEVATE) ? SandmasteryConstants.ELEVATE_HOTKEY_FLAG : 0;
			flags |= PowerKeyMappings.isDown(SandmasteryKeybindings.SANDMASTERY_LAUNCH) ? SandmasteryConstants.LAUNCH_HOTKEY_FLAG : 0;
			flags |= PowerKeyMappings.isDown(SandmasteryKeybindings.SANDMASTERY_STRIKE) ? SandmasteryConstants.STRIKE_HOTKEY_FLAG : 0;
			flags |= PowerKeyMappings.isDown(SandmasteryKeybindings.SANDMASTERY_PLATFORM) ? SandmasteryConstants.PLATFORM_HOTKEY_FLAG : 0;
			flags |= PowerKeyMappings.isDown(SandmasteryKeybindings.SANDMASTERY_BOOST) ? SandmasteryConstants.BOOST_HOTKEY_FLAG : 0;
			flags |= PowerKeyMappings.isDown(SandmasteryKeybindings.SANDMASTERY_WALL) ? SandmasteryConstants.WALL_HOTKEY_FLAG : 0;
			flags |= PowerKeyMappings.isDown(SandmasteryKeybindings.SANDMASTERY_SHIELD) ? SandmasteryConstants.SHIELD_HOTKEY_FLAG : 0;
			flags |= PowerKeyMappings.isDown(SandmasteryKeybindings.SANDMASTERY_BUILDING) ? SandmasteryConstants.BUILDING_HOTKEY_FLAG : 0;
			flags |= PowerKeyMappings.isDown(SandmasteryKeybindings.SANDMASTERY_DECOY) ? SandmasteryConstants.DECOY_HOTKEY_FLAG : 0;
		}

		//crouch and press the Building key to edit the build guide
		final int building = SandmasteryConstants.BUILDING_HOTKEY_FLAG;
		if ((flags & building) != 0 && (hotkeyFlags & building) == 0 && spiritweb.getLiving().isCrouching()
				&& spiritweb.hasManifestation(power(Taldain.Mastery.BUILDING)))
		{
			BuildGuideScreen.open();
		}

		if (hotkeyFlags != flags)
		{
			hotkeyFlags = flags;
			Sandmastery.packetHandler().sendToServer(new SyncMasteryBindsMessage(flags));
		}
	}

	@Override
	public void tickServer(ISpiritweb spiritweb)
	{
		final LivingEntity living = spiritweb.getLiving();
		final long now = living.level().getGameTime();
		final int total = getTotalRibbons(living);
		clampToTotal(total);

		launchCooldown = Math.max(0, launchCooldown - 1);
		strikeCooldown = Math.max(0, strikeCooldown - 1);
		if (fizzledUntil.removeIf(reformsAt -> reformsAt <= now))
		{
			stateDirty = true;
		}

		final boolean boost = isHotkeyDown(SandmasteryConstants.BOOST_HOTKEY_FLAG);
		if (boost != boosting)
		{
			boosting = boost;
			stateDirty = true;
		}

		//which powers are working decides the booster split, so ask them all before any of them act
		int mask = 0;
		for (Taldain.Mastery mastery : POWERS)
		{
			if (allocated[mastery.ordinal()] > 0 && power(mastery).isInUse(spiritweb, this, now))
			{
				mask |= 1 << mastery.ordinal();
			}
		}
		if (mask != inUseMask)
		{
			inUseMask = mask;
			stateDirty = true;
		}
		for (Taldain.Mastery mastery : POWERS)
		{
			if (allocated[mastery.ordinal()] > 0)
			{
				power(mastery).tickRibbons(spiritweb, this, ribbonsFor(mastery), now);
			}
			power(mastery).tickAlways(spiritweb, this, now);
		}
		lastHotkeyFlags = hotkeyFlags;

		if (getUsedRibbons() > 0 && living.tickCount % 4 == 0 && ribbonCharge < chargeCapacity(total))
		{
			final long drawn = RibbonSand.draw(living);
			if (drawn > 0)
			{
				ribbonCharge = Math.min(chargeCapacity(total), ribbonCharge + drawn);
				statsDirty = true;
			}
		}

		//offload to tick 19 out of 20
		if ((living.tickCount - 1) % 20 == 0)
		{
			final int upkeep = SandmasteryConfigs.SERVER.RIBBON_UPKEEP.get() * getUsedRibbons();
			if (upkeep > 0)
			{
				adjustHydration(-upkeep, true, spiritweb);
				statsDirty = true;
			}

			//let the spiritweb submodule check for dehydration and handle the effect
			double percentage = (((double) this.getHydrationLevel()) / ((double) SandmasteryConfigs.SERVER.MAX_HYDRATION.get())) * 100;
			if (percentage <= SandmasteryConfigs.SERVER.DEHYDRATION_THRESHOLD.get())
			{
				spiritweb.addEffect(EffectsHelper.getNewEffect(SandmasteryEffects.DEHYDRATED_EFFECT.get(), spiritweb.getLiving(), 1, 33));
			}
		}

		//state changes go out at once, hydration and charge drift a few times a second
		if (stateDirty || (statsDirty && living.tickCount % 10 == 0))
		{
			Sandmastery.packetHandler().sendToTrackingAndSelf(new SyncRibbonsMessage(living.getId(), writeRibbonSync()), living);
			stateDirty = false;
			statsDirty = false;
		}
	}

	@Override
	public void deserialize(ISpiritweb spiritweb)
	{
		final CompoundTag compoundTag = spiritweb.getCompoundTag();
		//save a reference to the tag
		sandmasteryTag = CompoundNBTHelper.getOrCreate(compoundTag, Sandmastery.MODID);
		//unload the player specific fields
		hydrationLevel = sandmasteryTag.getInt(SandmasteryConstants.HYDRATION_TAG);
		strikeCooldown = sandmasteryTag.getInt(SandmasteryConstants.STRIKE_COOLDOWN_TAG);
		launchCooldown = sandmasteryTag.getInt(SandmasteryConstants.LAUNCH_COOLDOWN_TAG);
		launchesSinceLeftGround = sandmasteryTag.getInt(SandmasteryConstants.LAUNCHES_SINCE_FLOOR_TAG);
		preDiemSave = !sandmasteryTag.contains(SandmasteryConstants.DIEM_RANK_TAG);
		diemRank = preDiemSave ? DiemRank.UNTESTED : sandmasteryTag.getInt(SandmasteryConstants.DIEM_RANK_TAG);
		masteryXp = sandmasteryTag.getInt(SandmasteryConstants.MASTERY_XP_TAG);
		trialCooldownUntil = sandmasteryTag.getLong(SandmasteryConstants.TRIAL_COOLDOWN_TAG);
		ribbonCharge = sandmasteryTag.getLong(SandmasteryConstants.RIBBON_CHARGE_TAG);
		buildGuide = BuildGuide.Guide.load(sandmasteryTag.getCompound(SandmasteryConstants.BUILD_GUIDE_TAG));

		if (sandmasteryTag.contains(SandmasteryConstants.RESERVE_TAG))
		{
			reserve = sandmasteryTag.getInt(SandmasteryConstants.RESERVE_TAG);
			final CompoundTag allocations = sandmasteryTag.getCompound(SandmasteryConstants.ALLOCATED_TAG);
			for (Taldain.Mastery mastery : POWERS)
			{
				allocated[mastery.ordinal()] = allocations.getInt(mastery.getName());
			}
		}
		else
		{
			migrateModesToAllocations(spiritweb, compoundTag);
		}
	}

	//before the ribbon rewrite each power's mode was its ribbon count, and strike was called projectile
	private void migrateModesToAllocations(ISpiritweb spiritweb, CompoundTag spiritwebTag)
	{
		final CompoundTag modes = spiritwebTag.getCompound("manifestation_modes");
		for (Taldain.Mastery mastery : POWERS)
		{
			final String name = mastery == Taldain.Mastery.STRIKE ? "projectile" : mastery.getName();
			allocated[mastery.ordinal()] = Math.max(0, modes.getInt(Sandmastery.MODID + ":" + name));
			spiritweb.setMode(power(mastery), 0);
		}
		for (String oldKey : List.of("ribbons_in_use", "hotkeys", "projectile_cooldown"))
		{
			sandmasteryTag.remove(oldKey);
		}
	}

	@Override
	public void serialize(ISpiritweb spiritweb)
	{
		final CompoundTag compoundTag = spiritweb.getCompoundTag();

		if (sandmasteryTag == null)
		{
			sandmasteryTag = CompoundNBTHelper.getOrCreate(compoundTag, Sandmastery.MODID);
		}

		sandmasteryTag.putInt(SandmasteryConstants.HYDRATION_TAG, hydrationLevel);
		sandmasteryTag.putInt(SandmasteryConstants.STRIKE_COOLDOWN_TAG, strikeCooldown);
		sandmasteryTag.putInt(SandmasteryConstants.LAUNCH_COOLDOWN_TAG, launchCooldown);
		sandmasteryTag.putInt(SandmasteryConstants.LAUNCHES_SINCE_FLOOR_TAG, launchesSinceLeftGround);
		sandmasteryTag.putInt(SandmasteryConstants.DIEM_RANK_TAG, diemRank);
		sandmasteryTag.putInt(SandmasteryConstants.MASTERY_XP_TAG, masteryXp);
		sandmasteryTag.putLong(SandmasteryConstants.TRIAL_COOLDOWN_TAG, trialCooldownUntil);
		sandmasteryTag.putInt(SandmasteryConstants.RESERVE_TAG, reserve);
		sandmasteryTag.put(SandmasteryConstants.ALLOCATED_TAG, writeAllocations());
		sandmasteryTag.putLong(SandmasteryConstants.RIBBON_CHARGE_TAG, ribbonCharge);
		sandmasteryTag.put(SandmasteryConstants.BUILD_GUIDE_TAG, buildGuide.save());

		//this shouldn't be necessary, as the spiritweb tag should already have the reference
		//but we are hunting a null ref, so maybe something gets unassigned somewhere
		compoundTag.put(Sandmastery.MODID, sandmasteryTag);
	}

	private CompoundTag writeAllocations()
	{
		final CompoundTag allocations = new CompoundTag();
		for (Taldain.Mastery mastery : POWERS)
		{
			allocations.putInt(mastery.getName(), allocated[mastery.ordinal()]);
		}
		return allocations;
	}

	// what everyone watching this master needs to draw their ribbons, and the master's own HUD
	public CompoundTag writeRibbonSync()
	{
		final CompoundTag tag = new CompoundTag();
		tag.putInt("reserve", reserve);
		tag.put("allocated", writeAllocations());
		tag.putLong("charge", ribbonCharge);
		tag.putInt("hydration", hydrationLevel);
		tag.putInt("in_use", inUseMask);
		tag.putBoolean("boosting", boosting);
		tag.putInt("fizzled", fizzledUntil.size());
		tag.putInt("stair_face", stairFace.get3DDataValue());
		tag.putLongArray("action_tick", actionTick);
		final CompoundTag targets = new CompoundTag();
		for (Taldain.Mastery mastery : POWERS)
		{
			final Vec3 target = actionTarget[mastery.ordinal()];
			final CompoundTag pos = new CompoundTag();
			pos.putDouble("x", target.x);
			pos.putDouble("y", target.y);
			pos.putDouble("z", target.z);
			targets.put(mastery.getName(), pos);
		}
		tag.put("action_target", targets);
		final ListTag carried = new ListTag();
		for (int k = 0; k < carries.length; k++)
		{
			final Carry carry = carries[k];
			if (carry != null)
			{
				final CompoundTag entry = new CompoundTag();
				entry.putInt("ribbon", k);
				entry.putLong("pos", carry.pos().asLong());
				entry.putInt("block", Block.getId(carry.block()));
				entry.putLong("start", carry.start());
				entry.putLong("land", carry.land());
				carried.add(entry);
			}
		}
		tag.put("carries", carried);
		return tag;
	}

	public void readRibbonSync(CompoundTag tag)
	{
		reserve = tag.getInt("reserve");
		final CompoundTag allocations = tag.getCompound("allocated");
		final CompoundTag targets = tag.getCompound("action_target");
		final long[] ticks = tag.getLongArray("action_tick");
		for (Taldain.Mastery mastery : POWERS)
		{
			final int i = mastery.ordinal();
			allocated[i] = allocations.getInt(mastery.getName());
			if (i < ticks.length)
			{
				actionTick[i] = ticks[i];
			}
			final CompoundTag pos = targets.getCompound(mastery.getName());
			actionTarget[i] = new Vec3(pos.getDouble("x"), pos.getDouble("y"), pos.getDouble("z"));
		}
		ribbonCharge = tag.getLong("charge");
		hydrationLevel = tag.getInt("hydration");
		inUseMask = tag.getInt("in_use");
		boosting = tag.getBoolean("boosting");
		fizzledUntil.clear();
		for (int i = 0; i < tag.getInt("fizzled"); i++)
		{
			fizzledUntil.add(Long.MAX_VALUE);
		}
		stairFace = Direction.from3DDataValue(tag.getInt("stair_face"));
		carries = new Carry[0];
		for (Tag entry : tag.getList("carries", Tag.TAG_COMPOUND))
		{
			final CompoundTag carry = (CompoundTag) entry;
			setCarry(carry.getInt("ribbon"), new Carry(BlockPos.of(carry.getLong("pos")), Block.stateById(carry.getInt("block")), ItemStack.EMPTY, carry.getLong("start"), carry.getLong("land")));
		}
	}

	@Override
	public void resetOnDeath(ISpiritweb spiritweb)
	{
		hydrationLevel = SandmasteryConfigs.SERVER.STARTING_HYDRATION.get();
		//the sand in the ribbons falls when the master does
		ribbonCharge = 0;
		wall = null;
	}

	@Override
	public void drainInvestiture(ISpiritweb data, double strength)
	{
		//todo - how should we handle draining sandmastery?
		// we could force it to turn off ribbons?
	}


	public static int getTotalRibbons(LivingEntity living)
	{
		AttributeInstance ribbons = living.getAttribute(SandmasteryAttributes.RIBBONS.getHolder());
		return ribbons == null ? 0 : Math.max(0, (int) ribbons.getValue());
	}

	//ribbons in reserve or allocated, the ones that cost water
	public int getUsedRibbons()
	{
		int used = reserve;
		for (int count : allocated)
		{
			used += count;
		}
		return used;
	}

	public int getReserve()
	{
		return reserve;
	}

	public int getAllocated(Taldain.Mastery mastery)
	{
		return allocated[mastery.ordinal()];
	}

	// target is a power's ordinal or RESERVE. Ribbons come from and go back to the dormant ones
	public void allocate(int target, int delta, int total)
	{
		final int current = target == RESERVE ? reserve : allocated[target];
		final int dormant = Math.max(0, total - getUsedRibbons());
		final int next = Mth.clamp(current + delta, 0, current + dormant);
		if (target == RESERVE)
		{
			reserve = next;
		}
		else
		{
			allocated[target] = next;
		}
		stateDirty = true;
	}

	//overmastery and lost ribbons take from the reserve first, then from the powers
	private void clampToTotal(int total)
	{
		int over = getUsedRibbons() - total;
		if (over <= 0)
		{
			return;
		}
		final int fromReserve = Math.min(over, reserve);
		reserve -= fromReserve;
		over -= fromReserve;
		for (int i = allocated.length - 1; i >= 0 && over > 0; i--)
		{
			final int taken = Math.min(over, allocated[i]);
			allocated[i] -= taken;
			over -= taken;
		}
		stateDirty = true;
	}

	public boolean isInUse(Taldain.Mastery mastery)
	{
		return (inUseMask & (1 << mastery.ordinal())) != 0;
	}

	public boolean isBoosting()
	{
		return boosting;
	}

	public int getFizzled()
	{
		return fizzledUntil.size();
	}

	//allocated ribbons plus this power's booster share while it is in use
	public int ribbonsFor(Taldain.Mastery mastery)
	{
		final int own = allocated[mastery.ordinal()];
		if (!boosting || !isInUse(mastery))
		{
			return own;
		}
		final int pool = Math.max(0, reserve - fizzledUntil.size());
		return own + RibbonRules.boostShare(pool, Integer.bitCount(inUseMask), mastery == mostRecentInUse());
	}

	@Nullable
	private Taldain.Mastery mostRecentInUse()
	{
		Taldain.Mastery latest = null;
		for (Taldain.Mastery mastery : POWERS)
		{
			if (isInUse(mastery) && (latest == null || actionTick[mastery.ordinal()] > actionTick[latest.ordinal()]))
			{
				latest = mastery;
			}
		}
		return latest;
	}

	//ribbons orbiting as the defensive field: the reserve, unless boosting into a power, and allocated ones whose power is idle
	public int fieldCount()
	{
		if (!ribbonsFormed())
		{
			return 0;
		}
		int field = boosting && inUseMask != 0 ? 0 : reserve;
		for (Taldain.Mastery mastery : POWERS)
		{
			if (!isInUse(mastery))
			{
				field += allocated[mastery.ordinal()];
			}
		}
		return Math.max(0, field - fizzledUntil.size());
	}

	public static long chargeCapacity(int totalRibbons)
	{
		return (long) totalRibbons * SandmasteryConfigs.SERVER.CHARGE_PER_RIBBON.get() * SandCharge.UNITS_PER_LAYER;
	}

	public long getRibbonCharge()
	{
		return ribbonCharge;
	}

	//ribbons are made of sand: with none in them they fall apart until more is drawn
	public boolean ribbonsFormed()
	{
		return ribbonCharge > 0;
	}

	public void setRibbonCharge(long ribbonCharge)
	{
		this.ribbonCharge = Math.max(0, ribbonCharge);
		statsDirty = true;
	}

	// pays for an action out of the ribbons' charge; water follows the sand used. False if the ribbons are too dry
	public boolean spend(ISpiritweb data, double effort)
	{
		final long cost = Math.round(effort * InvestitureUnits.fromBeu(SandmasteryConfigs.SERVER.SAND_PER_EFFORT.get()));
		final LivingEntity living = data.getLiving();
		if (cost > ribbonCharge)
		{
			if (living.tickCount % 10 == 0)
			{
				living.level().playSound(null, living.blockPosition(), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 0.6F, 0.6F);
			}
			return false;
		}
		ribbonCharge -= cost;
		statsDirty = true;

		waterDebt += cost * SandmasteryConstants.CHARGE_PER_SAND_LAYER / (double) SandCharge.UNITS_PER_LAYER * SandmasteryConfigs.SERVER.HYDRATION_COST_MULTIPLIER.get();
		final int water = (int) waterDebt;
		waterDebt -= water;
		if (water > 0)
		{
			adjustHydration(-water, true, data);
		}

		xpDebt += cost;
		final int tenths = SandCharge.toLayerTenths(xpDebt);
		if (tenths > 0)
		{
			xpDebt -= (long) tenths * SandCharge.UNITS_PER_LAYER / SandmasteryConstants.CHARGE_PER_SAND_LAYER;
			DiemProgression.addPracticeXp(data, tenths);
			if (living instanceof ServerPlayer serverPlayer)
			{
				DiemTrials.onSandSpent(serverPlayer, tenths);
			}
		}
		return true;
	}

	// a ribbon knocked out by another master's: its sand falls and it re-forms after a while
	public void fizzle(LivingEntity living, Vec3 at)
	{
		fizzledUntil.add(living.level().getGameTime() + SandmasteryConfigs.SERVER.FIZZLE_REFORM_TICKS.get());
		ribbonCharge = Math.max(0, ribbonCharge - (long) SandmasteryConfigs.SERVER.CHARGE_PER_RIBBON.get() * SandCharge.UNITS_PER_LAYER);
		if (living.level() instanceof ServerLevel level)
		{
			level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, SandmasteryBlocks.TEMPORARY_SAND_BLOCK.getBlock().defaultBlockState()), at.x, at.y, at.z, 24, 0.3, 0.3, 0.3, 0.05);
		}
		stateDirty = true;
	}

	public long getActionTick(Taldain.Mastery mastery)
	{
		return actionTick[mastery.ordinal()];
	}

	public Vec3 getActionTarget(Taldain.Mastery mastery)
	{
		return actionTarget[mastery.ordinal()];
	}

	// a one-off action watchers should see, sent straight away
	public void markAction(Taldain.Mastery mastery, long now, Vec3 target)
	{
		actionTick[mastery.ordinal()] = now;
		actionTarget[mastery.ordinal()] = target;
		stateDirty = true;
	}

	// a held power still working this tick: only orders the booster leftover, watchers follow the in use flag
	public void touch(Taldain.Mastery mastery, long now)
	{
		actionTick[mastery.ordinal()] = now;
	}

	public Vec3 getLastPos()
	{
		return lastPos;
	}

	public boolean wasOnGround()
	{
		return lastOnGround;
	}

	public void rememberPosition(Vec3 pos, boolean onGround)
	{
		lastPos = pos;
		lastOnGround = onGround;
	}

	public Direction getStairFace()
	{
		return stairFace;
	}

	public void setStairFace(Direction face)
	{
		stairFace = face;
	}

	public boolean isShieldRaised()
	{
		return shieldRaised;
	}

	public int getShieldRibbons()
	{
		return shieldRibbons;
	}

	public void setShield(boolean raised, int ribbons)
	{
		shieldRaised = raised;
		shieldRibbons = raised ? ribbons : 0;
	}

	public boolean hasWall()
	{
		return wall != null;
	}

	@Nullable
	public List<BlockPos> getWall()
	{
		return wall;
	}

	public int getWallWidth()
	{
		return wallWidth;
	}

	public int getWallRows()
	{
		return wallRows;
	}

	public void setWall(@Nullable List<BlockPos> blocks, int width)
	{
		wall = blocks;
		wallWidth = width;
		wallRows = 0;
		stateDirty = true;
	}

	public void addWallRow()
	{
		wallRows++;
	}

	@Nullable
	public UUID getDecoy()
	{
		return decoy;
	}

	public void setDecoy(@Nullable UUID decoy)
	{
		this.decoy = decoy;
	}

	public BuildGuide.Guide getBuildGuide()
	{
		return buildGuide;
	}

	public void setBuildGuide(BuildGuide.Guide guide)
	{
		buildGuide = guide;
	}

	public Set<BlockPos> getGuideCells()
	{
		refreshGuideCells();
		return guideCells;
	}

	public Set<BlockPos> getGuideScaffold()
	{
		refreshGuideCells();
		return guideScaffold;
	}

	private void refreshGuideCells()
	{
		if (cellsFor != buildGuide)
		{
			cellsFor = buildGuide;
			guideCells = BuildGuide.cells(buildGuide.parts());
			guideScaffold = BuildGuide.scaffold(buildGuide.parts());
		}
	}

	// a block a ribbon is carrying out from the offhand: it lands, and is placed, at the land tick
	public record Carry(BlockPos pos, BlockState block, ItemStack item, long start, long land)
	{
	}

	@Nullable
	public Carry getCarry(int ribbon)
	{
		return ribbon < carries.length ? carries[ribbon] : null;
	}

	public int carrySlots()
	{
		return carries.length;
	}

	public void setCarry(int ribbon, @Nullable Carry carry)
	{
		if (ribbon >= carries.length)
		{
			carries = Arrays.copyOf(carries, ribbon + 1);
		}
		carries[ribbon] = carry;
		stateDirty = true;
	}

	public int getBuildingHeldTicks()
	{
		return buildingHeldTicks;
	}

	public void setBuildingHeldTicks(int ticks)
	{
		buildingHeldTicks = ticks;
	}

	public boolean isStrikeLive()
	{
		return strikeLive;
	}

	public Vec3 getStrikeFrom()
	{
		return strikeFrom;
	}

	public Vec3 getStrikeTip()
	{
		return strikeTip;
	}

	public void startStrike(Vec3 from)
	{
		strikeLive = true;
		strikeFrom = from;
		strikeTip = from;
	}

	public void setStrikeTip(Vec3 tip)
	{
		strikeTip = tip;
	}

	//stopped short: the ribbon pulls back from where it was stopped
	public void endStrike(long now, int extendTicks)
	{
		strikeLive = false;
		markAction(Taldain.Mastery.STRIKE, now - extendTicks, strikeTip);
	}


	public boolean isHotkeyDown(int flag)
	{
		return (hotkeyFlags & flag) != 0;
	}

	//true only on the tick the key went down
	public boolean wasPressed(int flag)
	{
		return isHotkeyDown(flag) && (lastHotkeyFlags & flag) == 0;
	}

	public void updateFlags(int flags)
	{
		this.hotkeyFlags = flags;
	}

	public boolean strikeReady()
	{
		return strikeCooldown <= 0;
	}

	public void setStrikeCooldown(int cooldown)
	{
		strikeCooldown = cooldown;
	}

	public boolean launchReady()
	{
		return launchCooldown <= 0;
	}

	public void setLaunchCooldown(int cooldown)
	{
		launchCooldown = cooldown;
	}

	public void addLaunch()
	{
		launchesSinceLeftGround += 1;
	}

	public int getLaunches()
	{
		return launchesSinceLeftGround;
	}

	public void resetLaunches()
	{
		launchesSinceLeftGround = 0;
	}


	@Override
	public void GiveStartingItem(Player player)
	{
		if (SandmasteryConfigs.SERVER.GIVE_QIDO_ON_FIRST_LOGIN.get())
		{
			Random r = new Random();
			ItemStack qido = SandmasteryItems.QIDO_ITEM.asItem().getFilledQido(r.nextFloat());
			PlayerHelper.addItem(player, qido);
		}
	}

	@Override
	public void GiveStartingItem(Player player, Manifestation manifestation)
	{
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public void registerMenu()
	{
		SpiritwebCapability.get(Minecraft.getInstance().player).ifPresent(spiritweb ->
		{
			if (spiritweb.hasManifestationOfType(Manifestations.ManifestationTypes.SANDMASTERY))
			{
				SpiritwebRegistry.getInstance().register(Manifestations.ManifestationTypes.SANDMASTERY, SandmasteryRibbonScreen::new);
			}
		});
	}

	@Override
	public List<Holder<Attribute>> getPowers()
	{
		return List.of(SandmasteryAttributes.RIBBONS.getHolder());
	}

	@Nullable
	public DiemRank getDiemRank()
	{
		return DiemRank.byId(diemRank);
	}

	public void setDiemRank(@Nullable DiemRank rank)
	{
		diemRank = rank == null ? DiemRank.UNTESTED : rank.ordinal();
	}

	public boolean isPreDiemSave()
	{
		return preDiemSave;
	}

	// pre-Diem saves had random ribbons: back to untested with no ribbons, overmastery, allocations or formed sand
	public void resetForDiem(ISpiritweb spiritweb)
	{
		AttributeInstance ribbons = spiritweb.getLiving().getAttribute(SandmasteryAttributes.RIBBONS.getHolder());
		if (ribbons != null)
		{
			ribbons.setBaseValue(0);
			ribbons.removeModifier(SandmasteryAttributes.OVERMASTERY_ID);
			ribbons.removeModifier(SandmasteryAttributes.OVERMASTERY_SECONDARY_ID);
		}
		for (var power : SandmasteryManifestations.SANDMASTERY_POWERS.values())
		{
			spiritweb.setMode(power.get(), 0);
		}
		reserve = 0;
		Arrays.fill(allocated, 0);
		ribbonCharge = 0;
		diemRank = DiemRank.UNTESTED;
		masteryXp = 0;
		preDiemSave = false;
	}

	public int getMasteryXp()
	{
		return masteryXp;
	}

	public void setMasteryXp(int masteryXp)
	{
		this.masteryXp = Math.max(0, masteryXp);
	}

	public long getTrialCooldownUntil()
	{
		return trialCooldownUntil;
	}

	public void setTrialCooldownUntil(long gameTime)
	{
		trialCooldownUntil = gameTime;
	}

	// ribbons that count for Diem ranks: the base plus permanent overmastery gains, but not the temporary overmastered lockout
	public static int getRankRibbons(LivingEntity living)
	{
		AttributeInstance ribbons = living.getAttribute(SandmasteryAttributes.RIBBONS.getHolder());
		if (ribbons == null)
		{
			return 0;
		}
		double total = ribbons.getBaseValue();
		for (ResourceLocation id : List.of(SandmasteryAttributes.OVERMASTERY_ID, SandmasteryAttributes.OVERMASTERY_SECONDARY_ID))
		{
			AttributeModifier modifier = ribbons.getModifier(id);
			if (modifier != null)
			{
				total += modifier.amount();
			}
		}
		return (int) total;
	}


	public int getHydrationLevel()
	{
		return hydrationLevel;
	}

	public void adjustHydration(int amountToAdjust, boolean allowOvermastery, ISpiritweb data)
	{
		int hydration = getHydrationLevel();
		final int newHydrationValue = hydration + amountToAdjust;
		hydrationLevel = Mth.clamp(newHydrationValue, 0, SandmasteryConfigs.SERVER.MAX_HYDRATION.get());

		if (allowOvermastery && newHydrationValue < 0)
		{
			overmaster(data);
		}
	}

	public void adjustHydration(int amountToAdjust)
	{
		int hydration = hydrationLevel;
		hydrationLevel = Mth.clamp(hydration + amountToAdjust, 0, SandmasteryConfigs.SERVER.MAX_HYDRATION.get());
	}

	private static void overmaster(ISpiritweb data)
	{
		final LivingEntity living = data.getLiving();
		AttributeInstance availableRibbons = living.getAttribute(SandmasteryAttributes.RIBBONS.getHolder());

		if (availableRibbons == null)
		{
			return;
		}

		int ribbons = (int) availableRibbons.getBaseValue();
		int gainedRibbons;

		if (availableRibbons.getModifier(SandmasteryAttributes.OVERMASTERY_ID) == null)
		{
			if (ribbons < 5)
			{
				gainedRibbons = 3;
			}
			else if (ribbons < 10)
			{
				gainedRibbons = 4;
			}
			else if (ribbons < 15)
			{
				gainedRibbons = 5;
			}
			else
			{
				gainedRibbons = 6;
			}

			final AttributeModifier overmasteryAttributeModifier = getOvermasteryAttributeModifier(gainedRibbons, SandmasteryAttributes.OVERMASTERY_ID);

			availableRibbons.addPermanentModifier(overmasteryAttributeModifier);
		}
		else if (availableRibbons.getModifier(SandmasteryAttributes.OVERMASTERY_SECONDARY_ID) == null)
		{
			if (ribbons < 5)
			{
				gainedRibbons = 1;
			}
			else if (ribbons < 10)
			{
				gainedRibbons = 2;
			}
			else if (ribbons < 15)
			{
				gainedRibbons = 3;
			}
			else
			{
				gainedRibbons = 4;
			}

			final AttributeModifier overmasteryAttributeModifier = getOvermasteryAttributeModifier(gainedRibbons, SandmasteryAttributes.OVERMASTERY_SECONDARY_ID);
			availableRibbons.addPermanentModifier(overmasteryAttributeModifier);
		}

		//damage and disable powers regardless
		//todo replace dryout
		living.hurt(living.damageSources().dryOut(), 10F);
		data.addEffect(EffectsHelper.getNewEffect(SandmasteryEffects.OVERMASTERED_EFFECT.get(), living, 1, SandmasteryConfigs.SERVER.OVERMASTERY_DURATION.get() * 20 * 60)); //  * 20 * 60 to convert minutes to ticks
	}

	@NotNull
	private static AttributeModifier getOvermasteryAttributeModifier(int gainedRibbons, ResourceLocation id)
	{
		return new AttributeModifier(
				id,
				gainedRibbons,
				AttributeModifier.Operation.ADD_VALUE
		);
	}
}
