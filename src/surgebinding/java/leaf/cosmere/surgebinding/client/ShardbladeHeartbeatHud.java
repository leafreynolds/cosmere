package leaf.cosmere.surgebinding.client;

import leaf.cosmere.surgebinding.common.items.ShardbladeSummons;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

//takes over the heart row while a dead blade is summoned
public final class ShardbladeHeartbeatHud
{
	private static int bpm = 0;
	private static float anchorBeatsLeft = 0;
	private static int anchorTick = 0;

	//vanilla draws hearts last to first, this follows along
	private static int hearts = 0;
	private static int nextHeart = 0;
	private static int heartLift = 0;

	private ShardbladeHeartbeatHud()
	{
	}

	//the server's pace, it resends whenever the heart speeds up
	public static void pace(int bpm, float beatsLeft)
	{
		ShardbladeHeartbeatHud.bpm = bpm;
		anchorBeatsLeft = beatsLeft;
		anchorTick = guiTicks();
	}

	public static boolean active()
	{
		return bpm > 0 && beatsLeft() > 0;
	}

	//a new row, absorption hearts come after the health ones and never jump
	public static void beginRow(float maxHealth, int absorption)
	{
		hearts = Mth.ceil(maxHealth / 2f);
		nextHeart = hearts + Mth.ceil(absorption / 2f);
	}

	//the container is drawn first for every heart, so it moves on to the next one
	public static int nextHeartLift()
	{
		nextHeart--;
		heartLift = active()
				? HeartbeatRipple.lift(nextHeart, hearts, HeartbeatRipple.beatsDone(anchorBeatsLeft, guiTicks() - anchorTick, bpm), bpm)
				: 0;
		return heartLift;
	}

	//the fill drawn over the same heart
	public static int heartLift()
	{
		return heartLift;
	}

	private static float beatsLeft()
	{
		return anchorBeatsLeft - (guiTicks() - anchorTick) * bpm / ShardbladeSummons.TICKS_PER_MINUTE;
	}

	private static int guiTicks()
	{
		return Minecraft.getInstance().gui.getGuiTicks();
	}
}
