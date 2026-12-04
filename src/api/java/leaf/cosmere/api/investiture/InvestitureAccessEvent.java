/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.api.investiture;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;

//fired on the game bus when an entity's access/connections is being worked out,
//so other modules can add identities or connections it carries
public class InvestitureAccessEvent extends Event
{
	private final LivingEntity entity;
	private final AccessList access;

	public InvestitureAccessEvent(LivingEntity entity, AccessList access)
	{
		this.entity = entity;
		this.access = access;
	}

	public LivingEntity getEntity()
	{
		return entity;
	}

	public AccessList getAccess()
	{
		return access;
	}
}
