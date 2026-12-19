/*
 * File updated ~ 20 - 11 - 2024 ~ Leaf
 */

package leaf.cosmere.feruchemy;

import leaf.cosmere.api.*;
import leaf.cosmere.api.helpers.RegistryHelper;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.providers.ICosmereEffectProvider;
import leaf.cosmere.api.text.StringHelper;
import leaf.cosmere.common.items.ChargeableMetalCurioItem;
import leaf.cosmere.common.items.PowerMetalCurioItem;
import leaf.cosmere.feruchemy.common.Feruchemy;
import leaf.cosmere.feruchemy.common.registries.FeruchemyBannerPatterns;
import leaf.cosmere.feruchemy.common.registries.FeruchemyEffects;
import leaf.cosmere.feruchemy.common.registries.FeruchemyItems;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraftforge.common.data.LanguageProvider;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import static leaf.cosmere.feruchemy.common.registries.FeruchemyAttributes.FERUCHEMY_ATTRIBUTES;

public class FeruchemyEngLangGen extends LanguageProvider
{
	final String advancementTitleFormat = "advancements.feruchemy.%s.title";
	final String advancementDescriptionFormat = "advancements.feruchemy.%s.description";

	public FeruchemyEngLangGen(PackOutput output)
	{
		super(output, Feruchemy.MODID, "en_us");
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
		List<Item> customNames = List.of(FeruchemyItems.FERUCHEMY_BANNER_PATTERN.get());
		for (Item item : ForgeRegistries.ITEMS.getValues())
		{
			final ResourceLocation registryName = RegistryHelper.get(item);
			if (registryName.getNamespace().contentEquals(Feruchemy.MODID))
			{
				String localisedString = StringHelper.fixCapitalisation(registryName.getPath());

				if (item instanceof ChargeableMetalCurioItem || item instanceof PowerMetalCurioItem)
				{
					String use = ((IHasMetalType) item).getMetalType().getFeruchemyMetalmindUse();
					add("item.feruchemy." + registryName.getPath() + ".tooltip", use);
				}

				if(!customNames.contains(item))
					add(item.getDescriptionId(), localisedString);
			}
		}

		add("item.feruchemy.feruchemy_banner_pattern", "Banner Pattern");
		add("item.feruchemy.feruchemy_banner_pattern.desc", "Feruchemical Symbols");

	}

	private void addEntities()
	{
		//Entities
		for (Map.Entry<ResourceKey<EntityType<?>>, EntityType<?>> type : ForgeRegistries.ENTITY_TYPES.getEntries())
		{
			final ResourceLocation id = type.getKey().location();
			if (id.getNamespace().equals(Feruchemy.MODID))
			{
				add(type.getValue().getDescriptionId(), StringHelper.fixCapitalisation(id.getPath()));
			}
		}
	}

	private void addAdvancements()
	{
		//innate
		Manifestations.ManifestationTypes value = Manifestations.ManifestationTypes.FERUCHEMY;
		{
			add(String.format(advancementTitleFormat, value.getName()), StringHelper.fixCapitalisation(value.getName()));
			add(String.format(advancementDescriptionFormat, value.getName()), "Test description: " + StringHelper.fixCapitalisation(value.getName()));
		}
	}

	private void addManifestations()
	{
		for (Manifestation manifestation : CosmereAPI.manifestationRegistry())
		{
			if (manifestation.getManifestationType() != Manifestations.ManifestationTypes.FERUCHEMY)
			{
				continue;
			}

			//power type
			String key = manifestation.getTranslationKey();

			//description
			//can't auto generate the descriptions ya dingleberry
			String name;
			String description;


			String tabName = manifestation.getManifestationType().getName();
			String metalName = Metals.MetalType.valueOf(manifestation.getPowerID()).get().toString().toLowerCase(Locale.ROOT);

			name = "Feruchemical " + metalName;
			description = "Users can tap " + metalName;
			add(String.format(advancementTitleFormat, tabName + "." + metalName), StringHelper.fixCapitalisation(name));
			add(String.format(advancementDescriptionFormat, tabName + "." + metalName), "Test description: " + StringHelper.fixCapitalisation(name));

			//Name
			add(key, StringHelper.fixCapitalisation(name));

			//todo decide about manifestation descriptions?
			final ResourceLocation regName = manifestation.getRegistryName();
			add("manifestation." + regName.getNamespace() + "." + regName.getPath() + ".description", description);
		}

		//work through each metal and generate localisation for related things.
		for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
		{
			if (metalType.hasAssociatedManifestation())
			{
				final String ferringName = metalType.getFerringName();
				add("feruchemy." + ferringName, StringHelper.fixCapitalisation(ferringName));
			}
		}
	}

	private void addAttributes()
	{
		//Attributes
		FERUCHEMY_ATTRIBUTES.forEach((metalType, registryObject) ->
		{
			final String descriptionId = registryObject.getAttribute().getDescriptionId();

			String name = "Feruchemical " + metalType.getName();
			// Attributes are the powers themselves, they need their own names.
			add(descriptionId, StringHelper.fixCapitalisation(name));
		});
	}

	private void addPatchouli()
	{
		//work through each metal and generate localisation for related things.
		for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
		{
			final String name = metalType.getName();
			final String ferringName = metalType.getFerringName();

			String f = name + " - " + ferringName;
			String fKey = metalType.getName();
			String feruchemyGuide = "entry." + fKey;

			add(feruchemyGuide, StringHelper.fixCapitalisation(f));
		}
	}

	private void addCreativeTabs()
	{
		//ItemGroups/Tabs
		add("tabs.feruchemy.items", "Feruchemy");

	}

	private void addTooltips()
	{
		//Tooltips
		add("tooltip.cosmere.attribute.iron", "%s%s Attack Damage");
		add("tooltip.cosmere.attribute.tin", "%s%s%% Better Night Vision");
		add("tooltip.cosmere.attribute.copper", "%s%s%% XP");
		add("tooltip.cosmere.attribute.zinc", "%s%s%% Emotional Fortitude");
		add("tooltip.cosmere.attribute.duralumin", "");//todo hemalurgic connection/identity
		add("tooltip.cosmere.attribute.chromium", "%s%s Luck");
		add("tooltip.cosmere.attribute.nicrosil", "");//todo hemalurgic investiture
	}

	private void addDamageSources()
	{
	}

	private void addMobEffects()
	{
		for (ICosmereEffectProvider effect : FeruchemyEffects.EFFECTS.getEffectsInRegistry())
		{
			add(effect.getEffect().getTranslationKey(), StringHelper.fixCapitalisation(effect.getRegistryName().getPath()));
		}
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
	}

	private void addStats()
	{
	}

	private void addBannerPattern()
	{
		for (RegistryObject<BannerPattern> bannerPattern : FeruchemyBannerPatterns.BANNER_PATTERNS.getEntries())
		{
			String bannerName = Arrays.stream(bannerPattern.getKey().location().getPath().split("_"))
					.map(StringUtils::capitalize)
					.collect(Collectors.joining(" "));
			for (DyeColor color : DyeColor.values())
			{
				String colorName = Arrays.stream(color.getName().split("_"))
						.map(StringUtils::capitalize)
						.collect(Collectors.joining(" "));
				String translationKey = "block.minecraft.banner.feruchemy."+ bannerPattern.getKey().location().getPath()+"." + color.getName();
				add(translationKey, colorName + " Feruchemical " + bannerName + " Symbol");
			}
		}
	}
}
