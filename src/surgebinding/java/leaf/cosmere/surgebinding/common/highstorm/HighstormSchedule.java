package leaf.cosmere.surgebinding.common.highstorm;

import leaf.cosmere.surgebinding.common.worldgen.RosharMap;
import leaf.cosmere.surgebinding.common.worldgen.RosharRegion;

import javax.annotation.Nullable;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.SplittableRandom;

//every storm is worked out from a seed and the roshar day
public class HighstormSchedule
{
	public static final int EAST = 45248;
	public static final int WEST = -45376;
	public static final int SPAN = EAST - WEST;
	public static final int MISTED = -19392;
	//shinovar behind its mountains
	public static final double SHELTERED = 0.06;
	private static final double MISTED_STRENGTH = 0.25;
	private static final double WEST_FLOOR = 0.15;
	private static final double AIMIA_FLOOR = 0.3;

	private static final double YEAR = RosharTime.DAYS_PER_YEAR;
	private static final double MIDPEACE = YEAR / 2;
	private static final double WEEPING_HALF = 10;

	private static final double[] PERIODS = {4.7, 7.3, 11.9, 23.1, 61.3, 113};
	private static final double[] AMPS = {0.22, 0.20, 0.16, 0.12, 0.10, 0.08};

	private static final double G_MIN = 2;
	private static final double G_MAX = 12;
	private static final double LMID = Math.log(Math.sqrt(G_MIN * G_MAX));
	private static final double LHALF = Math.log(G_MAX / G_MIN) / 2;
	private static final double B_SLOW = 14;
	private static final double B_FAST = 4;
	private static final double SLOW_BOOST = 0.6;
	private static final double FADE_DAYS = 25;

	private static final long SALT = 0x5EA50F57_0B11A1EAL;

	private final long scheduleSeed;
	private final HighstormSettings settings;
	private final double[] phases = new double[PERIODS.length + 2];
	private final List<Lap> laps = new ArrayList<>();
	private boolean nextForced = true;

	public HighstormSchedule(long scheduleSeed, HighstormSettings settings)
	{
		this.scheduleSeed = scheduleSeed;
		this.settings = settings;
		SplittableRandom random = new SplittableRandom(scheduleSeed);
		for (int i = 0; i < phases.length; i++)
		{
			phases[i] = random.nextDouble() * 2 * Math.PI;
		}
	}

	//clients can't get the world seed back
	public static long scheduleSeed(long worldSeed)
	{
		try
		{
			final MessageDigest sha = MessageDigest.getInstance("SHA-256");
			sha.update(ByteBuffer.allocate(16).putLong(SALT).putLong(worldSeed).array());
			return ByteBuffer.wrap(sha.digest()).getLong();
		}
		catch (NoSuchAlgorithmException e)
		{
			throw new IllegalStateException(e);
		}
	}

	public long scheduleSeed()
	{
		return scheduleSeed;
	}

	public HighstormSettings settings()
	{
		return settings;
	}

	private static double dayOfYear(double t)
	{
		return ((t % YEAR) + YEAR) % YEAR;
	}

	private static int yearOf(double t)
	{
		return (int) Math.floor(t / YEAR) + 1;
	}

	private double yearly(double d)
	{
		return Math.pow((1 - Math.cos(2 * Math.PI * d / YEAR)) / 2, settings.k());
	}

	private static double soft(double l)
	{
		return Math.exp(LMID + LHALF * Math.tanh((l - LMID) / LHALF));
	}

	private double baseLog(double d)
	{
		return Math.log(B_SLOW) + (Math.log(B_FAST) - Math.log(B_SLOW)) * yearly(d);
	}

	public double gapAt(double t)
	{
		final double d = dayOfYear(t);
		double wobble = 0;
		for (int i = 0; i < PERIODS.length; i++)
		{
			wobble += AMPS[i] * Math.sin(2 * Math.PI * t / PERIODS[i] + phases[i]);
		}
		//slow season wobbles more
		double fade;
		if (d >= YEAR - WEEPING_HALF || d < WEEPING_HALF)
		{
			fade = 0;
		}
		else if (d >= YEAR - WEEPING_HALF - FADE_DAYS)
		{
			fade = (YEAR - WEEPING_HALF - d) / FADE_DAYS;
		}
		else
		{
			fade = 1;
		}
		final double boost = 1 + SLOW_BOOST * (1 - yearly(d)) * fade;
		return soft(baseLog(d) + settings.irregularity() * boost * wobble);
	}

