package leaf.cosmere.surgebinding.common.highstorm;

import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.OptionalDouble;

//storm over a spot or due within warning
public final class StormWarning
{
	//two rosharan hours of warning
	public static final double CLOSE_AHEAD_DAYS = 2.0 * RosharTime.TICKS_PER_HOUR / RosharTime.TICKS_PER_DAY;

	private StormWarning()
	{
	}

	public static boolean stormNear(ServerLevel level, BlockPos pos)
	{
		return RosharCapability.get(level).map(roshar ->
		{
			final HighstormSchedule schedule = roshar.schedule();
			if (schedule == null)
			{
				return false;
			}
			if (roshar.stormAt(pos).inStorm())
			{
				return true;
			}
			final double now = roshar.rosharDay();
			final OptionalDouble next = schedule.nextArrival(now, pos.getX());
			return next.isPresent() && next.getAsDouble() - now < CLOSE_AHEAD_DAYS;
		}).orElse(false);
	}
}
