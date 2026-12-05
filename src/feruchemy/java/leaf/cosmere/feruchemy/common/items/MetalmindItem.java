/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.feruchemy.common.items;

import leaf.cosmere.api.Metals;
import leaf.cosmere.api.investiture.InvestitureKey;
import leaf.cosmere.common.investiture.FeruchemyCharge;
import leaf.cosmere.common.items.MetalCurioStoreItem;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;

import java.util.Optional;

//a metalmind holds one metal's feruchemical charge, and as much of it as its metal allows
public abstract class MetalmindItem extends MetalCurioStoreItem
{
	public MetalmindItem(Metals.MetalType metalType)
	{
		super(metalType);
	}

	@Override
	public boolean acceptsInvestiture(ItemStack stack, InvestitureKey key)
	{
		return FeruchemyCharge.isChargeFor(key, getMetalType());
	}

	//right click puts it on like armour, curios picks the slot from its tag
	@Override
	public boolean canEquipFromUse(SlotContext slotContext, ItemStack stack)
	{
		return true;
	}

	//creative and loot metalminds are unkeyed so anyone with the power can tap them
	@Override
	protected InvestitureKey getFilledKey(ItemStack stack)
	{
		return FeruchemyCharge.key(getMetalType(), Optional.empty());
	}
}
