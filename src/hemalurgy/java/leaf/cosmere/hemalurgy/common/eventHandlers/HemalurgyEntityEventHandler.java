/*
 * File updated ~ 8 - 10 - 2022 ~ Leaf
 */

package leaf.cosmere.hemalurgy.common.eventHandlers;

import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.investiture.InvestitureAccessEvent;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.text.TextHelper;
import leaf.cosmere.hemalurgy.common.Hemalurgy;
import leaf.cosmere.hemalurgy.common.capabilities.HemalurgyItemCapabilities;
import leaf.cosmere.hemalurgy.common.items.IHemalurgicInfo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

@EventBusSubscriber(modid = Hemalurgy.MODID)
public class HemalurgyEntityEventHandler
{
	//worn spikes that stole feruchemy let the wearer tap their victims' metalminds, only for the metals stolen
	@SubscribeEvent
	public static void onInvestitureAccess(InvestitureAccessEvent event)
	{
		CuriosApi.getCuriosInventory(event.getEntity()).ifPresent(curios ->
		{
			for (ICurioStacksHandler handler : curios.getCurios().values())
			{
				for (int i = 0; i < handler.getSlots(); i++)
				{
					ItemStack stack = handler.getStacks().getStackInSlot(i);
					IHemalurgicInfo spike = HemalurgyItemCapabilities.getSpike(stack);
					if (spike != null)
					{
						for (ResourceLocation power : spike.stolenFeruchemicalPowers(stack))
						{
							event.getAccess().addIdentityFor(spike.getHemalurgicIdentity(stack), power);
						}
					}
				}
			}
		});
	}

	@SubscribeEvent
	public static void onEntityInteract(PlayerInteractEvent.EntityInteract event)
	{
		if (!(event.getTarget() instanceof LivingEntity target))
		{
			return;
		}

		ItemStack stack = event.getEntity().getMainHandItem();
		if (!stack.isEmpty())
		{
			IHemalurgicInfo spike = HemalurgyItemCapabilities.getSpike(stack);
			if (spike != null)
			{
				//https://www.theoryland.com/intvmain.php?i=977#43
				if (!(event.getTarget() instanceof Cat cat))
				{
					return;
				}

				//only apply spike if it has a power
				//no accidentally losing spikes
				if (!spike.hemalurgicIdentityExists(stack))
				{
					return;
				}

				//todo random list of catquisitor names
				target.setCustomName(TextHelper.createTranslatedText("Catquisitor"));

				boolean spikeApplied = false;

				try
				{
					for (Manifestation manifestation : CosmereAPI.manifestationRegistry())
					{
						final double hemalurgicStrength = spike.getHemalurgicStrength(stack, manifestation);
						if (hemalurgicStrength > 0)
						{
							final Holder<Attribute> regAttribute = manifestation.getAttribute();
							if (regAttribute == null)
							{
								continue;
							}
							spikeApplied = true;

							final AttributeMap catAttributes = cat.getAttributes();
							final AttributeInstance instance = catAttributes.getInstance(regAttribute);

							if (instance != null)
							{
								instance.setBaseValue(hemalurgicStrength);
							}
						}
					}
				}
				catch (Exception ignored)
				{
				}

				if (spikeApplied && !event.getEntity().isCreative())
				{
					stack.shrink(1);
				}
			}

		}

	}

}
