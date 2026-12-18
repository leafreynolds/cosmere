/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api.investiture;

import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

//anything that pays costs like players, fabrials/machines, etc
public interface ISpender
{
	AccessList access();

	//in the order they should be paid from
	//self, things they're touching and so on
	List<IInvestitureStore> reachableStores();

	Level level();

	Vec3 position();

	//a surgebinder in a highstorm, a herald, or whatever else that doesn't have to pay
	default boolean paysNothing()
	{
		return false;
	}

	//how much of a cost one BEU of this kind covers for this spender, 0.5 needs twice as much, 2 needs half
	//a radiant of a higher ideal wastes less stormlight than one who just swore the first
	default double efficiency(InvestitureKey key)
	{
		return 1;
	}
}
