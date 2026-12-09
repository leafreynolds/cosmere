/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.items;

import leaf.cosmere.api.investiture.InvestitureKey;
import leaf.cosmere.common.items.InvestitureItemBase;
import leaf.cosmere.common.properties.PropTypes;
import leaf.cosmere.sandmastery.common.blocks.SandJarBlock;
import leaf.cosmere.sandmastery.common.blocks.TaldainBlackSandLayerBlock;
import leaf.cosmere.sandmastery.common.investiture.SandCharge;
import leaf.cosmere.sandmastery.common.registries.SandmasteryBlocks;
import leaf.cosmere.sandmastery.common.registries.SandmasteryItems;
import leaf.cosmere.sandmastery.common.utils.MiscHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;

//a jar holds one layer of sand, and that sand holds the charge
public class SandJarItem extends InvestitureItemBase
{
	public SandJarItem()
	{
		super(PropTypes.Items.ONE.get());
	}

	@Override
	protected InvestitureKey getFilledKey(ItemStack stack)
	{
		return SandCharge.KEY;
	}

	@Override
	public long getInvestitureCapacity(ItemStack stack)
	{
		return SandCharge.UNITS_PER_LAYER;
	}

	@Override
	public long getLeakTicks(ItemStack stack, InvestitureKey key)
	{
		return SandCharge.LEAK_TICKS;
	}

	@Override
	public boolean acceptsInvestiture(ItemStack stack, InvestitureKey key)
	{
		return SandCharge.isSandCharge(key);
	}

	public void fill(ItemStack stack)
	{
		getStore(stack).insert(SandCharge.KEY, getInvestitureCapacity(stack), false);
	}

	@Override
	public boolean isBarVisible(@NotNull ItemStack stack)
	{
		return true;
	}

	@Override
	public void inventoryTick(ItemStack pStack, Level pLevel, Entity pEntity, int pSlotId, boolean pIsSelected)
	{
		//active investiture nearby soaks into the sand a tenth of a layer per tick
		MiscHelper.chargeFromNearbyInvestiture(getStore(pStack), pLevel, pEntity, SandCharge.UNITS_PER_LAYER / 10);
	}

	@Override
	public boolean isFoil(@NotNull ItemStack stack)
	{
		return false;
	}

	@Override
	public ItemStack getCraftingRemainingItem(ItemStack itemStack)
	{
		ItemStack stack = new ItemStack(SandmasteryItems.JAR_ITEM);
		stack.setCount(1);
		return stack;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level pLevel, Player pPlayer, InteractionHand pUsedHand)
	{
		ItemStack usedItem = pPlayer.getItemInHand(pUsedHand);
		if (pLevel.isClientSide())
		{
			return InteractionResultHolder.pass(usedItem);
		}
		BlockHitResult res = getPlayerPOVHitResult(pLevel, pPlayer, ClipContext.Fluid.NONE);
		BlockPos pos = res.getBlockPos();
		Direction dir = res.getDirection();
		BlockState state = pLevel.getBlockState(pos);

		final long charge = getStored(usedItem);
		boolean wasCharged = charge > 0;
		if (pPlayer.isCrouching())
		{
			pPlayer.setItemInHand(pUsedHand, ItemStack.EMPTY);
			BlockPos pos2 = pos.offset(dir.getNormal());
			pLevel.setBlockAndUpdate(pos2,
					SandmasteryBlocks.SAND_JAR_BLOCK.getBlock()
							.defaultBlockState()
							.setValue(SandJarBlock.INVESTITURE, (int) Math.round(100.0 * charge / SandCharge.UNITS_PER_LAYER))
			);
		}
		else
		{
			pPlayer.setItemInHand(pUsedHand, new ItemStack(SandmasteryItems.JAR_ITEM));
			if (state.is(SandmasteryBlocks.TALDAIN_BLACK_SAND_LAYER.getBlock()) && state.getValue(TaldainBlackSandLayerBlock.LAYERS) < 8)
			{
				int layers = state.getValue(TaldainBlackSandLayerBlock.LAYERS);
				pLevel.setBlockAndUpdate(pos,
						state
								.setValue(TaldainBlackSandLayerBlock.LAYERS, layers + 1)
				);
			}
			else if (state.is(SandmasteryBlocks.TALDAIN_WHITE_SAND_LAYER.getBlock()) && state.getValue(TaldainBlackSandLayerBlock.LAYERS) < 8)
			{
				int layers = state.getValue(TaldainBlackSandLayerBlock.LAYERS);
				pLevel.setBlockAndUpdate(pos,
						state
								.setValue(TaldainBlackSandLayerBlock.LAYERS, layers + 1)
				);
			}
			else
			{
				if (wasCharged)
				{
					BlockPos pos2 = pos.offset(dir.getNormal());
					pLevel.setBlockAndUpdate(pos2,
							SandmasteryBlocks.TALDAIN_WHITE_SAND_LAYER.getBlock()
									.defaultBlockState()
									.setValue(TaldainBlackSandLayerBlock.LAYERS, 1)
					);
				}
				else
				{

					BlockPos pos2 = pos.offset(dir.getNormal());
					pLevel.setBlockAndUpdate(pos2,
							SandmasteryBlocks.TALDAIN_BLACK_SAND_LAYER.getBlock()
									.defaultBlockState()
									.setValue(TaldainBlackSandLayerBlock.LAYERS, 1)
					);
				}
			}
		}
		return InteractionResultHolder.consume(usedItem);
	}

}
