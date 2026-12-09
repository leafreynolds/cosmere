/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.common.investiture;

import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.util.thread.EffectiveSide;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.function.LongSupplier;

//game time for working out leaks, every dimension shares the overworld's clock
public final class InvestitureClock
{
	//client side tracking of the same clock
	private static LongSupplier clientClock = () -> 0L;

	private InvestitureClock()
	{
	}

	public static void setClientClock(LongSupplier clock)
	{
		clientClock = clock;
	}

	public static long now()
	{
		if (EffectiveSide.get().isClient())
		{
			return clientClock.getAsLong();
		}
		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
		return server == null ? 0L : server.overworld().getGameTime();
	}
}
