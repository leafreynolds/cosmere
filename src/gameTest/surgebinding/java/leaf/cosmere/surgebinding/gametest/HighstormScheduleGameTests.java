package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.highstorm.CremSettling;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.highstorm.StormShelter;
import leaf.cosmere.surgebinding.common.highstorm.StormSites;
import leaf.cosmere.surgebinding.common.worldgen.RosharMap;
import leaf.cosmere.surgebinding.common.worldgen.RosharRegion;
import net.minecraft.core.BlockPos;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSettings;
import leaf.cosmere.surgebinding.common.highstorm.Lap;
import leaf.cosmere.surgebinding.common.highstorm.StormPhase;
import leaf.cosmere.surgebinding.common.highstorm.StormSample;
import leaf.cosmere.surgebinding.common.commands.subcommands.StormCommand;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

//storm timing stays in range, keeps the calendar and comes from the seed alone
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class HighstormScheduleGameTests
{
	private static final double YEAR = 500;

	private static HighstormSchedule schedule(long seed)
	{
		return new HighstormSchedule(seed, HighstormSettings.DEFAULT);
	}

	private static List<Lap> laps(HighstormSchedule schedule, double until)
	{
		List<Lap> laps = new ArrayList<>();
		for (int i = 0; schedule.lap(i).start() < until; i++)
		{
			laps.add(schedule.lap(i));
		}
		return laps;
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void stormCommandsLandInsideAndBehind(GameTestHelper helper)
	{
		final double lead = StormCommand.AFTER_DAYS;
		for (long seed = 1; seed <= 5; seed++)
		{
			final HighstormSchedule schedule = schedule(seed);
			final double t = 120 + seed * 7;
			final int x = 30000;

			final double middle = t + StormCommand.shiftInto(schedule, t, x, 1.0 / 3.0, 0).orElseThrow();
			final StormSample in = schedule.sample(middle, x);
			helper.assertTrue(in.phase() == StormPhase.INSIDE && Math.abs(in.progress() - 1.0 / 3.0) < 0.01,
					"seed " + seed + " middle lands at " + in.phase() + " " + in.progress());

			final double after = t + StormCommand.shiftInto(schedule, t, x, 1, lead).orElseThrow();
			helper.assertFalse(schedule.sample(after, x).inStorm(), "seed " + seed + " after is still in the storm");
			helper.assertTrue(schedule.sample(after - lead - 1e-4, x).phase() == StormPhase.RIDDENS,
					"seed " + seed + " the tail wasn't just here");
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void gapsStayBetweenTwoAndTwelve(GameTestHelper helper)
	{
		for (long seed = 1; seed <= 20; seed++)
		{
			for (Lap lap : laps(schedule(seed), 6 * YEAR))
			{
				helper.assertTrue(lap.gap() >= 2 && lap.gap() <= 12,
						"seed " + seed + " lap " + lap.index() + " gap " + lap.gap());
			}
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void noStormsInWeepingOrMidpeace(GameTestHelper helper)
	{
		final double midHalf = HighstormSettings.DEFAULT.midpeaceDays() / 2;
		for (long seed = 1; seed <= 10; seed++)
		{
			for (Lap lap : laps(schedule(seed), 6 * YEAR))
			{
				if (!lap.active() || lap.forced())
				{
					continue;
				}
				final double d = lap.start() % YEAR;
				helper.assertFalse(d >= 490 || d < 10, "storm in the weeping on day " + d);
				helper.assertFalse(Math.abs(d - 250) < midHalf, "storm in midpeace on day " + d);
			}
		}
		helper.succeed();
	}

	//calm seasons hold at every x
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void calmSeasonsHoldAcrossTheContinent(GameTestHelper helper)
	{
		final double midHalf = HighstormSettings.DEFAULT.midpeaceDays() / 2;
		for (long seed = 1; seed <= 10; seed++)
		{
			final HighstormSchedule schedule = schedule(seed);
			for (Lap lap : laps(schedule, 6 * YEAR))
			{
				for (int x : new int[]{HighstormSchedule.EAST, 0, HighstormSchedule.WEST})
				{
					final double t = schedule.stormArrival(lap, x);
					if (lap.forced() || t == Double.POSITIVE_INFINITY)
					{
						continue;
					}
					final double d = t % YEAR;
					helper.assertFalse(d >= 490 || d < 10, "storm at x " + x + " in the weeping on day " + d);
					helper.assertFalse(Math.abs(d - 250) < midHalf, "storm at x " + x + " in midpeace on day " + d);
				}
			}
		}
		helper.succeed();
	}

	//no storm is still crossing, tail and all, once the weeping or midpeace begins, and no weeping rain falls under one
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void stormsFinishBeforeTheWeeping(GameTestHelper helper)
	{
		for (long seed = 1; seed <= 10; seed++)
		{
			final HighstormSchedule schedule = schedule(seed);
			for (Lap lap : laps(schedule, 6 * YEAR))
			{
				if (!lap.active())
				{
					continue;
				}
				final double done = lap.start() + lap.gap() / 3 + lap.days();
				for (double t = lap.start() + 0.01; t < done; t += 0.05)
				{
					helper.assertFalse(schedule.weepingFalls(t), "weeping rain under a storm on day " + t % YEAR);
					if (!lap.forced())
					{
						helper.assertFalse(schedule.calm(t), "storm still crossing in a calm season on day " + t % YEAR);
					}
				}
			}
			//the weeping still rains once no storm is over land
			boolean rained = false;
			for (double t = 5 * YEAR + 491; t < 5 * YEAR + 499 && !rained; t += 0.1)
			{
				rained = schedule.weepingFalls(t);
			}
			helper.assertTrue(rained, "no weeping rain for seed " + seed);
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void oddYearsHaveALightdayStorm(GameTestHelper helper)
	{
		final List<Lap> laps = laps(schedule(1174), 6 * YEAR);
		for (int year = 1; year <= 6; year++)
		{
			final double lightday = (year - 1) * YEAR;
			final boolean found = laps.stream()
					.anyMatch(lap -> lap.forced() && lap.active() && lap.start() == lightday);
			helper.assertValueEqual(found, year % 2 == 1, "lightday storm in year " + year);
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void sameSeedSameStorms(GameTestHelper helper)
	{
		final List<Lap> a = laps(schedule(42), 2 * YEAR);
		final List<Lap> b = laps(schedule(42), 2 * YEAR);
		final List<Lap> c = laps(schedule(43), 2 * YEAR);
		helper.assertValueEqual(a, b, "laps for the same seed");
		helper.assertFalse(a.equals(c), "different seeds gave the same laps");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void stormReachesEastBeforeWest(GameTestHelper helper)
	{
		final HighstormSchedule schedule = schedule(1174);
		final double east = schedule.nextArrival(30, 40000).orElseThrow();
		final double west = schedule.nextArrival(east, -40000).orElseThrow();
		helper.assertTrue(west > east, "west " + west + " not after east " + east);
		helper.assertTrue(west - east < 12, "the same storm took too long to cross");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void backToBackGapsVary(GameTestHelper helper)
	{
		final List<Lap> active = laps(schedule(1174), YEAR).stream().filter(Lap::active).toList();
		int samey = 0;
		for (int i = 1; i < active.size(); i++)
		{
			if (Math.abs(active.get(i).gap() - active.get(i - 1).gap()) < 0.25)
			{
				samey++;
			}
		}
		helper.assertTrue(samey < active.size() * 0.2, samey + " of " + active.size() + " back to back gaps nearly equal");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void oldWorldsStayFast(GameTestHelper helper)
	{
		final HighstormSchedule schedule = schedule(7);
		schedule.sample(0.5, 0);
		long start = System.nanoTime();
		schedule.sample(180000.5, 0);
		final long firstMs = (System.nanoTime() - start) / 1_000_000;
		start = System.nanoTime();
		schedule.sample(180000.6, 0);
		final long againMs = (System.nanoTime() - start) / 1_000_000;
		helper.assertTrue(firstMs < 50, "first call into an old world took " + firstMs + " ms");
		helper.assertTrue(againMs < 1, "cached call took " + againMs + " ms");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void offContinentIsSane(GameTestHelper helper)
	{
		final HighstormSchedule schedule = schedule(7);
		for (double t = 0; t < 40; t += 0.05)
		{
			schedule.sample(t, 200000);
			schedule.sample(t, -200000);
			schedule.wallX(t);
		}
		helper.assertValueEqual(HighstormSchedule.ramp(200000), 1.0, "strength far east");
		helper.assertValueEqual(HighstormSchedule.ramp(-200000), 0.15, "strength far west");
		helper.assertTrue(schedule.sample(-5, 0).lap() == null, "storm before day 0");
		helper.succeed();
	}

	//the misted mountains shelter shinovar, not a straight line through iri and makabak
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void stormStrengthFollowsTheMountains(GameTestHelper helper)
	{
		final int m = HighstormSchedule.MISTED;
		final double step = HighstormSchedule.ramp(m) - HighstormSchedule.ramp(m - 1);
		helper.assertTrue(step >= 0 && step < 0.001, "strength steps at the misted line by " + step);
		helper.assertTrue(HighstormSchedule.ramp(m - 4000) < HighstormSchedule.ramp(m),
				"storms don't weaken going west");

		helper.assertValueEqual(HighstormSchedule.strength(-26688, -3807), HighstormSchedule.SHELTERED,
				"shinovar strength");
		helper.assertValueEqual(HighstormSchedule.strength(RosharRegion.SHINOVAR, -40000, 0),
				HighstormSchedule.SHELTERED, "shinovar strength by region");
		helper.assertTrue(HighstormSchedule.strength(RosharRegion.AIMIA, -40000, 0) >= 0.3, "aimia strength");

		//west of the line but out from behind the mountains
		final RosharMap map = RosharMap.get();
		final List<RosharRegion> open = List.of(RosharRegion.IRI, RosharRegion.MAKABAK);
		int found = 0;
		for (int x = m - 6000; x < m; x += 256)
		{
			for (int z = -24000; z <= 24000; z += 512)
			{
				final RosharRegion region = map.regionAt(x, z);
				if (open.contains(region))
				{
					found++;
					final double strength = HighstormSchedule.strength(x, z);
					helper.assertTrue(strength > 2 * HighstormSchedule.SHELTERED,
							region + " at " + x + "," + z + " has shinovar strength " + strength);
				}
			}
		}
		helper.assertTrue(found > 0, "no iri or makabak west of the misted line");
		helper.succeed();
	}

	//kharbranth and thaylen city barely feel the storms
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void shelteredCitiesSitInTheLee(GameTestHelper helper)
	{
		for (BlockPos city : new BlockPos[]{StormSites.kharbranth(), StormSites.thaylenCity()})
		{
			helper.assertTrue(city != null, "city site missing");
			final RosharRegion region = RosharRegion.ALETHKAR;
			final double inCity = HighstormSchedule.strength(region, city.getX(), city.getZ());
			final double open = HighstormSchedule.strength(region, city.getX(), city.getZ() + 3000);
			helper.assertTrue(inCity <= open * 0.31, "city " + inCity + " against open " + open);
			helper.assertValueEqual(StormShelter.lee(city.getX() + 2000, city.getZ() + 2000), 1.0, "lee far out");
		}
		helper.succeed();
	}

	//crem thins on high peaks
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void cremThinsWithHeight(GameTestHelper helper)
	{
		helper.assertValueEqual(CremSettling.heightShare(100), 1.0, "low ground share");
		helper.assertValueEqual(CremSettling.heightShare(400), 0.3, "summit share");
		final double mid = CremSettling.heightShare(190);
		helper.assertTrue(mid < 1 && mid > 0.3, "mid share " + mid);
		helper.succeed();
	}
}
