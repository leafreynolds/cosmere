/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.common.investiture;

import leaf.cosmere.api.investiture.*;
import net.neoforged.neoforge.common.NeoForge;

import java.util.*;
import java.util.function.Predicate;

//how effects are paid for, all or nothing
public final class InvestiturePayments
{
	private record Move(IInvestitureStore store, InvestitureKey key, long amount)
	{
	}

	private InvestiturePayments()
	{
	}

	//takes cost from the spender's stores in reach order, or takes nothing if it can't all be paid
	public static boolean pay(ISpender spender, long cost, Predicate<InvestitureKey> accepts)
	{
		if (cost <= 0 || spender.paysNothing())
		{
			return true;
		}

		final List<Move> plan = planPayment(spender, cost, accepts);
		if (plan == null)
		{
			return false;
		}

		Map<InvestitureKey, Long> spent = new LinkedHashMap<>();
		for (Move move : plan)
		{
			long taken = move.store().extract(move.key(), move.amount(), false);
			spent.merge(move.key(), taken, Long::sum);
		}

		List<StoredInvestiture> spentList = new ArrayList<>();
		spent.forEach((key, amount) -> spentList.add(new StoredInvestiture(key, amount)));
		NeoForge.EVENT_BUS.post(new InvestitureSpentEvent(spender, spentList));
		return true;
	}

	public static boolean canPay(ISpender spender, long cost, Predicate<InvestitureKey> accepts)
	{
		return cost <= 0 || spender.paysNothing() || planPayment(spender, cost, accepts) != null;
	}

	//puts amount into the spender's stores in reach order, or nothing if it doesn't all fit
	public static boolean store(ISpender spender, InvestitureKey key, long amount)
	{
		if (amount <= 0)
		{
			return true;
		}

		final List<Move> plan = planStore(spender, key, amount);
		if (plan == null)
		{
			return false;
		}

		for (Move move : plan)
		{
			move.store().insert(move.key(), move.amount(), false);
		}
		return true;
	}

	public static boolean canStore(ISpender spender, InvestitureKey key, long amount)
	{
		return amount <= 0 || planStore(spender, key, amount) != null;
	}

	//your own keyed charge first
	private static List<StoredInvestiture> keyedFirst(List<StoredInvestiture> contents)
	{
		List<StoredInvestiture> sorted = new ArrayList<>(contents);
		sorted.sort(Comparator.comparing(stored -> stored.key().identity().isEmpty()));
		return sorted;
	}

	//null when the spender's stores can't take it all
	private static List<Move> planStore(ISpender spender, InvestitureKey key, long amount)
	{
		List<Move> plan = new ArrayList<>();
		long remaining = amount;
		for (IInvestitureStore store : spender.reachableStores())
		{
			long fits = store.insert(key, remaining, true);
			if (fits > 0)
			{
				plan.add(new Move(store, key, fits));
				remaining -= fits;
			}
			if (remaining == 0)
			{
				return plan;
			}
		}
		return null;
	}

	//null when the spender can't reach enough to cover the cost
	private static List<Move> planPayment(ISpender spender, long cost, Predicate<InvestitureKey> accepts)
	{
		final AccessList access = spender.access();
		List<Move> plan = new ArrayList<>();
		double remaining = cost;

		for (IInvestitureStore store : spender.reachableStores())
		{
			List<InvestitureKey> seen = new ArrayList<>();
			for (StoredInvestiture stored : keyedFirst(store.contents()))
			{
				final InvestitureKey key = stored.key();
				if (seen.contains(key) || !accepts.test(key) || !access.canAccess(key))
				{
					continue;
				}
				seen.add(key);

				final double efficiency = spender.efficiency(key);
				if (efficiency <= 0)
				{
					continue;
				}

				long available = store.extract(key, (long) Math.ceil(remaining / efficiency), true);
				if (available > 0)
				{
					plan.add(new Move(store, key, available));
					remaining -= available * efficiency;
				}
				//stacked stores round up, so a payment can come out a lil over
				if (remaining <= 0)
				{
					return plan;
				}
			}
		}
		return null;
	}
}
