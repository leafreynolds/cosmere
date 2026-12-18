/*
 * File updated ~ 23 - 8 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.capabilities.world;

import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSettings;
import leaf.cosmere.surgebinding.common.highstorm.RosharTime;
import leaf.cosmere.surgebinding.common.highstorm.StormPhase;
import leaf.cosmere.surgebinding.common.highstorm.StormSample;
import leaf.cosmere.surgebinding.common.highstorm.StormShelter;
import leaf.cosmere.surgebinding.common.registries.SurgebindingAttachments;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Optional;

public class RosharCapability implements IRoshar
{
	private static final String ROSHAR_TICKS = "roshar_ticks";
	private static final String STORM_OFFSET = "storm_offset";

	//full strength this far above the ground
	private static final int GROUND_BAND = 16;
	private static final double WEEPING_FADE_DAYS = 0.5;

	Level m_level;

	private long rosharTicks = 0;
	private double stormOffsetDays = 0;

	@Nullable
	private HighstormSchedule schedule;
	private long settingsCheckedAt = Long.MIN_VALUE;
	private boolean rebuilt = false;

	public RosharCapability(Level level)
	{
		m_level = level;
	}

	@Nonnull
	public static Optional<IRoshar> get(Level level)
	{
		if (level == null || !isRoshar(level))
		{
			return Optional.empty();
		}
		return Optional.of(level.getData(SurgebindingAttachments.ROSHAR.get()));
	}

	public static boolean isRoshar(Level level)
	{
		return level != null && level.dimension() == SurgebindingDimensions.ROSHAR_DIM_KEY;
	}

	public static boolean isShadesmar(Level level)
	{
		return level != null && level.dimension() == SurgebindingDimensions.SHADESMAR_DIM_KEY;
	}

	//roshar's clock and storms as seen from roshar or its subastral
	//sky and time only
	@Nonnull
	public static Optional<IRoshar> sky(Level level)
	{
		if (isRoshar(level))
		{
			return get(level);
		}
		if (!isShadesmar(level))
		{
			return Optional.empty();
		}

		if (level instanceof ServerLevel server)
		{
			return get(server.getServer().getLevel(SurgebindingDimensions.ROSHAR_DIM_KEY));
		}
		return Optional.of(level.getData(SurgebindingAttachments.ROSHAR.get()));
	}

	@Override
	public long rosharTicks()
	{
		return rosharTicks;
	}

	@Override
	public void setRosharTicks(long ticks)
	{
		rosharTicks = Math.max(0, ticks);
	}

	@Override
	public void tickClock()
	{
		rosharTicks++;
	}

	@Override
	public double rosharDay()
	{
		//clients read roshar time from the synced sky
		final double day = m_level.isClientSide()
		                   ? m_level.getDayTime() / (double) RosharTime.VANILLA_TICKS_PER_DAY
		                   : RosharTime.day(rosharTicks);
		return day + stormOffsetDays;
	}

	@Override
	public double stormOffsetDays()
	{
		return stormOffsetDays;
	}

	@Override
	public void shiftStorm(double days)
	{
		stormOffsetDays += days;
	}

	@Nullable
	@Override
	public HighstormSchedule schedule()
	{
		if (m_level instanceof ServerLevel serverLevel)
		{
			//check config changes
			final long now = serverLevel.getGameTime();
			if (schedule == null || now - settingsCheckedAt >= 100 || now < settingsCheckedAt)
			{
				settingsCheckedAt = now;
				final HighstormSettings settings = HighstormSettings.fromConfig();
				if (schedule == null || !schedule.settings().equals(settings))
				{
					rebuilt = schedule != null;
					schedule = new HighstormSchedule(HighstormSchedule.scheduleSeed(serverLevel.getSeed()), settings);
				}
			}
		}
		return schedule;
	}

	//true once after a config change
	public boolean takeRebuilt()
	{
		final boolean was = rebuilt;
		rebuilt = false;
		return was;
	}

	@Override
	public void applySync(long scheduleSeed, HighstormSettings settings, double offsetDays)
	{
		if (schedule == null || schedule.scheduleSeed() != scheduleSeed || !schedule.settings().equals(settings))
		{
			schedule = new HighstormSchedule(scheduleSeed, settings);
		}
		stormOffsetDays = offsetDays;
	}

	@Override
	public StormSample stormAt(BlockPos pos)
	{
		final HighstormSchedule current = schedule();
		if (current == null || pos.getY() >= topAt(current, pos))
		{
			return StormSample.NONE;
		}
		return current.sample(rosharDay(), pos.getX());
	}

	@Override
	public boolean inCalmTop(BlockPos pos)
	{
		final HighstormSchedule current = schedule();
		if (current == null)
		{
			return false;
		}
		final int top = topAt(current, pos);
		return pos.getY() < top && pos.getY() >= top - current.settings().calmBand();
	}

	@Override
	public double intensity(BlockPos pos)
	{
		final StormSample sample = stormAt(pos);
		if (!sample.inStorm() || inCalmTop(pos))
		{
			return 0;
		}
		return HighstormSchedule.strength(pos.getX(), pos.getZ())
				* sample.lap().power()
				* phaseFalloff(sample)
				* heightFalloff(pos);
	}

	//local storm top, lower under urithiru
	private static int topAt(HighstormSchedule current, BlockPos pos)
	{
		return StormShelter.topAt(pos.getX(), pos.getZ(), current.settings().topY());
	}

	private static double phaseFalloff(StormSample sample)
	{
		final double p = sample.progress();
		if (sample.phase() == StormPhase.STORMWALL)
		{
			return 1;
		}
		if (sample.phase() == StormPhase.INSIDE)
		{
			return 1 - 0.7 * (p - 0.03) / (2.0 / 3.0 - 0.03);
		}
		return 0;
	}

	private double heightFalloff(BlockPos pos)
	{
		final HighstormSchedule current = schedule();
		final int ground = m_level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
		final int full = ground + GROUND_BAND;
		final int calm = topAt(current, pos) - current.settings().calmBand();
		if (pos.getY() <= full)
		{
			return 1;
		}
		if (calm <= full)
		{
			return 0;
		}
		return Math.max(0, 1 - (pos.getY() - full) / (double) (calm - full));
	}

	@Override
	public boolean weeping()
	{
		final HighstormSchedule current = schedule();
		return current != null && current.weeping(rosharDay());
	}

	//rain level through the weeping, 0 outside it
	public float weepingRain()
	{
		final HighstormSchedule current = schedule();
		if (current == null || !current.weepingFalls(rosharDay()))
		{
			return 0;
		}
		final double d = ((rosharDay() % RosharTime.DAYS_PER_YEAR) + RosharTime.DAYS_PER_YEAR) % RosharTime.DAYS_PER_YEAR;
		//days from the nearer edge of the weeping
		final double intoWeeping = d >= 250 ? d - (RosharTime.DAYS_PER_YEAR - 10) : 10 - d;
		return (float) Math.min(1, intoWeeping / WEEPING_FADE_DAYS);
	}

	@Override
	public CompoundTag serializeNBT(HolderLookup.Provider provider)
	{
		CompoundTag nbt = new CompoundTag();
		nbt.putLong(ROSHAR_TICKS, rosharTicks);
		nbt.putDouble(STORM_OFFSET, stormOffsetDays);
		return nbt;
	}

	@Override
	public void deserializeNBT(HolderLookup.Provider provider, CompoundTag nbt)
	{
		rosharTicks = nbt.getLong(ROSHAR_TICKS);
		stormOffsetDays = nbt.getDouble(STORM_OFFSET);
	}
}
