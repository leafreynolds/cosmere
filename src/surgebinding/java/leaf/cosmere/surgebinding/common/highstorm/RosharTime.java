package leaf.cosmere.surgebinding.common.highstorm;

public final class RosharTime
{
	public static final int TICKS_PER_DAY = 20000;
	public static final int TICKS_PER_HOUR = 1000;
	public static final int DAYS_PER_YEAR = 500;

	//vanilla sky maths runs on a 24000 day
	public static final int VANILLA_TICKS_PER_DAY = 24000;
	public static final float VANILLA_PER_TICK = (float) VANILLA_TICKS_PER_DAY / TICKS_PER_DAY;

	private RosharTime()
	{
	}

	public static long toVanilla(long rosharTicks)
	{
		return Math.floorDiv(rosharTicks * VANILLA_TICKS_PER_DAY, TICKS_PER_DAY);
	}

	public static long fromVanilla(long vanillaTicks)
	{
		return Math.floorDiv(vanillaTicks * TICKS_PER_DAY, VANILLA_TICKS_PER_DAY);
	}

	public static double day(long rosharTicks)
	{
		return rosharTicks / (double) TICKS_PER_DAY;
	}

	//fraction of a vanilla tick left over, for client smoothing
	public static float vanillaFraction(long rosharTicks)
	{
		long scaled = rosharTicks * VANILLA_TICKS_PER_DAY;
		return Math.floorMod(scaled, TICKS_PER_DAY) / (float) TICKS_PER_DAY;
	}

	//a time of day keeps the current roshar day, a full time moves the whole clock
	public static long ticksForTimeSet(long currentTicks, long vanillaTime)
	{
		long ticks = fromVanilla(vanillaTime);
		if (vanillaTime >= 0 && vanillaTime < VANILLA_TICKS_PER_DAY)
		{
			ticks += currentTicks / TICKS_PER_DAY * TICKS_PER_DAY;
		}
		return ticks;
	}

	public static long nextMorning(long ticks)
	{
		return (ticks / TICKS_PER_DAY + 1) * TICKS_PER_DAY;
	}
}
