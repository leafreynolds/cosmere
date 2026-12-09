/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.feruchemy.common.items;

import com.google.common.collect.Multimap;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.IHasMetalType;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.helpers.CompoundNBTHelper;
import leaf.cosmere.api.helpers.StackNBTHelper;
import leaf.cosmere.api.investiture.InvestitureKey;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.common.investiture.FeruchemyCharge;
import leaf.cosmere.feruchemy.common.Feruchemy;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

//worn in the medallion slot
public class BandsOfMourningItem extends MedallionMetalmindItem
{
	private static final String STORED_INVESTITURE = "StoredInvestiture";
	private static final double CAPACITY_BEU = 100_000;

	public BandsOfMourningItem()
	{
		super(Metals.MetalType.HARMONIUM);
	}

	@Override
	public void addFilled(CreativeModeTab.Output output)
	{
		ItemStack fullPower = new ItemStack(this);
		long perMetal = getInvestitureCapacity(fullPower) / feruchemicalMetals().size();
		for (Metals.MetalType metal : feruchemicalMetals())
		{
			getStore(fullPower).insert(FeruchemyCharge.key(metal, Optional.empty()), perMetal, false);
		}

		CompoundTag nbt = StackNBTHelper.getCompound(fullPower, STORED_INVESTITURE, false);

		for (Manifestation manifestation : CosmereAPI.manifestationRegistry())
		{
			final String attributeRegistryName = manifestation.getRegistryName().toString();

			if (manifestation instanceof IHasMetalType)
			{
				nbt.putDouble(attributeRegistryName, 20);
			}
		}

		StackNBTHelper.setCompound(fullPower, STORED_INVESTITURE, nbt);

		output.accept(fullPower);
	}

	@Override
	public long getInvestitureCapacity(ItemStack stack)
	{
		return InvestitureUnits.fromBeu(CAPACITY_BEU);
	}

	@Override
	public boolean acceptsInvestiture(ItemStack stack, InvestitureKey key)
	{
		return feruchemicalMetals().stream().anyMatch(metal -> FeruchemyCharge.isChargeFor(key, metal));
	}

	//unkeyed and keyed charge for each metal
	@Override
	public int getMaxInvestitureKinds(ItemStack stack)
	{
		return feruchemicalMetals().size() * 2;
	}

	private static List<Metals.MetalType> feruchemicalMetals()
	{
		return Arrays.stream(Metals.MetalType.values()).filter(Metals.MetalType::hasFeruchemicalEffect).toList();
	}


	@Override
	public Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(SlotContext slotContext, ResourceLocation location, ItemStack stack)
	{
		Multimap<Holder<Attribute>, AttributeModifier> attributeModifiers = super.getAttributeModifiers(slotContext, location, stack);
		CompoundTag nbt = StackNBTHelper.getCompound(stack, STORED_INVESTITURE, false);

		for (Manifestation manifestation : CosmereAPI.manifestationRegistry())
		{
			Holder<Attribute> attribute = manifestation.getAttribute();
			final ResourceLocation manifestationName = manifestation.getRegistryName();
			final String attributeRegistryName = manifestationName.toString();
			if (!CompoundNBTHelper.verifyExistance(nbt, attributeRegistryName) || attribute == null)
			{
				continue;
			}

			attributeModifiers.put(
					attribute,
					new AttributeModifier(
							//modifier ids are resource locations now
							// so a manifestation name isn't a legal path on its own
							Feruchemy.rl("bands_of_mourning/" + manifestationName.getNamespace() + "/" + manifestationName.getPath()),
							CompoundNBTHelper.getDouble(
									nbt,
									attributeRegistryName,
									0),
							AttributeModifier.Operation.ADD_VALUE));

		}

		return attributeModifiers;
	}
}
