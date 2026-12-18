package leaf.cosmere.surgebinding.common.registries;

import leaf.cosmere.common.registration.impl.PotionDeferredRegister;
import leaf.cosmere.common.registration.impl.PotionRegistryObject;
import leaf.cosmere.surgebinding.common.Surgebinding;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;

@EventBusSubscriber(modid = Surgebinding.MODID)
public class SurgebindingPotions
{
	public static final PotionDeferredRegister POTIONS = new PotionDeferredRegister(Surgebinding.MODID);

	//forty five seconds of a heart every second and a quarter, enough to kill
	public static final PotionRegistryObject BLACKBANE = POTIONS.register("blackbane",
			() -> new Potion("blackbane", new MobEffectInstance(
					BuiltInRegistries.MOB_EFFECT.wrapAsHolder(SurgebindingEffects.BLACKBANE.get()), 900)));

	public static final PotionRegistryObject STRONG_BLACKBANE = POTIONS.register("strong_blackbane",
			() -> new Potion("blackbane", new MobEffectInstance(
					BuiltInRegistries.MOB_EFFECT.wrapAsHolder(SurgebindingEffects.BLACKBANE.get()), 432, 1)));

	@SubscribeEvent
	public static void brewing(RegisterBrewingRecipesEvent event)
	{
		event.getBuilder().addMix(Potions.AWKWARD, SurgebindingBlocks.BLACKBANE.asItem(), BLACKBANE.holder());
		event.getBuilder().addMix(BLACKBANE.holder(), Items.GLOWSTONE_DUST, STRONG_BLACKBANE.holder());
	}
}