	//storms in the month after the weeping are shorter and weaker
	private static double afterWeeping(double d)
	{
		return d >= 10 && d < 40 ? 0.6 + 0.4 * (d - 10) / 30 : 1;
	}

	private double hoursAt(double t, double gap)
	{
		final double wobble = 1
				+ 0.2 * Math.sin(2 * Math.PI * t / 5.9 + phases[6])
				+ 0.12 * Math.sin(2 * Math.PI * t / 17.3 + phases[7]);
		return settings.stormHours() * Math.pow(gap / 4, settings.gapGrowth()) * wobble * afterWeeping(dayOfYear(t));
	}

	public boolean calm(double t)
	{
		final double d = dayOfYear(t);
		return d >= YEAR - WEEPING_HALF
				|| d < WEEPING_HALF
				|| Math.abs(d - MIDPEACE) < settings.midpeaceDays() / 2;
	}

	//whole crossing must miss the weeping and midpeace
	private boolean clearOfCalm(double start, double gap, double hours)
	{
		final double done = start + gap / 3 + hours / 20.0;
		for (double t = start; t < done; t += 0.25)
		{
			if (calm(t))
			{
				return false;
			}
		}
		return !calm(done);
	}

	public boolean weeping(double t)
	{
		final double d = dayOfYear(t);
		return d >= YEAR - WEEPING_HALF || d < WEEPING_HALF;
	}

	//weeping waits for the lightday storm to cross
	public boolean weepingFalls(double t)
	{
		return weeping(t) && span(t) == null;
	}

	public String seasonKey(double t)
	{
		final double d = dayOfYear(t);
		if (weeping(t))
		{
			return "weeping";
		}
		if (Math.abs(d - MIDPEACE) < settings.midpeaceDays() / 2)
		{
			return "midpeace";
		}
		return d < MIDPEACE ? "quickening" : "slowing";
	}

	private synchronized void ensure(double t)
	{
		while (laps.isEmpty() || laps.get(laps.size() - 1).end() <= t)
		{
			final double start = laps.isEmpty() ? 0 : laps.get(laps.size() - 1).end();
			final boolean forced = nextForced;
			final double gap = gapAt(start);
			double end = start + gap;
			nextForced = false;
			//odd years open with a storm on lightday
			final double lightday = (Math.floor(start / YEAR) + 1) * YEAR;
			if (lightday < end && yearOf(lightday) % 2 == 1)
			{
				end = lightday;
				nextForced = true;
			}
			final double hours = hoursAt(start, gap);
			laps.add(new Lap(
					laps.size(),
					start,
					gap,
					end,
					forced,
					forced || clearOfCalm(start, gap, hours),
					hours,
					afterWeeping(dayOfYear(start))));
		}
	}

	public Lap lapAt(double t)
	{
		final double clamped = Math.max(0, t);
		ensure(clamped);
		synchronized (this)
		{
			int lo = 0;
			int hi = laps.size() - 1;
			while (lo < hi)
			{
				final int mid = (lo + hi + 1) >>> 1;
				if (laps.get(mid).start() <= clamped)
				{
					lo = mid;
				}
				else
				{
					hi = mid - 1;
				}
			}
			return laps.get(lo);
		}
	}

	public synchronized Lap lap(int index)
	{
		while (laps.size() <= index)
		{
			ensure(laps.isEmpty() ? 0 : laps.get(laps.size() - 1).end());
		}
		return laps.get(index);
	}

	public static double offset(int blockX)
	{
		final double off = (EAST - (double) blockX) / (3.0 * SPAN);
		return Math.min(0.999, Math.max(0, off));
	}

	public static double arrival(Lap lap, int blockX)
	{
		final double t = lap.start() + offset(blockX) * lap.gap();
		return t < lap.end() ? t : Double.POSITIVE_INFINITY;
	}

