/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api.investiture;

import java.util.List;

//anything that holds investiture, amounts in InvestitureUnits
public interface IInvestitureStore
{
	List<StoredInvestiture> contents();

	boolean accepts(InvestitureKey key);

	long capacity();

	//returns how much was (or would be) put in
	long insert(InvestitureKey key, long amount, boolean simulate);

	//returns how much was (or would be) taken out
	long extract(InvestitureKey key, long amount, boolean simulate);

	default long amountOf(InvestitureKey key)
	{
		long total = 0L;
		for (StoredInvestiture stored : contents())
		{
			if (stored.key().equals(key))
			{
				total += stored.amount();
			}
		}
		return total;
	}

	default long totalAmount()
	{
		long total = 0L;
		for (StoredInvestiture stored : contents())
		{
			total += stored.amount();
		}
		return total;
	}
}
