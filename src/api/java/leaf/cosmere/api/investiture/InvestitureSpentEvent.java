/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api.investiture;

import net.neoforged.bus.api.Event;

import java.util.List;

//fired on the game bus whenever a cost is paid, so other modules can react to investiture being used nearby
//that's right baby, we firing events now!
public class InvestitureSpentEvent extends Event
{
	private final ISpender spender;
	private final List<StoredInvestiture> spent;

	public InvestitureSpentEvent(ISpender spender, List<StoredInvestiture> spent)
	{
		this.spender = spender;
		this.spent = List.copyOf(spent);
	}

	public ISpender getSpender()
	{
		return spender;
	}

	//one entry per key that was drawn from
	public List<StoredInvestiture> getSpent()
	{
		return spent;
	}

	public long getTotalSpent()
	{
		long total = 0L;
		for (StoredInvestiture stored : spent)
		{
			total += stored.amount();
		}
		return total;
	}
}
