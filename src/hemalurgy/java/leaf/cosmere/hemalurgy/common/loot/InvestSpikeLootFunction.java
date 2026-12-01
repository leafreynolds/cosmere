/*
 * File updated ~ 29 - 10 - 2023 ~ Leaf
 */

package leaf.cosmere.hemalurgy.common.loot;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.hemalurgy.common.items.HemalurgicSpikeItem;
import leaf.cosmere.hemalurgy.common.registries.HemalurgyLootFunctions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public class InvestSpikeLootFunction extends LootItemConditionalFunction
{

	protected InvestSpikeLootFunction(LootItemCondition[] conditionsIn)
	{
		super(conditionsIn);
	}


	@Override
	public LootItemFunctionType getType()
	{
		return HemalurgyLootFunctions.INVEST_SPIKE.get();
	}

	@Override
	protected ItemStack run(ItemStack stack, LootContext lootContext)
	{
		if (!(stack.getItem() instanceof HemalurgicSpikeItem item))
		{
			return stack;
		}

		final Metals.MetalType spikeMetalType = item.getMetalType();

		if (!spikeMetalType.hasHemalurgicEffect())
		{
			return stack;
		}

		final float strengthLevel = Mth.clamp(5 + lootContext.getLuck(), 1, 10);
		final float hemalurgicDecay = 0.7f;

		// Non-power spikes store direct attribute bonuses rather than manifestations
		switch (spikeMetalType)
		{
			case IRON:
				// Physical strength (attack damage), scaled with 70% hemalurgic efficiency
				item.Invest(stack, spikeMetalType, strengthLevel * hemalurgicDecay, UUID.randomUUID());
				return stack;
			case TIN:
			case COPPER:
			case CHROMIUM:
				// Senses (night vision), mental fortitude (xp rate), and fortune (luck)
				item.Invest(stack, spikeMetalType, (strengthLevel / 10f) * hemalurgicDecay, UUID.randomUUID());
				return stack;
			case ALUMINUM:
			case ZINC:
			case DURALUMIN:
			case NICROSIL:
				// Aluminum works without investment; others do not yet have implemented hemalurgic attributes
				return stack;
		}

		Collection<Metals.MetalType> hemalurgyStealWhitelist = spikeMetalType.getHemalurgyStealWhitelist();

		Optional<Metals.MetalType> stealType = Optional.empty();
		if (hemalurgyStealWhitelist != null)
		{
			var validStealTypes = hemalurgyStealWhitelist
					.stream()
					.filter(Metals.MetalType::hasAssociatedManifestation)
					.toList();
			if (!validStealTypes.isEmpty())
			{
				stealType = Optional.of(validStealTypes.get(lootContext.getRandom().nextInt(validStealTypes.size())));
			}
		}

		if (stealType.isEmpty())
		{
			CosmereAPI.logger.error(spikeMetalType + " has empty Stealtype on trying to invest spike loot");
			return stack;
		}

		Manifestation allomancyMani = CosmereAPI.manifestationRegistry().getValue(new ResourceLocation("allomancy", stealType.get().getName()));
		Manifestation feruchemyMani = CosmereAPI.manifestationRegistry().getValue(new ResourceLocation("feruchemy", stealType.get().getName()));

		switch (spikeMetalType)
		{
			//steals allomantic abilities
			case STEEL:
			case BRONZE:
			case CADMIUM:
			case ELECTRUM:
			{
				if (allomancyMani != null)
				{
					item.Invest(stack, allomancyMani, strengthLevel, UUID.randomUUID());
				}
			}
			break;
			//steals feruchemical abilities
			case PEWTER:
			case BRASS:
			case BENDALLOY:
			case GOLD:
			{
				if (feruchemyMani != null)
				{
					item.Invest(stack, feruchemyMani, strengthLevel, UUID.randomUUID());
				}
			}
			break;
			case ATIUM:
			{
				boolean isAllomancy = lootContext.getRandom().nextBoolean();
				Manifestation manifestation = isAllomancy ? allomancyMani : feruchemyMani;

				if (manifestation != null)
				{
					item.Invest(stack, manifestation, strengthLevel, UUID.randomUUID());
				}
			}
			break;
		}

		return stack;
	}

	public static class Serializer extends LootItemConditionalFunction.Serializer<InvestSpikeLootFunction>
	{
		@Override
		public InvestSpikeLootFunction deserialize(JsonObject jsonObject, JsonDeserializationContext deserializationContext, LootItemCondition[] lootConditions)
		{
			return new InvestSpikeLootFunction(lootConditions);
		}
	}
}