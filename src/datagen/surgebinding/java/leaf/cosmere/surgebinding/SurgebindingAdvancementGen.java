package leaf.cosmere.surgebinding;

import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.advancements.OathgateTravelTrigger;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDimensions;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.advancements.critereon.ChangeDimensionTrigger;
import net.minecraft.advancements.critereon.LocationPredicate;
import net.minecraft.advancements.critereon.PlayerTrigger;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.common.data.AdvancementProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.Consumer;

//roshar advancement tab
public class SurgebindingAdvancementGen implements AdvancementProvider.AdvancementGenerator
{
	public static final ResourceLocation ROOT = Surgebinding.rl("roshar/root");
	public static final ResourceLocation FIND_OATHGATE = Surgebinding.rl("roshar/find_oathgate");
	public static final ResourceLocation USE_OATHGATE = Surgebinding.rl("roshar/use_oathgate");
	public static final ResourceLocation OATHGATE_SHADESMAR = Surgebinding.rl("roshar/oathgate_shadesmar");
	public static final ResourceLocation URITHIRU = Surgebinding.rl("roshar/urithiru");

	private static final String[] GATES = {
			"oathgate", "urithiru_oathgate", "shadesmar_oathgate", "shadesmar_urithiru_oathgate"
	};

	@Override
	public void generate(HolderLookup.Provider registries, Consumer<AdvancementHolder> saver,
	                     ExistingFileHelper helper)
	{
		AdvancementHolder root = Advancement.Builder.advancement()
				.display(info(SurgebindingBlocks.OATHGATE_LAMP.asItem(), ROOT, AdvancementType.TASK,
						Surgebinding.rl("textures/block/rosharan_stone.png")))
				.addCriterion("roshar", ChangeDimensionTrigger.TriggerInstance
						.changedDimensionTo(SurgebindingDimensions.ROSHAR_DIM_KEY))
				.addCriterion("shadesmar", ChangeDimensionTrigger.TriggerInstance
						.changedDimensionTo(SurgebindingDimensions.SHADESMAR_DIM_KEY))
				.requirements(AdvancementRequirements.Strategy.OR)
				.save(saver, ROOT, helper);

		//standing on any gate's platform
		Advancement.Builder find = Advancement.Builder.advancement().parent(root)
				.display(info(SurgebindingBlocks.OATHGATE_KEYHOLE.asItem(), FIND_OATHGATE,
						AdvancementType.TASK, null))
				.requirements(AdvancementRequirements.Strategy.OR);
		for (String gate : GATES)
		{
			find.addCriterion(gate, inStructure(gate));
		}
		AdvancementHolder found = find.save(saver, FIND_OATHGATE, helper);

		AdvancementHolder used = Advancement.Builder.advancement().parent(found)
				.display(info(Items.NETHERITE_SWORD, USE_OATHGATE, AdvancementType.GOAL, null))
				.addCriterion("travel", OathgateTravelTrigger.TriggerInstance.travelled())
				.save(saver, USE_OATHGATE, helper);

		Advancement.Builder.advancement().parent(used)
				.display(info(Items.ENDER_EYE, OATHGATE_SHADESMAR, AdvancementType.CHALLENGE, null))
				.addCriterion("cross", OathgateTravelTrigger.TriggerInstance.crossed())
				.save(saver, OATHGATE_SHADESMAR, helper);

		Advancement.Builder.advancement().parent(used)
				.display(info(Items.QUARTZ_PILLAR, URITHIRU, AdvancementType.GOAL, null))
				.addCriterion("platform", inStructure("urithiru_oathgate"))
				.save(saver, URITHIRU, helper);
	}

	private static final HolderOwner<Structure> ANY_OWNER = new HolderOwner<>()
	{
		@Override
		public boolean canSerializeIn(HolderOwner<Structure> owner)
		{
			return true;
		}
	};

	private static Criterion<PlayerTrigger.TriggerInstance> inStructure(String path)
	{
		ResourceKey<Structure> key = ResourceKey.create(Registries.STRUCTURE, Surgebinding.rl(path));
		return PlayerTrigger.TriggerInstance.located(
				LocationPredicate.Builder.inStructure(Holder.Reference.createStandAlone(ANY_OWNER, key)));
	}

	public static String titleKey(ResourceLocation id)
	{
		return "advancements." + id.getNamespace() + "." + id.getPath().replace('/', '.') + ".title";
	}

	public static String descriptionKey(ResourceLocation id)
	{
		return "advancements." + id.getNamespace() + "." + id.getPath().replace('/', '.') + ".description";
	}

	private static DisplayInfo info(ItemLike icon, ResourceLocation id, AdvancementType type,
	                                @Nullable ResourceLocation background)
	{
		return new DisplayInfo(new ItemStack(icon), Component.translatable(titleKey(id)),
				Component.translatable(descriptionKey(id)), Optional.ofNullable(background), type,
				true, true, false);
	}
}
