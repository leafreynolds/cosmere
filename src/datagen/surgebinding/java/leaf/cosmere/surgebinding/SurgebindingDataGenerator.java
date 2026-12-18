/*
 * File updated ~ 23 - 8 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding;

import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBiomes;
import leaf.cosmere.surgebinding.loottables.SurgebindingLootTableGen;
import leaf.cosmere.surgebinding.patchouli.SurgebindingPatchouliGen;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.data.AdvancementProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@EventBusSubscriber(modid = Surgebinding.MODID)
public class SurgebindingDataGenerator
{
	private static final RegistrySetBuilder BUILDER = new RegistrySetBuilder()
			.add(Registries.BIOME, SurgebindingBiomes::bootstrapBiomes);

	@SubscribeEvent
	public static void gatherData(GatherDataEvent event)
	{
		DataGenerator generator = event.getGenerator();
		PackOutput packOutput = generator.getPackOutput();
		ExistingFileHelper existingFileHelper = event.getExistingFileHelper();
		final CompletableFuture<HolderLookup.Provider> lookupProvider = event.getLookupProvider();


		generator.addProvider(true, new SurgebindingEngLangGen(packOutput));
		generator.addProvider(true, new SurgebindingDataMapGen(packOutput, lookupProvider));

		generator.addProvider(true, new SurgebindingTagsProvider(packOutput, event.getLookupProvider(), existingFileHelper));

		generator.addProvider(true, new SurgebindingItemModelsGen(packOutput, existingFileHelper));
		generator.addProvider(true, new SurgebindingBlockModelsGen(packOutput, existingFileHelper));
		generator.addProvider(true, new SurgebindingLootTableGen(packOutput, event.getLookupProvider()));
		generator.addProvider(true, new SurgebindingRecipeGen(packOutput, event.getLookupProvider()));

		generator.addProvider(true, new SurgebindingPatchouliGen(packOutput));
		generator.addProvider(true, new AdvancementProvider(
				packOutput,
				lookupProvider,
				existingFileHelper,
				List.of(new SurgebindingAdvancementGen()))
		);
		generator.addProvider(true, new SurgebindingDatapackRegistryProvider(packOutput, event.getLookupProvider()));
		generator.addProvider(true, new SurgebindingCuriosProvider(packOutput, existingFileHelper, lookupProvider));
	}

}
