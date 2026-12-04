/*
 * File updated ~ 8 - 10 - 2024 ~ Leaf
 */

package leaf.cosmere.surgebinding.loottables;

import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.loottables.BaseEntityLootTables;
import leaf.cosmere.surgebinding.common.registries.SurgebindingEntityTypes;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceWithEnchantedBonusCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

public class SurgebindingEntityLootTableGen extends BaseEntityLootTables
{
	public SurgebindingEntityLootTableGen(HolderLookup.Provider provider)
	{
		super(provider);
	}

	@Override
	public void generate()
	{
		//a chull's gemheart, usually small, sometimes medium
		final LootPool.Builder lootPool = LootPool.lootPool()
				.name("gemheart")
				.setRolls(ConstantValue.exactly(1))
				.when(LootItemKilledByPlayerCondition.killedByPlayer())
				.when(LootItemRandomChanceWithEnchantedBonusCondition
						.randomChanceAndLootingBoost(this.registries, 0.35F, 0.05F));

		for (var gemType : EnumUtils.GEMSTONE_TYPES)
		{
			lootPool.add(LootItem.lootTableItem(SurgebindingItems.uncut(Roshar.GemSize.SMALL, gemType)).setWeight(4));
			lootPool.add(LootItem.lootTableItem(SurgebindingItems.uncut(Roshar.GemSize.MEDIUM, gemType)).setWeight(1));
		}

		add(
				SurgebindingEntityTypes.CHULL,
				LootTable.lootTable().withPool(lootPool)
		);
	}
}