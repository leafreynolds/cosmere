/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.investiture;

import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.api.investiture.InvestitureKey;
import leaf.cosmere.api.investiture.StoredInvestiture;
import leaf.cosmere.common.investiture.InvestitureClock;
import leaf.cosmere.common.registry.CosmereDataComponents;
import leaf.cosmere.sandmastery.common.registries.SandmasteryDataComponents;
import net.minecraft.world.item.ItemStack;

import java.util.List;

//the pouch keeps layer counts, so every layer of sand can hold one layer's worth of charge
public class SandPouchInvestitureStore implements IInvestitureStore
{
	private final ItemStack stack;

	public SandPouchInvestitureStore(ItemStack stack)
	{
		this.stack = stack;
	}

	public int getTotalLayers()
	{
		return Math.max(0, stack.getOrDefault(SandmasteryDataComponents.SAND_LAYERS.get(), 0));
	}

	//every charged layer turns black together, two days after the pouch was last charged
	public int getChargedLayers()
	{
		Long chargedAt = stack.get(CosmereDataComponents.INVESTITURE_SETTLED_AT.get());
		if (chargedAt != null && InvestitureClock.now() - chargedAt >= SandCharge.LEAK_TICKS)
		{
			return 0;
		}
		return Math.clamp(stack.getOrDefault(SandmasteryDataComponents.CHARGED_SAND_LAYERS.get(), 0), 0, getTotalLayers());
	}

	private void setChargedLayers(int layers)
	{
		stack.set(SandmasteryDataComponents.CHARGED_SAND_LAYERS.get(), layers);
	}

	@Override
	public List<StoredInvestiture> contents()
	{
		final int charged = getChargedLayers();
		return charged > 0 ? List.of(new StoredInvestiture(SandCharge.KEY, charged * SandCharge.UNITS_PER_LAYER))
		                   : List.of();
	}

	@Override
	public boolean accepts(InvestitureKey key)
	{
		return SandCharge.isSandCharge(key);
	}

	@Override
	public long capacity()
	{
		return getTotalLayers() * SandCharge.UNITS_PER_LAYER;
	}

	//a layer is either charged or not, so only whole layers go in
	@Override
	public long insert(InvestitureKey key, long amount, boolean simulate)
	{
		if (amount <= 0 || stack.isEmpty() || !accepts(key))
		{
			return 0L;
		}

		final int charged = getChargedLayers();
		final int layers = (int) Math.min(amount / SandCharge.UNITS_PER_LAYER, getTotalLayers() - charged);
		if (layers > 0 && !simulate)
		{
			setChargedLayers(charged + layers);
			stack.set(CosmereDataComponents.INVESTITURE_SETTLED_AT.get(), InvestitureClock.now());
		}
		return layers * SandCharge.UNITS_PER_LAYER;
	}

	//and only whole layers come out, the manifestation carries the remainder as debt
	@Override
	public long extract(InvestitureKey key, long amount, boolean simulate)
	{
		if (amount <= 0 || stack.isEmpty() || !accepts(key))
		{
			return 0L;
		}

		final int charged = getChargedLayers();
		final int layers = (int) Math.min(amount / SandCharge.UNITS_PER_LAYER, charged);
		if (layers > 0 && !simulate)
		{
			setChargedLayers(charged - layers);
		}
		return layers * SandCharge.UNITS_PER_LAYER;
	}
}