	public double stormArrival(Lap lap, int blockX)
	{
		if (!lap.active())
		{
			return Double.POSITIVE_INFINITY;
		}
		final double t = arrival(lap, blockX);
		if (t == Double.POSITIVE_INFINITY || (!lap.forced() && calm(t)))
		{
			return Double.POSITIVE_INFINITY;
		}
		return t;
	}

	public StormSample sample(double t, int blockX)
	{
		if (t < 0)
		{
			return StormSample.NONE;
		}
		final Lap current = lapAt(t);
		for (int i = current.index(); i >= 0 && i >= current.index() - 3; i--)
		{
			final Lap lap = lap(i);
			final double arrived = stormArrival(lap, blockX);
			if (arrived == Double.POSITIVE_INFINITY)
			{
				continue;
			}
			final double progress = (t - arrived) / lap.days();
			if (progress < 0 || progress >= 1)
			{
				continue;
			}
			final StormPhase phase = progress < 0.03 ? StormPhase.STORMWALL
			                         : progress < 2.0 / 3.0 ? StormPhase.INSIDE
			                         : StormPhase.RIDDENS;
			return new StormSample(phase, progress, lap);
		}
		return StormSample.NONE;
	}

	public double wallX(double t)
	{
		if (t < 0)
		{
			return Double.NaN;
		}
		final Lap lap = lapAt(t);
		if (!lap.active() || t >= lap.end())
		{
			return Double.NaN;
		}
		final double x = EAST - (t - lap.start()) / lap.gap() * 3.0 * SPAN;
		return x < WEST ? Double.NaN : x;
	}

	@Nullable
	public double[] span(double t)
	{
		return span(t, 0, 0);
	}

	//lets a glow fade in before the front lands
	@Nullable
	public double[] span(double t, double ahead, double behind)
	{
		if (t < 0)
		{
			return null;
		}
		final Lap current = lapAt(t);
		final int first = ahead > 0 ? current.index() + 1 : current.index();
		for (int i = first; i >= 0 && i >= current.index() - 1; i--)
		{
			final Lap lap = lap(i);
			if (!lap.active())
			{
				continue;
			}
			final double speed = 3.0 * SPAN / lap.gap();
			final double front = EAST - (t - lap.start()) * speed;
			final double tail = front + lap.days() * speed;
			if (front < EAST + ahead && tail > WEST - behind)
			{
				return new double[]{front, tail};
			}
		}
		return null;
	}

	public OptionalDouble nextArrival(double t, int blockX)
	{
		final int first = Math.max(0, lapAt(t).index() - 1);
		for (int i = first; i < first + 400; i++)
		{
			final double arrived = stormArrival(lap(i), blockX);
			if (arrived >= t && arrived != Double.POSITIVE_INFINITY)
			{
				return OptionalDouble.of(arrived);
			}
		}
		return OptionalDouble.empty();
	}

	public static double strength(int blockX, int blockZ)
	{
		return strength(RosharMap.get().regionAt(blockX, blockZ), blockX, blockZ);
	}

	public static double strength(RosharRegion region, int blockX, int blockZ)
	{
		if (region == RosharRegion.SHINOVAR)
		{
			return SHELTERED;
		}
		double s = ramp(blockX);
		//storms seem to rise from aimia's islands
		if (region == RosharRegion.AIMIA)
		{
			s = Math.max(s, AIMIA_FLOOR);
		}
		return s * StormShelter.lee(blockX, blockZ);
	}

	//x only so the client never loads the map
	public static double ramp(int blockX)
	{
		if (blockX < MISTED)
		{
			final double west = Math.max(0, (blockX - (double) WEST) / (MISTED - WEST));
			return WEST_FLOOR + (MISTED_STRENGTH - WEST_FLOOR) * west;
		}
		final double east = Math.min(1, (blockX - (double) MISTED) / (EAST - MISTED));
		return MISTED_STRENGTH + (1 - MISTED_STRENGTH) * east;
	}

	public static double frontSpeedPerTick(Lap lap)
	{
		return SPAN / (lap.gap() / 3.0 * RosharTime.TICKS_PER_DAY);
	}
}
