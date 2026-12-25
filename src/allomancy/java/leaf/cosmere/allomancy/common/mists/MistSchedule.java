package leaf.cosmere.allomancy.common.mists;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import java.util.Arrays;

//night schedule from the seed
public final class MistSchedule
{
	private static final double[] PERIODS = {2.3D, 3.7D, 5.9D, 13.1D, 29.7D};
	private static final int SAMPLE_NIGHTS = 20000;
	private static final double WIDTH = 0.25D;

	private static final long RISE_START = 12500L;
	private static final long RISE_END = 14000L;
	private static final long FADE_START = 22500L;
	private static final long FADE_END = 23500L;
	private static final long DAY_LENGTH = 24000L;
	private static final long NIGHT_START = 12000L;

	private final double[] phases = new double[PERIODS.length];
	private final double theta;

	public MistSchedule(long mistSeed, double mistyShare)
	{
		RandomSource random = RandomSource.create(mistSeed);
		for (int i = 0; i < phases.length; i++)
		{
			phases[i] = random.nextDouble() * Math.PI * 2D;
		}

		//theta leaves mistyShare above it
		double[] samples = new double[SAMPLE_NIGHTS];
		for (int n = 0; n < SAMPLE_NIGHTS; n++)
		{
			samples[n] = signal(n);
		}
		Arrays.sort(samples);
		double share = Mth.clamp(mistyShare, 0D, 1D);
		int index = Mth.clamp((int) Math.floor((1D - share) * SAMPLE_NIGHTS), 0, SAMPLE_NIGHTS - 1);
		theta = samples[index];
	}

	//splitmix64 finaliser
	public static long seedFrom(long worldSeed)
	{
		long z = worldSeed ^ 0x6D697374L;
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	private double signal(long night)
	{
		double sum = 0D;
		for (int k = 0; k < PERIODS.length; k++)
		{
			sum += Math.sin(Math.PI * 2D * night / PERIODS[k] + phases[k]);
		}
		return sum / PERIODS.length;
	}

	public float nightStrength(long night)
	{
		return (float) Mth.clamp((signal(night) - theta) / WIDTH, 0D, 1D);
	}

	//night starting at tick 12000
	public static long nightOf(long dayTime)
	{
		return Math.floorDiv(dayTime - NIGHT_START + (NIGHT_START - RISE_START), DAY_LENGTH);
	}

	public static float riseAt(long dayTime)
	{
		long tod = Math.floorMod(dayTime, DAY_LENGTH);
		if (tod < RISE_START || tod >= FADE_END)
		{
			return 0F;
		}
		if (tod < RISE_END)
		{
			return easeInCubic((tod - RISE_START) / (float) (RISE_END - RISE_START));
		}
		if (tod < FADE_START)
		{
			return 1F;
		}
		return 1F - smooth((tod - FADE_START) / (float) (FADE_END - FADE_START));
	}

	private static float easeInCubic(float x)
	{
		float t = Mth.clamp(x, 0F, 1F);
		return t * t * t;
	}

	private static float smooth(float x)
	{
		float t = Mth.clamp(x, 0F, 1F);
		return t * t * (3F - 2F * t);
	}

	//night strength with override, no rise
	public float nightStrength(long night, MistOverride override)
	{
		return switch (override)
		{
			case ON -> 1F;
			case OFF -> 0F;
			default -> nightStrength(night);
		};
	}

	public float strengthAt(long dayTime, MistOverride override)
	{
		return nightStrength(nightOf(dayTime), override) * riseAt(dayTime);
	}

	public static float sightBlocks(float strength, double thick, double thin)
	{
		return (float) Mth.lerp(Mth.clamp(strength, 0F, 1F), thin, thick);
	}
}
