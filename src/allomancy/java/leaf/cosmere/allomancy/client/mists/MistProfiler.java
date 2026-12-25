package leaf.cosmere.allomancy.client.mists;

import leaf.cosmere.allomancy.common.config.AllomancyConfigs;
import leaf.cosmere.api.CosmereAPI;
import net.minecraft.Util;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

import java.util.Arrays;
import java.util.Locale;

//opt in timings, logged every few seconds
public final class MistProfiler
{
	public enum Cpu
	{
		SKY, FAR, OPENNESS, LIGHT, UPLOAD
	}

	public enum Gpu
	{
		MARCH, RESOLVE, COMPOSITE
	}

	private static final long REPORT_MS = 5000L;
	//frames of query latency
	private static final int RING = 4;

	private static final long[] cpuSum = new long[Cpu.values().length];
	private static final long[] cpuMax = new long[Cpu.values().length];
	private static final long[] gpuSum = new long[Gpu.values().length];
	private static final long[] gpuMax = new long[Gpu.values().length];
	private static final int[][] queries = new int[RING][Gpu.values().length];
	private static final boolean[] issued = new boolean[RING];

	private static int ring;
	private static int frames;
	private static int gpuFrames;
	private static float frameSum;
	private static float frameMax;
	private static long lastReport;

	private MistProfiler()
	{
	}

	public static boolean on()
	{
		return AllomancyConfigs.CLIENT.mistProfile.get();
	}

	public static long start()
	{
		return on() ? System.nanoTime() : 0L;
	}

	public static void cpu(Cpu part, long start)
	{
		if (start == 0L)
		{
			return;
		}
		long n = System.nanoTime() - start;
		cpuSum[part.ordinal()] += n;
		cpuMax[part.ordinal()] = Math.max(cpuMax[part.ordinal()], n);
	}

	public static void gpuBegin(Gpu pass)
	{
		if (!on())
		{
			return;
		}
		if (queries[0][0] == 0)
		{
			for (int[] row : queries)
			{
				GL15.glGenQueries(row);
			}
		}
		GL15.glBeginQuery(GL33.GL_TIME_ELAPSED, queries[ring][pass.ordinal()]);
	}

	public static void gpuEnd()
	{
		if (on() && queries[0][0] != 0)
		{
			GL15.glEndQuery(GL33.GL_TIME_ELAPSED);
		}
	}

	//once per mist frame, after the passes
	public static void frame(float dtSeconds)
	{
		if (!on())
		{
			return;
		}
		issued[ring] = true;
		ring = (ring + 1) % RING;
		//oldest slot is RING - 1 frames back
		if (issued[ring] && GL15.glGetQueryObjecti(
				queries[ring][Gpu.COMPOSITE.ordinal()], GL15.GL_QUERY_RESULT_AVAILABLE) != 0)
		{
			for (Gpu pass : Gpu.values())
			{
				long n = GL33.glGetQueryObjecti64(queries[ring][pass.ordinal()], GL15.GL_QUERY_RESULT);
				gpuSum[pass.ordinal()] += n;
				gpuMax[pass.ordinal()] = Math.max(gpuMax[pass.ordinal()], n);
			}
			gpuFrames++;
		}
		issued[ring] = false;

		frames++;
		float ms = dtSeconds * 1000F;
		frameSum += ms;
		frameMax = Math.max(frameMax, ms);

		long now = Util.getMillis();
		if (lastReport == 0L)
		{
			lastReport = now;
		}
		if (now - lastReport >= REPORT_MS)
		{
			report();
			lastReport = now;
		}
	}

	private static void report()
	{
		StringBuilder b = new StringBuilder("Mist profile: ");
		b.append(frames).append(" frames, frame ms avg ").append(ms(frameSum / frames))
				.append(" max ").append(ms(frameMax));
		b.append(" | cpu ms avg/max");
		for (Cpu part : Cpu.values())
		{
			int i = part.ordinal();
			b.append(' ').append(part.name().toLowerCase(Locale.ROOT)).append(' ')
					.append(ms(cpuSum[i] / 1e6F / frames)).append('/').append(ms(cpuMax[i] / 1e6F));
		}
		b.append(" | gpu ms avg/max");
		for (Gpu pass : Gpu.values())
		{
			int i = pass.ordinal();
			float avg = gpuFrames == 0 ? 0F : gpuSum[i] / 1e6F / gpuFrames;
			b.append(' ').append(pass.name().toLowerCase(Locale.ROOT)).append(' ')
					.append(ms(avg)).append('/').append(ms(gpuMax[i] / 1e6F));
		}
		CosmereAPI.logger.info(b.toString());

		Arrays.fill(cpuSum, 0L);
		Arrays.fill(cpuMax, 0L);
		Arrays.fill(gpuSum, 0L);
		Arrays.fill(gpuMax, 0L);
		frames = 0;
		gpuFrames = 0;
		frameSum = 0F;
		frameMax = 0F;
	}

	private static String ms(float v)
	{
		return String.format(Locale.ROOT, "%.2f", v);
	}
}
