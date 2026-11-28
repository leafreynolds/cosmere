/*
 * File updated ~ 20 - 3 - 2024 ~ Leaf
 */

package leaf.cosmere.aviar.common.eventHandlers;

import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.commands.AviarCommands;
import leaf.cosmere.aviar.common.entity.AviarBird;
import leaf.cosmere.aviar.common.entity.AviarRescue;
import leaf.cosmere.aviar.common.registries.AviarItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.BasicItemListing;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.village.WandererTradesEvent;

@EventBusSubscriber(modid = Aviar.MODID)
public class AviarCommonForgeEvents
{
	@SubscribeEvent
	public static void registerCommands(RegisterCommandsEvent event)
	{
		AviarCommands.register(event.getDispatcher());
	}

	@SubscribeEvent
	public static void onLivingDeath(LivingDeathEvent event)
	{
		if (!(event.getEntity() instanceof AviarBird bird) || !bird.isTame())
		{
			return;
		}

		if (bird.level().isClientSide || event.getSource().is(DamageTypes.GENERIC_KILL))
		{
			return;
		}

		//health is already 0 here, knockOut puts it back
		event.setCanceled(true);
		bird.knockOut();
	}

	//a downed bird has no owner to wake it, so it waits at home
	@SubscribeEvent
	public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event)
	{
		if (event.getEntity() instanceof ServerPlayer player)
		{
			AviarRescue.sendDownedBirdsHome(player, true);
		}
	}

	@SubscribeEvent
	public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event)
	{
		if (event.getEntity() instanceof ServerPlayer player)
		{
			AviarRescue.sendDownedBirdsHome(player, false);
		}
	}

	@SubscribeEvent
	public static void onRespawn(PlayerEvent.PlayerRespawnEvent event)
	{
		if (event.getEntity() instanceof ServerPlayer player)
		{
			AviarRescue.sendDownedBirdsHome(player, false);
		}
	}

	@SubscribeEvent
	public static void registerTrades(WandererTradesEvent event)
	{
		final ItemStack price = new ItemStack(Items.EMERALD, 16);
		final ItemStack price2 = new ItemStack(Items.NETHER_STAR);
		final ItemStack forSale = new ItemStack(AviarItems.PATJIS_FRUIT);

		event.getGenericTrades().add(
				new BasicItemListing(
						price,
						price2,
						forSale,
						1,
						8,
						1
				)
		);
	}
}
