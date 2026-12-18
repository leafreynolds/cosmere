package leaf.cosmere.surgebinding.common.blocks.entities;

import leaf.cosmere.api.Roshar;
import leaf.cosmere.common.investiture.InvestitureClock;
import leaf.cosmere.surgebinding.common.blocks.OathgateLampBlock;
import leaf.cosmere.surgebinding.common.gems.GemCut;
import leaf.cosmere.surgebinding.common.gems.Gems;
import leaf.cosmere.surgebinding.common.investiture.Stormlight;
import leaf.cosmere.surgebinding.common.oathgate.OathgateTravel;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlockEntities;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDataComponents;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3f;

//holds five marks whatever the gem, leaks at the gem's rate
public class OathgateLampBlockEntity extends BlockEntity
{
	private static final String TAG_GEM = "Gem";
	private static final String TAG_BUILT = "Built";
	private static final String TAG_SEALED = "Sealed";
	private static final String TAG_LIGHT = "Light";
	private static final String TAG_SETTLED = "Settled";
	//recheck light as gems fade
	private static final int REFRESH_TICKS = 40;

	private ItemStack gem = ItemStack.EMPTY;
	private boolean built = false;
	//worldgen lamps can't have their gems taken
	private boolean sealed = false;
	private long light = 0;
	private long settledAt = 0;
	public static final long CHARGE = OathgateTravel.MARK * 5;
	public static final long LIT = CHARGE * 7 / 10;
	private static final int MOTES = 3;

	public OathgateLampBlockEntity(BlockPos pos, BlockState state)
	{
		super(SurgebindingBlockEntities.OATHGATE_LAMP.get(), pos, state);
	}

	public boolean hasGem()
	{
		return !gem.isEmpty();
	}

	public ItemStack gem()
	{
		return gem;
	}

	public void setGem(ItemStack stack)
	{
		gem = stack;
		//light past the lamp's five marks bleeds off
		long held = Stormlight.stored(gem);
		Stormlight.extract(gem, held, false);
		light = Math.min(held, CHARGE);
		settledAt = InvestitureClock.now();
		changed();
	}

	public boolean lit()
	{
		return stored() >= LIT;
	}

	public ItemStack takeGem()
	{
		ItemStack out = gem;
		long left = stored();
		if (!out.isEmpty() && left > 0)
		{
			Stormlight.insert(out, left, false);
		}
		gem = ItemStack.EMPTY;
		settle(0);
		changed();
		return out;
	}

	private void settle(long amount)
	{
		light = Math.max(0, amount);
		settledAt = InvestitureClock.now();
	}

	//a full lamp lasts as long as its gem
	private long leakTicks()
	{
		return Gems.of(gem).map(data -> Gems.leakTicks(data, gem)).orElse(0L);
	}

	public boolean sealed()
	{
		return sealed;
	}

	public void markBuilt()
	{
		built = true;
		setChanged();
	}

	@Override
	public void onLoad()
	{
		super.onLoad();
		if (built || level == null || level.isClientSide)
		{
			return;
		}
		built = true;
		sealed = true;
		if (gem.isEmpty())
		{
			int id = getBlockState().getValue(OathgateLampBlock.GEM);
			Roshar.Gemstone.valueOf(id).ifPresent(stone ->
			{
				gem = SurgebindingItems.cut(Roshar.GemSize.LARGE, stone).get().getDefaultInstance();
				gem.set(SurgebindingDataComponents.GEM_CUT.get(), GemCut.FINE);
			});
		}
		setChanged();
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, OathgateLampBlockEntity lamp)
	{
		if ((level.getGameTime() + pos.hashCode()) % REFRESH_TICKS == 0)
		{
			lamp.refreshLight();
			lamp.motes(level, pos, state);
		}
	}

	private void motes(Level level, BlockPos pos, BlockState state)
	{
		if (!lit() || !(level instanceof ServerLevel server))
		{
			return;
		}
		int rgb = Roshar.Gemstone.valueOf(state.getValue(OathgateLampBlock.GEM))
				.map(g -> g.getColor().getRGB()).orElse(0xFFFFFF);
		var dust = new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f,
				(rgb & 255) / 255f), 1f);
		server.sendParticles(dust, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, MOTES,
				0.15, 0.4, 0.15, 0);
	}

	public long infuse(long units)
	{
		long room = CHARGE - stored();
		if (gem.isEmpty() || units <= 0 || room <= 0)
		{
			return 0;
		}
		long taken = Math.min(units, room);
		settle(stored() + taken);
		changed();
		return taken;
	}

	public int lightLevel()
	{
		long stored = stored();
		if (stored <= 0)
		{
			return 0;
		}
		return (int) Math.clamp(Math.round(15.0 * stored / CHARGE), 1, 15);
	}

	public long stored()
	{
		if (gem.isEmpty())
		{
			return 0;
		}
		return Gems.dunRemaining(light, CHARGE, leakTicks(), InvestitureClock.now() - settledAt);
	}

	public long extract(long units, boolean simulate)
	{
		if (gem.isEmpty() || units <= 0)
		{
			return 0;
		}
		long held = stored();
		long taken = Math.min(units, held);
		if (!simulate && taken > 0)
		{
			settle(held - taken);
			changed();
		}
		return taken;
	}

	private void changed()
	{
		setChanged();
		refreshLight();
	}

	private void refreshLight()
	{
		if (level == null || level.isClientSide)
		{
			return;
		}
		BlockState state = getBlockState();
		if (!state.hasProperty(OathgateLampBlock.LIGHT))
		{
			return;
		}
		int gemId = Gems.of(gem).map(g -> g.gem().getID()).orElse(state.getValue(OathgateLampBlock.GEM));
		BlockState next = state.setValue(OathgateLampBlock.LIGHT, lightLevel())
				.setValue(OathgateLampBlock.GEM, gemId);
		if (next != state)
		{
			level.setBlock(worldPosition, next, Block.UPDATE_ALL);
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
	{
		super.saveAdditional(tag, registries);
		if (!gem.isEmpty())
		{
			tag.put(TAG_GEM, gem.save(registries));
		}
		tag.putBoolean(TAG_BUILT, built);
		tag.putBoolean(TAG_SEALED, sealed);
		tag.putLong(TAG_LIGHT, light);
		tag.putLong(TAG_SETTLED, settledAt);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
	{
		super.loadAdditional(tag, registries);
		gem = tag.contains(TAG_GEM)
		      ? ItemStack.parseOptional(registries, tag.getCompound(TAG_GEM))
		      : ItemStack.EMPTY;
		built = tag.getBoolean(TAG_BUILT);
		sealed = tag.getBoolean(TAG_SEALED);
		light = tag.getLong(TAG_LIGHT);
		settledAt = tag.getLong(TAG_SETTLED);
	}
}
