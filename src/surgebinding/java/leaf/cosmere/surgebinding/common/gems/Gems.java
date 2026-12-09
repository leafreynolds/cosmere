/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.gems;

import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.surgebinding.common.datamaps.SurgebindingDataMaps;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDataComponents;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Optional;

//every gem, holds and leaks stormlight by the same rules
public final class Gems
{
	//whole stones counted in chips,
	//a small one is a few times a marble,
	//a large gemheart is two fists across
	public static final int SMALL_VOLUME = 180;
	public static final int MEDIUM_VOLUME = 2500;
	public static final int LARGE_VOLUME = 50_000;

	//a chip's worth of gem holds this much once cut, an uncut stone holds half
	public static final int CUT_BEU_PER_CHIP = 4;
	public static final int UNCUT_BEU_PER_CHIP = 2;

	public static final long DAY = 24000L;

	private Gems()
	{
	}

	public static Optional<GemData> of(ItemStack stack)
	{
		return Optional.ofNullable(get(stack));
	}

	@Nullable
	public static GemData get(ItemStack stack)
	{
		if (stack.isEmpty())
		{
			return null;
		}
		GemData mapped = fromDataMap(stack);
		if (mapped != null)
		{
			return mapped;
		}
		return stack.getItem() instanceof IGemItem gem ? gem.getGemData() : null;
	}

	@Nullable
	public static GemData fromDataMap(ItemStack stack)
	{
		return stack.getItemHolder().getData(SurgebindingDataMaps.GEM);
	}

	public static boolean isGem(ItemStack stack)
	{
		return get(stack) != null;
	}

	public static int volumeOf(Roshar.GemSize size)
	{
		return switch (size)
		{
			case SMALL -> SMALL_VOLUME;
			case MEDIUM -> MEDIUM_VOLUME;
			case LARGE -> LARGE_VOLUME;
		};
	}

	//the biggest size the volume reaches, anything less than a medium counts as small
	public static Roshar.GemSize sizeOf(int volume)
	{
		if (volume >= LARGE_VOLUME)
		{
			return Roshar.GemSize.LARGE;
		}
		return volume >= MEDIUM_VOLUME ? Roshar.GemSize.MEDIUM : Roshar.GemSize.SMALL;
	}

	//per item, in investiture units
	public static long capacity(GemData data)
	{
		int perChip = data.form() == GemForm.UNCUT ? UNCUT_BEU_PER_CHIP : CUT_BEU_PER_CHIP;
		return InvestitureUnits.fromBeu((double) data.volume() * perChip);
	}

	public static GemCut cutOf(ItemStack stack)
	{
		return stack.getOrDefault(SurgebindingDataComponents.GEM_CUT.get(), GemCut.FINE);
	}

	//ticks for a full gem to go dun, 0 for never
	//a sphere lasts about a week,
	//a whole cut gem longer the bigger it is,
	//the king's drop size about a month
	public static long leakTicks(GemData data, ItemStack stack)
	{
		return switch (data.form())
		{
			case SPHERE -> 5 * DAY;
			case UNCUT -> DAY;
			case CUT ->
			{
				long base = switch (sizeOf(data.volume()))
				{
					case SMALL -> 10 * DAY;
					case MEDIUM -> 20 * DAY;
					case LARGE -> 30 * DAY;
				};
				yield (long) (base * cutOf(stack).leakTimeScale());
			}
		};
	}
}
