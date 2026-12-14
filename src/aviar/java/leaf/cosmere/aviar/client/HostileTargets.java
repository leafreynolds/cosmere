package leaf.cosmere.aviar.client;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;

import java.util.Collection;

//entity ids of mobs targeting the local player, as last sent by the server
public final class HostileTargets
{
	private static IntSet ids = new IntOpenHashSet();

	private HostileTargets()
	{
	}

	public static void set(Collection<Integer> entityIds)
	{
		ids = new IntOpenHashSet(entityIds);
	}

	public static void clear()
	{
		ids = new IntOpenHashSet();
	}

	public static boolean contains(int entityId)
	{
		return ids.contains(entityId);
	}
}
