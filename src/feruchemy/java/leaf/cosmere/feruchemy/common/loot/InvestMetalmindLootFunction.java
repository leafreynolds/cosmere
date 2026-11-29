/*
 * File updated ~ 8 - 10 - 2022 ~ Leaf
 */

package leaf.cosmere.feruchemy.common.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import leaf.cosmere.api.IHasMetalType;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.common.cap.item.CosmereItemCapabilities;
import leaf.cosmere.common.datamaps.CosmereDataMaps;
import leaf.cosmere.common.datamaps.MetalmindProperties;
import leaf.cosmere.common.investiture.FeruchemyCharge;
import leaf.cosmere.feruchemy.common.registries.FeruchemyLootFunctions;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.List;
import java.util.Optional;

public class InvestMetalmindLootFunction extends LootItemConditionalFunction
{

	public static final MapCodec<InvestMetalmindLootFunction> CODEC = RecordCodecBuilder.mapCodec(
			inst -> commonFields(inst).apply(inst, InvestMetalmindLootFunction::new));

	protected InvestMetalmindLootFunction(List<LootItemCondition> conditionsIn)
	{
		super(conditionsIn);
	}

	@Override
	public LootItemFunctionType<InvestMetalmindLootFunction> getType()
	{
		return FeruchemyLootFunctions.INVEST_METALMIND.get();
	}

	@Override
	protected ItemStack run(ItemStack stack, LootContext lootContext)
	{
		final IInvestitureStore store = CosmereItemCapabilities.getInvestitureStore(stack);
		final Metals.MetalType metalType = metalOf(stack);

		//only metal stores get invested, and nicrosil holds powers rather than charge
		if (store == null || metalType == null || !metalType.hasFeruchemicalEffect() || metalType == Metals.MetalType.NICROSIL)
		{
			return stack;
		}

		final int strengthBeforeLuck = 2 + lootContext.getRandom().nextInt(8);
		final float strengthLevel = Mth.clamp(strengthBeforeLuck + lootContext.getLuck(), 1, 10);

		//found metalminds are unkeyed so whoever finds them can tap them
		long amount = (long) Mth.lerp(strengthLevel / 10, 1, store.capacity());
		store.insert(FeruchemyCharge.key(metalType, Optional.empty()), amount, false);

		return stack;
	}

	private static Metals.MetalType metalOf(ItemStack stack)
	{
		if (stack.getItem() instanceof IHasMetalType hasMetalType)
		{
			return hasMetalType.getMetalType();
		}
		MetalmindProperties properties = CosmereDataMaps.getMetalmindProperties(stack.getItem());
		return properties != null ? properties.metal() : null;
	}
}
