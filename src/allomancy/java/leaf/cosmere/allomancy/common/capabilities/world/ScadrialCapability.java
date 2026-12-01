/*
 * File updated ~ 23 - 8 - 2026 ~ Leaf
 */

package leaf.cosmere.allomancy.common.capabilities.world;

import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.config.AllomancyConfigs;
import leaf.cosmere.allomancy.common.mists.MistOverride;
import leaf.cosmere.allomancy.common.mists.MistSchedule;
import leaf.cosmere.allomancy.common.network.packets.MistStateMessage;
import leaf.cosmere.allomancy.common.registries.AllomancyAttachments;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Optional;

public class ScadrialCapability implements IScadrial
{
	private static final String OVERRIDE_KEY = "mistOverride";

	final Level level;

	private MistOverride override = MistOverride.NONE;

	//seed from world seed or sync
	private long mistSeed;
	private boolean hasSeed;
	private MistSchedule schedule;
	private double scheduleShare;

	public ScadrialCapability(Level level)
	{
		this.level = level;
	}

	@Nonnull
	public static Optional<IScadrial> get(Level level)
	{
		if (level == null || !isScadrial(level))
		{
			return Optional.empty();
		}
		return Optional.of(level.getData(AllomancyAttachments.SCADRIAL.get()));
	}

	public static boolean isScadrial(Level level)
	{
		//Scadrial is the overworld for now
		return level != null && level.dimension() == Level.OVERWORLD;
	}

	@Override
	public CompoundTag serializeNBT(HolderLookup.Provider provider)
	{
		//seed is not saved
		CompoundTag nbt = new CompoundTag();
		nbt.putByte(OVERRIDE_KEY, (byte) override.ordinal());
		return nbt;
	}

	@Override
	public void deserializeNBT(HolderLookup.Provider provider, CompoundTag nbt)
	{
		override = overrideFrom(nbt.getByte(OVERRIDE_KEY));
	}

	@Nullable
	@Override
	public MistSchedule schedule()
	{
		if (level instanceof ServerLevel serverLevel && !hasSeed)
		{
			mistSeed = MistSchedule.seedFrom(serverLevel.getSeed());
			hasSeed = true;
		}
		if (!hasSeed)
		{
			return null;
		}

		//rebuild when the share changes
		double share = AllomancyConfigs.SERVER.MISTY_SHARE.get();
		if (schedule == null || share != scheduleShare)
		{
			schedule = new MistSchedule(mistSeed, share);
			scheduleShare = share;
		}
		return schedule;
	}

	@Override
	public MistOverride override()
	{
		return override;
	}

	@Override
	public void setOverride(MistOverride override)
	{
		this.override = override;

		if (level instanceof ServerLevel serverLevel)
		{
			Allomancy.packetHandler().sendToAllInWorld(stateMessage(), serverLevel);
		}
	}

	@Override
	public float strengthNow()
	{
		if (!AllomancyConfigs.SERVER.MISTS_ENABLED.get())
		{
			return 0F;
		}
		MistSchedule current = schedule();
		return current == null ? 0F : current.strengthAt(level.getDayTime(), override);
	}

	//server side, join sync
	public MistStateMessage stateMessage()
	{
		schedule();
		return new MistStateMessage(mistSeed, (byte) override.ordinal());
	}

	//client side, from MistStateMessage
	public void applyState(long seed, MistOverride override)
	{
		if (!hasSeed || seed != mistSeed)
		{
			mistSeed = seed;
			hasSeed = true;
			schedule = null;
		}
		this.override = override;
	}

	public static MistOverride overrideFrom(byte id)
	{
		MistOverride[] all = MistOverride.values();
		return id >= 0 && id < all.length ? all[id] : MistOverride.NONE;
	}
}
