/*
 * File updated ~ 29 - 10 - 2023 ~ Leaf
 */

package leaf.cosmere.hemalurgy.common.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.common.investiture.InvestitureClock;
import leaf.cosmere.hemalurgy.common.capabilities.HemalurgyItemCapabilities;
import leaf.cosmere.hemalurgy.common.items.IHemalurgicInfo;
import leaf.cosmere.hemalurgy.common.registries.HemalurgyDataComponents;
import leaf.cosmere.hemalurgy.common.registries.HemalurgyLootFunctions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class InvestSpikeLootFunction extends LootItemConditionalFunction
{
	public static final MapCodec<InvestSpikeLootFunction> CODEC = RecordCodecBuilder.mapCodec(
			inst -> commonFields(inst).apply(inst, InvestSpikeLootFunction::new));

	protected InvestSpikeLootFunction(List<LootItemCondition> conditionsIn)
	{
		super(conditionsIn);
	}


	@Override
	public LootItemFunctionType<InvestSpikeLootFunction> getType()
	{
		return HemalurgyLootFunctions.INVEST_SPIKE.get();
	}

	@Override
	protected ItemStack run(ItemStack stack, LootContext lootContext)
	{
		invest(stack, lootContext);

		//looted spikes start at the leak floor
		if (stack.has(HemalurgyDataComponents.SPIKE_POWERS.get()))
		{
			final long longAgo = InvestitureClock.now() - IHemalurgicInfo.SPIKE_LEAK_TICKS;
			stack.set(HemalurgyDataComponents.SPIKE_REMOVED_AT.get(), longAgo);
		}
		return stack;
	}

	private static void invest(ItemStack stack, LootContext lootContext)
	{
		final IHemalurgicInfo item = HemalurgyItemCapabilities.getSpike(stack);
		if (item == null)
		{
			return;
		}

		final Metals.MetalType spikeMetalType = item.getSpikeMetalType(stack);

		if (spikeMetalType == null || !spikeMetalType.hasHemalurgicEffect())
		{
			return;
		}

		final float strengthLevel = Mth.clamp(5 + lootContext.getLuck(), 1, 10);

		//non-power spikes store attribute bonuses
		switch (spikeMetalType)
		{
			case IRON:
				//attack damage
				item.Invest(stack, spikeMetalType, strengthLevel, UUID.randomUUID());
				return;
			case TIN:
			case COPPER:
			case CHROMIUM:
				//night vision, xp rate, luck
				item.Invest(stack, spikeMetalType, strengthLevel / 10f, UUID.randomUUID());
				return;
			case ALUMINUM:
			case ZINC:
			case DURALUMIN:
			case NICROSIL:
				//no hemalurgic attribute to invest
				return;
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
				final int index = lootContext.getRandom().nextInt(validStealTypes.size());
				stealType = Optional.of(validStealTypes.get(index));
			}
		}

		if (stealType.isEmpty())
		{
			CosmereAPI.logger.error(spikeMetalType + " has empty Stealtype on trying to invest spike loot");
			return;
		}

		Manifestation allomancyMani = CosmereAPI.manifestationRegistry().get(ResourceLocation.fromNamespaceAndPath("allomancy", stealType.get().getName()));
		Manifestation feruchemyMani = CosmereAPI.manifestationRegistry().get(ResourceLocation.fromNamespaceAndPath("feruchemy", stealType.get().getName()));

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
	}
}
