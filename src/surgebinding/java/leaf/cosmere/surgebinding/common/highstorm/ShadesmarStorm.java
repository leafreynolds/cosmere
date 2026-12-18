package leaf.cosmere.surgebinding.common.highstorm;

import net.minecraft.util.Mth;

import javax.annotation.Nullable;

//a highstorm passing over roshar shows in shadesmar's sky, nothing else crosses
public final class ShadesmarStorm
{
	//glow builds this far ahead of the wall
	public static final double LEAD = 1500;
	//and lingers this far behind the riddens
	public static final double TRAIL = 600;

	private ShadesmarStorm()
	{
	}

	//0 clear, 1 storm right overhead
	public static float shimmer(@Nullable HighstormSchedule schedule, double day, double blockX)
	{
		if (schedule == null)
		{
			return 0;
		}
		//past the map edges too, so the glow ramps over the whole lead and trail
		final double[] span = schedule.span(day, LEAD, TRAIL);
		if (span == null)
		{
			return 0;
		}
		//the front runs west, so ahead of it is lower x
		if (blockX < span[0])
		{
			return smooth(1 - (span[0] - blockX) / LEAD);
		}
		if (blockX > span[1])
		{
			return smooth(1 - (blockX - span[1]) / TRAIL);
		}
		return 1;
	}

	private static float smooth(double x)
	{
		final double s = Mth.clamp(x, 0, 1);
		return (float) (s * s * (3 - 2 * s));
	}
}
