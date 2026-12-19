/*
 * File updated ~ 10 - 10 - 2024 ~ Leaf
 */

package leaf.cosmere.surgebinding;

import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.helpers.RegistryHelper;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.providers.IEntityTypeProvider;
import leaf.cosmere.api.text.StringHelper;
import leaf.cosmere.common.registration.impl.ManifestationRegistryObject;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBannerPatterns;
import leaf.cosmere.surgebinding.common.registries.SurgebindingEntityTypes;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import leaf.cosmere.surgebinding.common.registries.SurgebindingManifestations;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraftforge.common.data.LanguageProvider;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static leaf.cosmere.api.Constants.Strings.*;
import static leaf.cosmere.surgebinding.common.registries.SurgebindingAttributes.SURGEBINDING_ATTRIBUTES;

public class SurgebindingEngLangGen extends LanguageProvider
{
	final String advancementTitleFormat = "advancements.surgebinding.%s.title";
	final String advancementDescriptionFormat = "advancements.surgebinding.%s.description";

	public SurgebindingEngLangGen(PackOutput output)
	{
		super(output, Surgebinding.MODID, "en_us");
	}

	@Override
	protected void addTranslations()
	{
		addItemsAndBlocks();
		addEntities();
		addAdvancements();
		addManifestations();
		addAttributes();
		addPatchouli();
		addCreativeTabs();
		addTooltips();
		addDamageSources();
		addMobEffects();
		addCurioIdentifiers();
		addConfigs();
		addCommands();
		addKeybindings();
		addStats();
		addBannerPattern();

	}


	private void addItemsAndBlocks()
	{
		//Items and Blocks
		List<Item> customNames = List.of(SurgebindingItems.RADIANT_ORDER_BANNER_PATTER.get(),SurgebindingItems.SURGE_BANNER_PATTERN.get());
		for (Item item : ForgeRegistries.ITEMS.getValues())
		{
			final ResourceLocation registryName = RegistryHelper.get(item);
			if (registryName.getNamespace().contentEquals(Surgebinding.MODID))
			{
				String localisedString = StringHelper.fixCapitalisation(registryName.getPath());
				if(!customNames.contains(item))
					add(item.getDescriptionId(), localisedString);
			}
		}
		add("item.surgebinding.surge_banner_pattern","Banner Pattern");
		add("item.surgebinding.radiant_order_banner_pattern","Banner Pattern");
		add("item.surgebinding.surge_banner_pattern.desc","Surge");
		add("item.surgebinding.radiant_order_banner_pattern.desc","Radiant Order");
	}

	private void addEntities()
	{
		for (IEntityTypeProvider type : SurgebindingEntityTypes.ENTITY_TYPES.getAllEntityTypes())
		{
			final ResourceLocation id = type.getRegistryName();
			add(type.getEntityType().getDescriptionId(), StringHelper.fixCapitalisation(id.getPath()));
		}
	}

	private void addAdvancements()
	{
		Manifestations.ManifestationTypes value = Manifestations.ManifestationTypes.SURGEBINDING;
		{
			add(String.format(advancementTitleFormat, value.getName()), StringHelper.fixCapitalisation(value.getName()));
			add(String.format(advancementDescriptionFormat, value.getName()), "Test description: " + StringHelper.fixCapitalisation(value.getName()));
		}
	}

	private void addManifestations()
	{
		for (ManifestationRegistryObject<Manifestation> manifestationRegistryObject : SurgebindingManifestations.SURGEBINDING_POWERS.values())
		{
			Manifestation manifestation = manifestationRegistryObject.getManifestation();

			//power type
			String key = manifestation.getTranslationKey();
			String name = manifestation.getName();

			//description
			String description = "Needs description";

			String tabName = manifestation.getManifestationType().getName();

			add(String.format(advancementTitleFormat, tabName + "." + name), StringHelper.fixCapitalisation(name));
			add(String.format(advancementDescriptionFormat, tabName + "." + name), "Test description: " + StringHelper.fixCapitalisation(name));

			//Name
			add(key, StringHelper.fixCapitalisation(name));

			//todo decide about manifestation descriptions?
			final ResourceLocation regName = manifestation.getRegistryName();
			add("manifestation." + regName.getNamespace() + "." + regName.getPath() + ".description", description);
		}

	}

	private void addAttributes()
	{
		//Attributes
		SURGEBINDING_ATTRIBUTES.forEach((surgeType, registryObject) ->
		{
			final String descriptionId = registryObject.getAttribute().getDescriptionId();

			String name = "Surge of " + StringHelper.fixCapitalisation(surgeType.getName());
			// Attributes are the powers themselves, they need their own names.
			add(descriptionId, name);
		});
	}

	private void addPatchouli()
	{
		//todo surgebinding patchouli localisation
	}


	private void addCreativeTabs()
	{
		//ItemGroups/Tabs
		add("tabs.surgebinding.items", "Surgebinding");

	}

	private void addTooltips()
	{

	}

	private void addDamageSources()
	{
	}

	private void addMobEffects()
	{

	}

	private void addCurioIdentifiers()
	{

	}

	private void addConfigs()
	{

	}

	private void addCommands()
	{

	}

	private void addKeybindings()
	{
		add(KEY_SHARDBLADE, "Summon/Dismiss Shardblade");
		add(KEY_REQUEST_STORMLIGHT, "Request Stormlight");
		add(KEY_DISPATCH_STORMLIGHT, "Dispatch Stormlight");
		add("keys.surgebinding.main", "Surgebinding");
	}

	private void addStats()
	{

	}

	private void addBannerPattern()
	{
		for (RegistryObject<BannerPattern> bannerPattern : SurgebindingBannerPatterns.BANNER_PATTERNS.getEntries())
		{
			String bannerName = Arrays.stream(bannerPattern.getKey().location().getPath().split("_"))
					.map(StringUtils::capitalize)
					.collect(Collectors.joining(" "));
			for (DyeColor color : DyeColor.values())
			{
				String colorName = Arrays.stream(color.getName().split("_"))
						.map(StringUtils::capitalize)
						.collect(Collectors.joining(" "));
				String translationKey = "block.minecraft.banner.surgebinding."+ bannerPattern.getKey().location().getPath()+"." + color.getName();
				add(translationKey, colorName + " " + bannerName + " Glyph");
			}
		}
	}
}
