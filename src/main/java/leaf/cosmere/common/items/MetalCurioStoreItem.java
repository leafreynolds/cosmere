/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.common.items;

import leaf.cosmere.api.Constants;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.IHasMetalType;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.investiture.MetalStorage;
import leaf.cosmere.common.properties.PropTypes;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

//an equippable piece of metal that holds investiture, like a metalmind or a spike
public abstract class MetalCurioStoreItem extends InvestitureItemBase implements IHasMetalType, ICurioItem
{
	private final Metals.MetalType metalType;

	public MetalCurioStoreItem(Metals.MetalType metalType)
	{
		super(PropTypes.Items.ONE.get().rarity(metalType.getRarity()));
		this.metalType = metalType;
	}

	//how much metal went into it, MetalStorage turns that into a size class
	public abstract int getMetalNuggets(ItemStack stack);

	@Override
	public Metals.MetalType getMetalType()
	{
		return this.metalType;
	}

	//unkeyed charge and charge keyed to someone can sit side by side
	@Override
	public int getMaxInvestitureKinds(ItemStack stack)
	{
		return 2;
	}

	//metal charge is keyed to whoever stored it, unless they stored identity too
	@Override
	protected boolean isKeyable(ItemStack stack)
	{
		return true;
	}

	@Override
	public long getInvestitureCapacity(ItemStack stack)
	{
		return MetalStorage.capacityForNuggets(getMetalNuggets(stack));
	}

	@Override
	public boolean makesPiglinsNeutral(SlotContext slotContext, ItemStack stack)
	{
		return makesPiglinsNeutral(stack, slotContext.entity());
	}

	@Override
	public boolean makesPiglinsNeutral(ItemStack stack, LivingEntity wearer)
	{
		return this.metalType == Metals.MetalType.GOLD;
	}

	@Override
	public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack)
	{
		ICurioItem.super.onUnequip(slotContext, newStack, stack);
		if (this.metalType == Metals.MetalType.NICROSIL)
		{
			clearNicrosilPowers(slotContext.entity());
		}
	}

	//taking off nicrosil takes away the powers it was granting
	public static void clearNicrosilPowers(LivingEntity entity)
	{
		SpiritwebCapability.get(entity).ifPresent(data ->
		{
			for (Manifestation manifestation : CosmereAPI.manifestationRegistry())
			{
				Holder<Attribute> attribute = manifestation.getAttribute();
				if (attribute == null)
				{
					continue;
				}
				final AttributeInstance attributeInstance = data.getLiving().getAttribute(attribute);
				if (attributeInstance != null)
				{
					attributeInstance.removeModifier(ResourceLocation.fromNamespaceAndPath("cosmere", "feru_nicrosil_" + Constants.NBT.FERU_NICROSIL_UUID));
				}
			}
		});
	}
}
