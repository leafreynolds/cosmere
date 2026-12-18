package leaf.cosmere.surgebinding.common.highstorm;

import javax.annotation.Nullable;

//progress runs 0 to 1 through the storm at one place
public record StormSample(StormPhase phase, double progress, @Nullable Lap lap)
{
	public static final StormSample NONE = new StormSample(StormPhase.NONE, 0, null);

	public boolean inStorm()
	{
		return phase != StormPhase.NONE;
	}
}
