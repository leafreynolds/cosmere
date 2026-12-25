package leaf.cosmere.surgebinding.gametest;

import io.netty.buffer.Unpooled;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSettings;
import leaf.cosmere.surgebinding.common.highstorm.Lap;
import leaf.cosmere.surgebinding.common.highstorm.LedgerForecast;
import leaf.cosmere.surgebinding.common.highstorm.StormLog;
import leaf.cosmere.surgebinding.common.items.StormLedgerItem;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

//ledger forecast from the log alone
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class LedgerGameTests
{
	private static final int X = 0;
	private static final double FROM = 30;
	private static final int SEEDS = 10;

	//real arrivals at one place
	private static List<StormLog.Entry> arrivals(long seed, int count)
	{
		HighstormSchedule schedule = new HighstormSchedule(seed, HighstormSettings.DEFAULT);
		List<StormLog.Entry> out = new ArrayList<>();
		for (int i = 0; out.size() < count; i++)
		{
			Lap lap = schedule.lap(i);
			double day = schedule.stormArrival(lap, X);
			if (day >= FROM && day != Double.POSITIVE_INFINITY)
			{
				out.add(new StormLog.Entry(day, X, 0));
			}
		}
		return out;
	}

	private static double width(double[] window)
	{
		return window[1] - window[0];
	}

	private static double[] forecast(GameTestHelper helper, List<StormLog.Entry> entries, double now)
	{
		var window = LedgerForecast.window(new StormLog(entries), now, X);
		helper.assertTrue(window.isPresent(), "no forecast from " + entries.size() + " storms");
		return window.get();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void fewerThanThreeGivesNoForecast(GameTestHelper helper)
	{
		List<StormLog.Entry> two = arrivals(1, 2);
		helper.assertTrue(LedgerForecast.window(StormLog.EMPTY, 40).isEmpty(), "empty log forecast");
		helper.assertTrue(LedgerForecast.window(new StormLog(two), 60).isEmpty(), "two storm forecast");
		helper.assertTrue(LedgerForecast.window(new StormLog(arrivals(1, 3)), 60).isPresent(),
				"three storms gave nothing");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void moreLogsNarrowTheWindow(GameTestHelper helper)
	{
		for (long seed = 1; seed <= SEEDS; seed++)
		{
			List<StormLog.Entry> twenty = arrivals(seed, 20);
			double now = twenty.get(19).day() + 0.5;
			double[] all = forecast(helper, twenty, now);
			double[] five = forecast(helper, twenty.subList(15, 20), now);
			helper.assertTrue(width(five) > width(all),
					"seed " + seed + " five " + width(five) + " twenty " + width(all));
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void missedStormsWidenTheWindow(GameTestHelper helper)
	{
		for (long seed = 1; seed <= SEEDS; seed++)
		{
			List<StormLog.Entry> twenty = arrivals(seed, 20);
			List<StormLog.Entry> missed = new ArrayList<>();
			for (int i = 0; i < twenty.size(); i++)
			{
				if (i % 4 != 3)
				{
					missed.add(twenty.get(i));
				}
			}
			double now = twenty.get(19).day() + 0.5;
			double[] all = forecast(helper, twenty, now);
			double[] gappy = forecast(helper, missed, now);
			helper.assertTrue(width(gappy) > width(all),
					"seed " + seed + " missed " + width(gappy) + " all " + width(all));
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void forecastIgnoresTheSchedule(GameTestHelper helper)
	{
		List<StormLog.Entry> entries = arrivals(1, 12);
		double now = entries.get(11).day() + 0.5;
		double[] first = forecast(helper, entries, now);
		//same entries under another seed
		HighstormSchedule other = new HighstormSchedule(2, HighstormSettings.DEFAULT);
		helper.assertTrue(other.nextArrival(now, X).getAsDouble()
						!= new HighstormSchedule(1, HighstormSettings.DEFAULT).nextArrival(now, X).getAsDouble(),
				"seeds share a schedule");
		double[] second = forecast(helper, List.copyOf(entries), now);
		helper.assertTrue(Arrays.equals(first, second),
				Arrays.toString(first) + " vs " + Arrays.toString(second));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void staleLogRollsForwardAndWidens(GameTestHelper helper)
	{
		List<StormLog.Entry> entries = arrivals(3, 15);
		double last = entries.get(14).day();
		double[] fresh = forecast(helper, entries, last + 0.5);
		double[] stale = forecast(helper, entries, last + 40);
		helper.assertTrue(stale[1] >= last + 40, "stale window ends in the past " + stale[1]);
		helper.assertTrue(width(stale) > width(fresh), "stale window not wider");
		helper.succeed();
	}

	//dated by the wall's arrival
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void sightingDatesTheWallsArrival(GameTestHelper helper)
	{
		HighstormSchedule schedule = new HighstormSchedule(1, HighstormSettings.DEFAULT);
		int checked = 0;
		for (int i = 0; checked < 5 && i < 200; i++)
		{
			Lap lap = schedule.lap(i);
			double arrival = schedule.stormArrival(lap, X);
			if (arrival == Double.POSITIVE_INFINITY || arrival < FROM)
			{
				continue;
			}
			double coming = arrival - 0.001;
			double inside = arrival + lap.days() * 0.3;
			for (double day : new double[]{coming, inside})
			{
				var seen = StormLedgerItem.sighting(schedule, day, X, 0);
				helper.assertTrue(seen.isPresent(), "lap " + i + " not seen on day " + day);
				helper.assertTrue(seen.get().entry().day() == arrival,
						"lap " + i + " dated " + seen.get().entry().day() + " not " + arrival);
				helper.assertTrue(seen.get().lap().index() == lap.index(), "lap " + i + " logged the wrong lap");
			}
			checked++;
		}
		helper.assertTrue(checked == 5, "only " + checked + " storms reached here");
		helper.succeed();
	}

	//walls past the horizon can't log
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void wallPastTheHorizonIsOutOfSight(GameTestHelper helper)
	{
		HighstormSchedule schedule = new HighstormSchedule(1, HighstormSettings.DEFAULT);
		int checked = 0;
		for (int i = 0; checked < 5 && i < 200; i++)
		{
			Lap lap = schedule.lap(i);
			if (schedule.stormArrival(lap, X) == Double.POSITIVE_INFINITY)
			{
				continue;
			}
			double justStarted = lap.start() + 0.0001;
			double ahead = schedule.wallX(justStarted) - X;
			if (schedule.sample(justStarted, X).lap() != null || !(ahead > StormLedgerItem.SIGHT))
			{
				continue;
			}
			helper.assertTrue(StormLedgerItem.sighting(schedule, justStarted, X, 0).isEmpty(),
					"lap " + i + " logged with its wall " + ahead + " away");
			checked++;
		}
		helper.assertTrue(checked == 5, "only " + checked + " far walls checked");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void logDropsOldestPastTheCap(GameTestHelper helper)
	{
		StormLog log = StormLog.EMPTY;
		for (int i = 0; i < StormLog.MAX_ENTRIES + 5; i++)
		{
			log = log.with(new StormLog.Entry(i * 4.0, X, 0));
		}
		helper.assertTrue(log.size() == StormLog.MAX_ENTRIES, "size " + log.size());
		helper.assertTrue(log.entries().get(0).day() == 20.0, "oldest " + log.entries().get(0).day());

		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		StormLog.STREAM_CODEC.encode(buf, log);
		helper.assertTrue(StormLog.STREAM_CODEC.decode(buf).equals(log), "stream codec round trip");
		helper.succeed();
	}
}
