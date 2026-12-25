package leaf.cosmere.surgebinding.client;

import leaf.cosmere.surgebinding.common.items.ShardbladeSummons;
import net.minecraft.util.Mth;

//which hearts jump on a summon beat, each beat ripples over a bigger share of the row
public final class HeartbeatRipple
{
	//matches vanilla's regeneration bump
	public static final int LIFT = 2;
	//float steps like 0.05 a tick land a hair under whole ticks, floor would skip a heart
	private static final float EPSILON = 1e-3f;

	private HeartbeatRipple()
	{
	}

	//how far a heart rises, beatsDone counts from zero up to ten
	public static int lift(int heart, int hearts, float beatsDone, int bpm)
	{
		if (bpm <= 0 || heart >= hearts || beatsDone < -EPSILON || beatsDone >= ShardbladeSummons.HEARTBEATS)
		{
			return 0;
		}
		final float done = beatsDone + EPSILON / ShardbladeSummons.TICKS_PER_MINUTE * bpm;
		//beat k of ten reaches k tenths of the row, the tenth reaches all of it
		final int beat = Mth.floor(done) + 1;
		final int reached = Mth.ceil(beat * hearts / (float) ShardbladeSummons.HEARTBEATS);
		if (heart >= reached)
		{
			return 0;
		}
		final float beatTicks = ShardbladeSummons.TICKS_PER_MINUTE / bpm;
		//a heart a tick like vanilla, squeezed into half the beat when the row is long or the heart fast
		final float rippleTicks = Math.min(reached, Math.max(1f, beatTicks / 2f));
		final int heartTick = Mth.floor(heart * rippleTicks / reached);
		final int tick = Mth.floor(Mth.frac(done) * beatTicks + EPSILON);
		return tick == heartTick ? LIFT : 0;
	}

	//beats done so many gui ticks after the server last set the pace
	public static float beatsDone(float anchorBeatsLeft, int elapsedTicks, int bpm)
	{
		return ShardbladeSummons.HEARTBEATS - anchorBeatsLeft + elapsedTicks * bpm / ShardbladeSummons.TICKS_PER_MINUTE;
	}
}
