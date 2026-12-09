/*
 * File updated ~ 10 - 8 - 2024 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.items;

import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.items.BaseItem;
import leaf.cosmere.common.properties.PropTypes;
import leaf.cosmere.sandmastery.common.diem.trial.DiemTrials;
import leaf.cosmere.sandmastery.common.entities.SandProjectile;
import leaf.cosmere.sandmastery.common.investiture.SandCharge;
import leaf.cosmere.sandmastery.common.investiture.SandPouchInvestitureStore;
import leaf.cosmere.sandmastery.common.items.sandpouch.SandPouchContainerMenu;
import leaf.cosmere.sandmastery.common.items.sandpouch.SandpouchItemHandler;
import leaf.cosmere.sandmastery.common.registries.SandmasteryBlocks;
import leaf.cosmere.sandmastery.common.utils.MiscHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.NotNull;

import java.util.function.Predicate;

//its sand layers are its storage, and main sees it through SandPouchInvestitureStore
public class SandPouchItem extends BaseItem
{
	public SandPouchItem()
	{
		super(PropTypes.Items.ONE.get());
	}

	public static final Predicate<ItemStack> SUPPORTED_ITEMS = (itemStack) ->
	{
		return itemStack.getItem() == SandmasteryBlocks.TALDAIN_BLACK_SAND_LAYER.asItem() ||
				itemStack.getItem() == SandmasteryBlocks.TALDAIN_WHITE_SAND_LAYER.asItem() ||
				itemStack.getItem() == SandmasteryBlocks.TALDAIN_BLACK_SAND.asItem() ||
				itemStack.getItem() == SandmasteryBlocks.TALDAIN_WHITE_SAND.asItem();
	};

	@Override
	public void inventoryTick(ItemStack pStack, Level pLevel, Entity pEntity, int pSlotId, boolean pIsSelected)
	{
		//active investiture nearby charges one layer per tick
		MiscHelper.chargeFromNearbyInvestiture(new SandPouchInvestitureStore(pStack), pLevel, pEntity, SandCharge.UNITS_PER_LAYER);
	}

	@Override
	public int getEntityLifespan(ItemStack itemStack, Level world)
	{
		return Integer.MAX_VALUE;
	}

	@Override
	public boolean isBarVisible(@NotNull ItemStack stack)
	{
		return new SandPouchInvestitureStore(stack).getChargedLayers() > 0;
	}

	@Override
	public int getBarWidth(@NotNull ItemStack stack)
	{
		SandPouchInvestitureStore store = new SandPouchInvestitureStore(stack);
		return getBarWidth(store.getChargedLayers(), store.getTotalLayers());
	}

	@Override
	public int getBarColor(@NotNull ItemStack stack)
	{
		SandPouchInvestitureStore store = new SandPouchInvestitureStore(stack);
		return getBarColour(store.getChargedLayers(), store.getTotalLayers());
	}

	@Override
	public boolean isFoil(@NotNull ItemStack stack)
	{
		return false;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand interactionHand)
	{
		ItemStack pouchStack = player.getItemInHand(interactionHand);
		if (interactionHand == InteractionHand.MAIN_HAND)
		{
			if (!player.level().isClientSide() && player instanceof ServerPlayer)
			{
				MenuProvider container = new SimpleMenuProvider((windowID, playerInv, plyer) ->
						new SandPouchContainerMenu(windowID, playerInv, pouchStack), pouchStack.getHoverName());
				((ServerPlayer) player).openMenu(container, buf -> buf.writeBoolean(true));
			}
		}
		return InteractionResultHolder.consume(pouchStack);
	}

	public static IItemHandlerModifiable getPouchInv(ItemStack pouchStack)
	{
		return (IItemHandlerModifiable) pouchStack.getCapability(Capabilities.ItemHandler.ITEM);
	}

	public void shoot(ItemStack pouch, Player player)
	{
		SpiritwebCapability.get(player).ifPresent((data) ->
		{
			IItemHandlerModifiable inv = getPouchInv(pouch);
			if (inv == null)
			{
				return;
			}
			final ItemStack stackToShoot = inv.extractItem(SandpouchItemHandler.SLOT_LAYERS, 1, false);
			if (!stackToShoot.isEmpty())
			{
				//shoot?

				if (!player.level().isClientSide)
				{
					AbstractArrow sandProjectile = new SandProjectile(player.level(), player, stackToShoot, pouch);
					sandProjectile.setCritArrow(true);
					sandProjectile.shootFromRotation(
							player,
							player.getXRot(),
							player.getYRot(),
							0.0F,
							3F,
							1.0F);

					sandProjectile.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;

					player.level().addFreshEntity(sandProjectile);

					if (player instanceof ServerPlayer serverPlayer)
					{
						DiemTrials.onShot(serverPlayer);
					}
				}

				player.level().playSound(
						null,
						player.getX(),
						player.getY(),
						player.getZ(),
						SoundEvents.ARROW_SHOOT,
						SoundSource.PLAYERS,
						1.0F,
						1.0F / (player.level().getRandom().nextFloat() * 0.4F + 1.2F) + 1 * 0.5F);

			}
		});
	}
}
