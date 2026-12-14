/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.aviar;

import leaf.cosmere.aviar.common.config.AviarConfigs;
import leaf.cosmere.ConfigLangHelper;

import leaf.cosmere.api.helpers.RegistryHelper;
import leaf.cosmere.api.providers.IEntityTypeProvider;
import leaf.cosmere.api.text.StringHelper;
import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.registries.AviarEntityTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.data.LanguageProvider;

import static leaf.cosmere.aviar.common.registries.AviarAttributes.HOSTILE_LIFE_SENSE;

public class AviarEngLangGen extends LanguageProvider
{
	public AviarEngLangGen(PackOutput output)
	{
		super(output, Aviar.MODID, "en_us");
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
		addTooltips();
		addItemGroups();
		addDamageSources();
		addMobEffects();
		addCurioIdentifiers();
		addConfigs();
		addCommands();

	}


	private void addItemsAndBlocks()
	{
		//Items and Blocks
		for (Item item : BuiltInRegistries.ITEM)
		{
			final ResourceLocation registryName = RegistryHelper.get(item);
			if (registryName.getNamespace().contentEquals(Aviar.MODID))
			{
				String localisedString = StringHelper.fixCapitalisation(registryName.getPath());
				add(item.getDescriptionId(), localisedString);
			}
		}
	}

	private void addEntities()
	{
		//Entities
		for (IEntityTypeProvider type : AviarEntityTypes.ENTITY_TYPES.getAllEntityTypes())
		{
			final ResourceLocation id = type.getRegistryName();
			add(type.getEntityType().getDescriptionId(), StringHelper.fixCapitalisation(id.getPath()));
		}
	}

	private void addAdvancements()
	{

	}

	private void addManifestations()
	{
	}

	private void addAttributes()
	{
		//Attribute
		final String descriptionId = HOSTILE_LIFE_SENSE.getAttribute().getDescriptionId();
		final String name = HOSTILE_LIFE_SENSE.getName().replace('_', ' ');
		// Attributes are the powers themselves, they need their own names.
		add(descriptionId, StringHelper.fixCapitalisation(name));
	}

	private void addPatchouli()
	{

	}

	private void addTooltips()
	{
		add("aviar.shoulders_full", "Both shoulders are taken");
		add("aviar.perch_taken", "This perch already has a bird");
		add("aviar.perch_not_yours", "The bird pecks at your hand. It doesn't want to go with you.");

	}

	private void addItemGroups()
	{
		//ItemGroups/Tabs
		add("tabs.aviar.items", "Aviar");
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
		ConfigLangHelper.addConfigs(this, Aviar.MODID, AviarConfigs.SERVER);
	}

	private void addCommands()
	{
	}

}
