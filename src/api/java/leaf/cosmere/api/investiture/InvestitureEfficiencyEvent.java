/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api.investiture;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;

//fired on the game bus when a payment needs to know how well an entity uses a kind of investiture
//sub mods scale it, like surgebinding by ideal. 1 is 100% efficient
public class InvestitureEfficiencyEvent extends Event
{
	private final LivingEntity entity;
	private final InvestitureKey key;
	private double efficiency = 1;

	public InvestitureEfficiencyEvent(LivingEntity entity, InvestitureKey key)
	{
		this.entity = entity;
		this.key = key;
	}

	public LivingEntity getEntity()
	{
		return entity;
	}

	public InvestitureKey getKey()
	{
		return key;
	}

	public double getEfficiency()
	{
		return efficiency;
	}

	public void scale(double factor)
	{
		efficiency *= factor;
	}
}
