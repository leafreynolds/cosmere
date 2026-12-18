package leaf.cosmere.surgebinding.common.highstorm;

import java.util.List;
import java.util.Optional;

public final class LedgerForecast
{
	public static final int MIN_ENTRIES = 3;

	private static final double MIN_HALF = 0.5;
	private static final double RECENCY = 0.9;
	private static final double SEASON_WIDTH = 60;
	private static final double SEASON_FLOOR = 0.3;
	//assumption
	private static final double PRIOR_SPREAD = 4;
	private static final double PRIOR_WEIGHT = 4;
	private static final int PASSES = 3;
	private static final int MAX_STEPS = 500;

	private LedgerForecast()
	{
	}

	public static Optional<double[]> window(StormLog log, double nowDay)
	{
		if (log.size() < MIN_ENTRIES)
		{
			return Optional.empty();
		}
		return window(log, nowDay, log.last().x());
	}

	//from and to in roshar days, at this x
	public static Optional<double[]> window(StormLog log, double nowDay, int blockX)
	{
		final List<StormLog.Entry> entries = log.entries();
		final int n = entries.size();
		if (n < MIN_ENTRIES)
		{
			return Optional.empty();
		}

		final double[] starts = new double[n];
		final double[] gaps = new double[n - 1];
		final double[] weights = new double[n - 1];
		double mean = guessGap(entries);
		double spread = 0;
		int used = 0;
		//refine the gap a few times
		for (int pass = 0; pass < PASSES; pass++)
		{
			east(entries, mean, starts);
			double total = 0;
			double sum = 0;
			used = 0;
			for (int i = 0; i < n - 1; i++)
			{
				gaps[i] = starts[i + 1] - starts[i];
				weights[i] = spansCalm(starts[i], starts[i + 1])
				             ? 0
				             : weight(n - 2 - i, starts[i], nowDay);
				total += weights[i];
				sum += weights[i] * gaps[i];
				used += weights[i] > 0 ? 1 : 0;
			}
			if (total <= 0)
			{
				spread = 0;
				break;
			}
			mean = Math.max(0.1, sum / total);
			double variance = 0;
			for (int i = 0; i < n - 1; i++)
			{
				variance += weights[i] * (gaps[i] - mean) * (gaps[i] - mean);
			}
			spread = Math.sqrt(variance / total);
		}

		//few logs lean on the prior
		final double pooled = Math.sqrt(
				(PRIOR_WEIGHT * PRIOR_SPREAD * PRIOR_SPREAD + used * spread * spread)
						/ (PRIOR_WEIGHT + used));
		final double half = Math.max(MIN_HALF, pooled * Math.sqrt(1 + 1.0 / Math.max(1, used)));
		final double reach = HighstormSchedule.offset(blockX) * mean;
		double next = starts[n - 1] + mean;
		int steps = 1;
		//a stale log rolls on and grows less sure
		while (next + reach + half * Math.sqrt(steps) < nowDay && steps < MAX_STEPS)
		{
			next += mean;
			steps++;
		}
		final double centre = next + reach;
		final double width = half * Math.sqrt(steps);
		return Optional.of(new double[]{centre - width, centre + width});
	}

	//gaps between logged storms for the chart
	public static double[] gaps(StormLog log)
	{
		final List<StormLog.Entry> entries = log.entries();
		final int n = entries.size();
		if (n < 2)
		{
			return new double[0];
		}
		final double[] starts = new double[n];
		east(entries, guessGap(entries), starts);
		final double[] gaps = new double[n - 1];
		for (int i = 0; i < n - 1; i++)
		{
			gaps[i] = starts[i + 1] - starts[i];
		}
		return gaps;
	}

	private static double guessGap(List<StormLog.Entry> entries)
	{
		final int n = entries.size();
		final double span = entries.get(n - 1).day() - entries.get(0).day();
		return Math.max(0.1, span / (n - 1));
	}

	//when each storm left the east coast
	private static void east(List<StormLog.Entry> entries, double gap, double[] out)
	{
		for (int i = 0; i < entries.size(); i++)
		{
			final StormLog.Entry entry = entries.get(i);
			out[i] = entry.day() - HighstormSchedule.offset(entry.x()) * gap;
		}
	}

	//lightday and midpeace are calm
	private static boolean spansCalm(double from, double to)
	{
		final double year = RosharTime.DAYS_PER_YEAR;
		return Math.floor(from / year) != Math.floor(to / year)
				|| Math.floor((from - year / 2) / year) != Math.floor((to - year / 2) / year);
	}

	//recent gaps and this time of year count most
	private static double weight(int age, double day, double nowDay)
	{
		final double year = RosharTime.DAYS_PER_YEAR;
		final double a = ((day % year) + year) % year;
		final double b = ((nowDay % year) + year) % year;
		final double apart = Math.min(Math.abs(a - b), year - Math.abs(a - b));
		final double season = SEASON_FLOOR + Math.exp(-Math.pow(apart / SEASON_WIDTH, 2));
		return Math.pow(RECENCY, age) * season;
	}
}
