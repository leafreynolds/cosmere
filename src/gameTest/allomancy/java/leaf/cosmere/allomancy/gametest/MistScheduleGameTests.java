package leaf.cosmere.allomancy.gametest;

import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.mists.MistOverride;
import leaf.cosmere.allomancy.common.mists.MistSchedule;
import leaf.cosmere.gametest.HarnessGameTests;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Allomancy.MODID)
@PrefixGameTestTemplate(false)
public class MistScheduleGameTests
{
	private static final int NIGHTS = 2000;

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void sameSeedSameNights(GameTestHelper helper)
	{
		MistSchedule a = new MistSchedule(42L, 0.4D);
		MistSchedule b = new MistSchedule(42L, 0.4D);
		for (long n = 0; n < 500; n++)
		{
			if (a.nightStrength(n) != b.nightStrength(n))
			{
				helper.fail("nights differ at " + n);
				return;
			}
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void mistyShareMatchesConfig(GameTestHelper helper)
	{
		for (double share : new double[]{0.4D, 0.2D})
		{
			MistSchedule schedule = new MistSchedule(42L, share);
			int misty = 0;
			for (long n = 0; n < NIGHTS; n++)
			{
				if (schedule.nightStrength(n) > 0F)
				{
					misty++;
				}
			}
			double actual = misty / (double) NIGHTS;
			if (Math.abs(actual - share) > 0.03D)
			{
				helper.fail("share " + share + " gave " + actual);
				return;
			}
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void dayIsClear(GameTestHelper helper)
	{
		MistSchedule schedule = new MistSchedule(42L, 0.4D);
		for (long n = 0; n <= 50; n++)
		{
			if (schedule.strengthAt(n * 24000L + 6000L, MistOverride.NONE) != 0F)
			{
				helper.fail("mist at midday of day " + n);
				return;
			}
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void fullNightEqualsNightStrength(GameTestHelper helper)
	{
		MistSchedule schedule = new MistSchedule(42L, 0.4D);
		for (long n = 0; n < 200; n++)
		{
			float expected = schedule.nightStrength(n);
			float actual = schedule.strengthAt(n * 24000L + 18000L, MistOverride.NONE);
			if (actual != expected)
			{
				helper.fail("night " + n + " expected " + expected + " got " + actual);
				return;
			}
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void duskIsPartial(GameTestHelper helper)
	{
		MistSchedule schedule = new MistSchedule(42L, 0.4D);
		boolean checked = false;
		for (long n = 0; n < 200; n++)
		{
			float full = schedule.nightStrength(n);
			if (full <= 0.5F)
			{
				continue;
			}
			float dusk = schedule.strengthAt(n * 24000L + 12700L, MistOverride.NONE);
			if (!(dusk > 0F && dusk < full))
			{
				helper.fail("dusk " + dusk + " not within (0, " + full + ") on night " + n);
				return;
			}
			checked = true;
		}
		if (!checked)
		{
			helper.fail("no strong night found");
			return;
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void overrideOnAndOff(GameTestHelper helper)
	{
		MistSchedule schedule = new MistSchedule(42L, 0.4D);
		if (schedule.strengthAt(18000L, MistOverride.ON) != 1F)
		{
			helper.fail("ON is not 1");
			return;
		}
		if (schedule.strengthAt(18000L, MistOverride.OFF) != 0F)
		{
			helper.fail("OFF is not 0");
			return;
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void seedIsNotWorldSeed(GameTestHelper helper)
	{
		for (long s : new long[]{0L, 1L, 42L, Long.MIN_VALUE})
		{
			if (MistSchedule.seedFrom(s) == s)
			{
				helper.fail("seed unchanged for " + s);
				return;
			}
		}
		helper.succeed();
	}
}
