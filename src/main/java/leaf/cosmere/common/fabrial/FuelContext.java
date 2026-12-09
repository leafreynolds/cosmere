/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.common.fabrial;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.Optional;

//which furnace is ticking, so a fabrial used as fuel knows where it's paying from
//the item fuel hooks get no level or position of their own
public final class FuelContext
{
	public record Burner(Level level, BlockPos pos)
	{
	}

	private static final ThreadLocal<Burner> CURRENT = new ThreadLocal<>();

	private FuelContext()
	{
	}

	public static Optional<Burner> current()
	{
		return Optional.ofNullable(CURRENT.get());
	}

	public static void enter(Level level, BlockPos pos)
	{
		CURRENT.set(new Burner(level, pos));
	}

	public static void exit()
	{
		CURRENT.remove();
	}
}
