/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.investiture;

import leaf.cosmere.api.fabrial.IInvestedDevice;
import leaf.cosmere.api.investiture.*;
import leaf.cosmere.common.cap.item.CosmereItemCapabilities;
import leaf.cosmere.surgebinding.common.gems.Gems;
import net.minecraft.world.item.ItemStack;

//every amount here is in investiture units
public final class Stormlight
{
	public static final InvestitureKey KEY = InvestitureKey.of(ShardSet.of(Shard.HONOR), Planet.ROSHAR);

	private Stormlight()
	{
	}

	//gems and plate take lifelight, towerlight and voidlight too,
	//basically anything tied to roshar
	public static boolean isRosharan(InvestitureKey key)
	{
		return key.planet().filter(planet -> planet == Planet.ROSHAR).isPresent();
	}

	public static IInvestitureStore store(ItemStack stack)
	{
		return CosmereItemCapabilities.getInvestitureStore(stack);
	}

	public static long stored(ItemStack stack)
	{
		IInvestitureStore store = store(stack);
		return store == null ? 0L : store.amountOf(KEY);
	}

	//how much light the stack could still take
	public static long space(ItemStack stack)
	{
		IInvestitureStore store = store(stack);
		return store == null ? 0L : store.insert(KEY, Long.MAX_VALUE / 2, true);
	}

	//returns how much was actually taken out
	public static long extract(ItemStack stack, long units, boolean simulate)
	{
		IInvestitureStore store = store(stack);
		if (store == null || units <= 0)
		{
			return 0L;
		}
		return store.extract(KEY, units, simulate);
	}

	//a highstorm fills a gem almost at once, a twentieth of what it holds each tick
	public static void fillInHighstorm(ItemStack stack)
	{
		IInvestitureStore store = store(stack);
		if (store != null)
		{
			store.insert(KEY, Math.max(1L, store.capacity() / 20), false);
		}
	}

	//gems, and fabrials made for roshar since they hold a gem
	public static boolean chargesInHighstorm(ItemStack stack)
	{
		if (Gems.isGem(stack))
		{
			return true;
		}
		return stack.getItem() instanceof IInvestedDevice device && device.planets().contains(Planet.ROSHAR);
	}

	//returns how much was actually put in
	public static long insert(ItemStack stack, long units, boolean simulate)
	{
		IInvestitureStore store = store(stack);
		if (store == null || units <= 0)
		{
			return 0L;
		}
		return store.insert(KEY, units, simulate);
	}

	//costs on the plate come out of whatever light it holds
	public static long extractAny(IInvestitureStore store, long units)
	{
		long remaining = units;
		long taken = 0L;
		for (StoredInvestiture stored : store.contents())
		{
			if (remaining <= 0)
			{
				break;
			}
			long got = store.extract(stored.key(), remaining, false);
			taken += got;
			remaining -= got;
		}
		return taken;
	}
}
