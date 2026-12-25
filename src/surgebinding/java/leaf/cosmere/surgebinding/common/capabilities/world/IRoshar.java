/*
 * File updated ~ 30 - 7 - 2023 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.capabilities.world;

import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSettings;
import leaf.cosmere.surgebinding.common.highstorm.StormSample;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

import javax.annotation.Nullable;

public interface IRoshar extends INBTSerializable<CompoundTag>
{
	//roshar's own clock, 20000 ticks a day
	long rosharTicks();

	void setRosharTicks(long ticks);

	void tickClock();

	//calendar day the storms follow, debug offset included
	double rosharDay();

	double stormOffsetDays();

	void shiftStorm(double days);

	//null on a client that hasn't been synced yet
	@Nullable
	HighstormSchedule schedule();

	void applySync(long scheduleSeed, HighstormSettings settings, double offsetDays);

	StormSample stormAt(BlockPos pos);

	boolean inCalmTop(BlockPos pos);

	//0 to 1, how hard the storm hits here
	double intensity(BlockPos pos);

	boolean weeping();
}
