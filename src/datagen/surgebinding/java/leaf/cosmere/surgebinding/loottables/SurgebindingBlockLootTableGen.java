/*
 * File updated ~ 8 - 10 - 2024 ~ Leaf
 */

package leaf.cosmere.surgebinding.loottables;

import leaf.cosmere.surgebinding.common.blocks.plants.LavisPolypBlock;
import net.minecraft.advancements.critereon.StatePropertiesPredicate;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.providers.IBlockProvider;
import leaf.cosmere.loottables.BaseBlockLootTables;
import leaf.cosmere.surgebinding.common.blocks.CremLayerBlock;
import leaf.cosmere.surgebinding.common.blocks.GemCuttingStationBlock;
import leaf.cosmere.surgebinding.common.blocks.GemOreBlock;
import leaf.cosmere.surgebinding.common.blocks.SapphireClusterBlock;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.StatePropertiesPredicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.MatchTool;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

public class SurgebindingBlockLootTableGen extends BaseBlockLootTables
{
	public SurgebindingBlockLootTableGen(HolderLookup.Provider provider)
	{
		super(provider);
	}

	@Override
	protected void generate()
	{
		//first catch any blocks that don't drop self, like ores
		for (IBlockProvider itemRegistryObject : SurgebindingBlocks.BLOCKS.getAllBlocks())
		{
			final Block block = itemRegistryObject.getBlock();
			if (block instanceof GemOreBlock oreBlock)
			{
				this.add(oreBlock, (ore) -> createOreDrop(ore, SurgebindingItems.uncut(Roshar.GemSize.SMALL, oreBlock.getGemType())));
			}
			if (block == SurgebindingBlocks.SAPPHIRE_CLUSTER.getBlock())
			{
				this.add(block, (cluster) -> createSilkTouchDispatchTable(cluster, LootItem.lootTableItem(SurgebindingItems.uncut(Roshar.GemSize.SMALL, Roshar.Gemstone.SAPPHIRE)).apply(SetItemCountFunction.setCount(ConstantValue.exactly(4.0F))).apply(ApplyBonusCount.addOreBonusCount(this.registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE))).when(MatchTool.toolMatches(ItemPredicate.Builder.item().of(ItemTags.CLUSTER_MAX_HARVESTABLES))).otherwise(this.applyExplosionDecay(cluster, LootItem.lootTableItem(SurgebindingItems.uncut(Roshar.GemSize.SMALL, Roshar.Gemstone.SAPPHIRE)).apply(SetItemCountFunction.setCount(ConstantValue.exactly(2.0F)))))));
			}
			if (block instanceof SapphireClusterBlock clusterBlock && block != SurgebindingBlocks.SAPPHIRE_CLUSTER.getBlock())
			{
				this.addToSkip(block);
			}
			//only the saw half drops the station
			if (block == SurgebindingBlocks.GEM_CUTTING_STATION.getBlock())
			{
				this.add(block, station -> createSinglePropConditionTable(
						station,
						GemCuttingStationBlock.PART,
						GemCuttingStationBlock.Part.SAW));
			}
			//one crem per layer
			if (block instanceof CremLayerBlock)
			{
				this.add(block, this::cremDrops);
			}
			//breaks to cobble like stone
			if (block == SurgebindingBlocks.PACKED_CREM.getBlock())
			{
				this.add(block, packed -> createSingleItemTableWithSilkTouch(packed,
						SurgebindingBlocks.CREM_COBBLE.getBlock()));
			}
			if (block == SurgebindingBlocks.BUDDING_SAPPHIRE.getBlock())
			{
				this.addToSkip(block);
			}
			//drops its gemheart in code
			if (block == SurgebindingBlocks.CHASMFIEND_CHRYSALIS_CORE.getBlock())
			{
				this.addToSkip(block);
			}
		}

		this.add(SurgebindingBlocks.LARGE_ROCKBUD.getBlock(), this::largeRockbud);

		//grass only comes away with shears
		this.add(SurgebindingBlocks.ROSHARAN_GRASS.getBlock(), BlockLootSubProvider::createShearsOnlyDrop);
		this.add(SurgebindingBlocks.LAVIS_POLYP.getBlock(), this::lavisPolyp);

		//then make the rest drop themselves.
		dropSelf(SurgebindingBlocks.BLOCKS.getAllBlocks());
	}

	private LootTable.Builder cremDrops(Block block)
	{
		final LootPoolSingletonContainer.Builder<?> drop = LootItem.lootTableItem(block);
		for (int layers = 1; layers <= CremLayerBlock.MAX_LAYERS; layers++)
		{
			drop.apply(SetItemCountFunction.setCount(ConstantValue.exactly(layers))
					.when(LootItemBlockStatePropertyCondition.hasBlockStateProperties(block)
							.setProperties(StatePropertiesPredicate.Builder.properties()
									.hasProperty(CremLayerBlock.LAYERS, layers))));
		}
		return LootTable.lootTable().withPool(applyExplosionCondition(block, LootPool.lootPool()
				.setRolls(ConstantValue.exactly(1))
				.add(drop)));
	}

	//ripe clean polyps are full of grain
	private LootTable.Builder lavisPolyp(Block block)
	{
		final LootItemCondition.Builder ripe = LootItemBlockStatePropertyCondition.hasBlockStateProperties(block)
				.setProperties(StatePropertiesPredicate.Builder.properties()
						.hasProperty(LavisPolypBlock.AGE, LavisPolypBlock.MAX_AGE)
						.hasProperty(LavisPolypBlock.WORMED, false));
		final var fortune = this.registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE);
		return applyExplosionDecay(block, LootTable.lootTable()
				.withPool(LootPool.lootPool()
						.add(LootItem.lootTableItem(SurgebindingItems.LAVIS_GRAIN)
								.apply(SetItemCountFunction.setCount(UniformGenerator.between(2, 4)))
								.apply(ApplyBonusCount.addBonusBinomialDistributionCount(fortune, 0.57f, 2)))
						.when(ripe))
				.withPool(LootPool.lootPool()
						.add(LootItem.lootTableItem(block)))
				.withPool(LootPool.lootPool()
						.add(LootItem.lootTableItem(block))
						.when(ripe)
						.when(LootItemRandomChanceCondition.randomChance(0.5f))));
	}

	//husks for fuel and paper, sometimes a watergourd, and a bud to plant again
	private LootTable.Builder largeRockbud(Block block)
	{
		return applyExplosionDecay(block, LootTable.lootTable()
				.withPool(LootPool.lootPool()
						.add(LootItem.lootTableItem(SurgebindingItems.ROCKBUD_HUSK)
								.apply(SetItemCountFunction.setCount(UniformGenerator.between(2, 3)))))
				.withPool(LootPool.lootPool()
						.add(LootItem.lootTableItem(SurgebindingItems.WATERGOURD))
						.when(LootItemRandomChanceCondition.randomChance(0.35f)))
				.withPool(LootPool.lootPool()
						.add(LootItem.lootTableItem(SurgebindingBlocks.ROCKBUD))));
	}
}
