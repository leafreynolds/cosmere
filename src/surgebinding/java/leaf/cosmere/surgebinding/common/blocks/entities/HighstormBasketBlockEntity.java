package leaf.cosmere.surgebinding.common.blocks.entities;

import leaf.cosmere.surgebinding.common.capabilities.SurgebindingSpiritwebSubmodule;
import leaf.cosmere.surgebinding.common.investiture.Stormlight;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

//gems left out to charge in a highstorm
public class HighstormBasketBlockEntity extends BaseContainerBlockEntity
{
	public static final int SIZE = 9;

	private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);

	public HighstormBasketBlockEntity(BlockPos pos, BlockState state)
	{
		super(SurgebindingBlockEntities.HIGHSTORM_BASKET.get(), pos, state);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, HighstormBasketBlockEntity basket)
	{
		if (SurgebindingSpiritwebSubmodule.isInHighstorm(level, pos.above()))
		{
			basket.charge();
		}
	}

	//one tick of storm on every gem inside
	public boolean charge()
	{
		boolean any = false;
		for (ItemStack stack : items)
		{
			if (Stormlight.chargesInHighstorm(stack))
			{
				Stormlight.fillInHighstorm(stack);
				any = true;
			}
		}
		if (any && level != null)
		{
			//save without a client resync
			level.blockEntityChanged(worldPosition);
		}
		return any;
	}

	@Override
	public void setChanged()
	{
		super.setChanged();
		if (level != null && !level.isClientSide)
		{
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack)
	{
		return Stormlight.chargesInHighstorm(stack);
	}

	@Override
	public int getContainerSize()
	{
		return SIZE;
	}

	@Override
	protected NonNullList<ItemStack> getItems()
	{
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> items)
	{
		this.items = items;
	}

	@Override
	protected Component getDefaultName()
	{
		return Component.translatable("container.surgebinding.highstorm_basket");
	}

	@Override
	protected AbstractContainerMenu createMenu(int id, Inventory inventory)
	{
		return new DispenserMenu(id, inventory, this);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
	{
		super.saveAdditional(tag, registries);
		ContainerHelper.saveAllItems(tag, items, registries);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
	{
		super.loadAdditional(tag, registries);
		items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(tag, items, registries);
	}

	//clients draw the stacks inside the box
	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries)
	{
		CompoundTag tag = new CompoundTag();
		ContainerHelper.saveAllItems(tag, items, true, registries);
		return tag;
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket()
	{
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
