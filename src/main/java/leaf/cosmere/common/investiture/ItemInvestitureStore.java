/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.common.investiture;

import leaf.cosmere.api.investiture.IInvestitureItem;
import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.api.investiture.InvestitureKey;
import leaf.cosmere.api.investiture.StoredInvestiture;
import leaf.cosmere.common.registry.CosmereDataComponents;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

//investiture storage on a stack
//item decides what it holds and how much
//amounts are kept per item so splitting or merging a stack never makes or loses investiture
public class ItemInvestitureStore implements IInvestitureStore
{
	private final ItemStack stack;
	private final IInvestitureItem rules;

	public ItemInvestitureStore(ItemStack stack, IInvestitureItem rules)
	{
		this.stack = stack;
		this.rules = rules;
	}

	public ItemStack getStack()
	{
		return stack;
	}

	private int count()
	{
		return Math.max(1, stack.getCount());
	}

	//what each item holds now, less whatever has leaked since the amounts were last written
	private List<StoredInvestiture> perItem()
	{
		List<StoredInvestiture> saved = stack.getOrDefault(CosmereDataComponents.STORED_INVESTITURE.get(), List.of());
		Long settledAt = stack.get(CosmereDataComponents.INVESTITURE_SETTLED_AT.get());
		long elapsed = settledAt == null ? 0L : InvestitureClock.now() - settledAt;
		if (saved.isEmpty() || elapsed <= 0)
		{
			return saved;
		}

		long capacity = rules.getInvestitureCapacity(stack);
		List<StoredInvestiture> left = new ArrayList<>();
		for (StoredInvestiture stored : saved)
		{
			long remaining = stored.amount() - leaked(stored.key(), capacity, elapsed);
			if (remaining > 0)
			{
				left.add(stored.withAmount(remaining));
			}
		}
		return left;
	}

	//a full item empties over its leak time,
	// so it loses the same amount per tick however full it is
	private long leaked(InvestitureKey key, long capacity, long elapsed)
	{
		long leakTicks = rules.getLeakTicks(stack, key);
		if (leakTicks <= 0)
		{
			return 0L;
		}
		if (elapsed >= leakTicks)
		{
			return Long.MAX_VALUE;
		}
		//split so capacity * elapsed can't overflow
		return capacity / leakTicks * elapsed + capacity % leakTicks * elapsed / leakTicks;
	}

	//what the whole stack holds
	@Override
	public List<StoredInvestiture> contents()
	{
		int count = count();
		List<StoredInvestiture> result = new ArrayList<>();
		for (StoredInvestiture stored : perItem())
		{
			result.add(stored.withAmount(stored.amount() * count));
		}
		return result;
	}

	@Override
	public boolean accepts(InvestitureKey key)
	{
		return rules.acceptsInvestiture(stack, key);
	}

	//the item's capacity is per item, so a stack holds that many times over
	@Override
	public long capacity()
	{
		return rules.getInvestitureCapacity(stack) * count();
	}

	@Override
	public long insert(InvestitureKey key, long amount, boolean simulate)
	{
		if (amount <= 0 || !accepts(key))
		{
			return 0L;
		}

		List<StoredInvestiture> perItem = perItem();
		boolean newKind = perItem.stream().noneMatch(stored -> stored.key().equals(key));
		if (newKind && perItem.size() >= rules.getMaxInvestitureKinds(stack))
		{
			return 0L;
		}

		//every item in the stack gets the same share, so round down to a whole share each
		int count = count();
		long space = Math.max(0L, capacity() - totalAmount());
		long perItemShare = Math.min(amount, space) / count;
		if (perItemShare > 0 && !simulate)
		{
			write(adjusted(perItem, key, perItemShare));
		}
		return perItemShare * count;
	}

	@Override
	public long extract(InvestitureKey key, long amount, boolean simulate)
	{
		if (amount <= 0)
		{
			return 0L;
		}

		//round up to a whole share each, so a cost is always fully paid, overpaying by less than one unit per item
		int count = count();
		long perItemHeld = perItemAmountOf(key);
		long perItemShare = Math.min(perItemHeld, (amount + count - 1) / count);
		if (perItemShare > 0 && !simulate)
		{
			write(adjusted(perItem(), key, -perItemShare));
		}
		return perItemShare * count;
	}

	private long perItemAmountOf(InvestitureKey key)
	{
		long total = 0L;
		for (StoredInvestiture stored : perItem())
		{
			if (stored.key().equals(key))
			{
				total += stored.amount();
			}
		}
		return total;
	}

	private static List<StoredInvestiture> adjusted(List<StoredInvestiture> contents, InvestitureKey key, long delta)
	{
		List<StoredInvestiture> result = new ArrayList<>();
		boolean found = false;
		for (StoredInvestiture stored : contents)
		{
			if (!found && stored.key().equals(key))
			{
				found = true;
				long newAmount = stored.amount() + delta;
				//empty are dropped so the slot frees up for another
				if (newAmount > 0)
				{
					result.add(stored.withAmount(newAmount));
				}
			}
			else
			{
				result.add(stored);
			}
		}
		if (!found && delta > 0)
		{
			result.add(new StoredInvestiture(key, delta));
		}
		return result;
	}

	private void write(List<StoredInvestiture> contents)
	{
		if (contents.isEmpty())
		{
			stack.remove(CosmereDataComponents.STORED_INVESTITURE.get());
			stack.remove(CosmereDataComponents.INVESTITURE_SETTLED_AT.get());
		}
		else
		{
			stack.set(CosmereDataComponents.STORED_INVESTITURE.get(), List.copyOf(contents));
			stack.set(CosmereDataComponents.INVESTITURE_SETTLED_AT.get(), InvestitureClock.now());
		}
	}
}
