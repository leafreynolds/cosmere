package leaf.cosmere.sandmastery.common.utils;

import leaf.cosmere.api.investiture.AccessList;
import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.api.investiture.ISpender;
import leaf.cosmere.common.investiture.InvestiturePayments;
import leaf.cosmere.common.investiture.PlayerSpender;
import leaf.cosmere.sandmastery.common.investiture.SandCharge;
import leaf.cosmere.sandmastery.common.investiture.SandPouchInvestitureStore;
import leaf.cosmere.sandmastery.common.registries.SandmasteryBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

//where ribbons get their sand: the charged ground around the master first, then the pouches they carry
public final class RibbonSand
{
	private static final int GROUND_REACH = 3;

	private RibbonSand()
	{
	}

	//one draw for forming ribbons, in InvestitureUnits. Ground sand goes black as its charge is taken
	public static long draw(LivingEntity living)
	{
		final Level level = living.level();
		//nearest charged sand first, searching outwards from the feet
		final Optional<BlockPos> nearest = BlockPos.findClosestMatch(living.blockPosition(), GROUND_REACH, GROUND_REACH, pos -> isChargedSand(level.getBlockState(pos)));
		if (nearest.isPresent())
		{
			final BlockPos pos = nearest.get();
			final BlockState state = level.getBlockState(pos);
			final int layers;
			if (state.is(SandmasteryBlocks.TALDAIN_WHITE_SAND_LAYER.getBlock()))
			{
				layers = state.getValue(BlockStateProperties.LAYERS);
				level.setBlockAndUpdate(pos, SandmasteryBlocks.TALDAIN_BLACK_SAND_LAYER.getBlock().defaultBlockState().setValue(BlockStateProperties.LAYERS, layers));
			}
			else
			{
				layers = 8;
				level.setBlockAndUpdate(pos, SandmasteryBlocks.TALDAIN_BLACK_SAND.getBlock().defaultBlockState());
			}
			if (level instanceof ServerLevel serverLevel)
			{
				serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, state), pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0);
			}
			return layers * SandCharge.UNITS_PER_LAYER;
		}

		if (living instanceof Player player && InvestiturePayments.pay(pouchSpender(player), SandCharge.UNITS_PER_LAYER, SandCharge::isSandCharge))
		{
			return SandCharge.UNITS_PER_LAYER;
		}
		return 0;
	}

	private static boolean isChargedSand(BlockState state)
	{
		return state.is(SandmasteryBlocks.TALDAIN_WHITE_SAND_LAYER.getBlock()) || state.is(SandmasteryBlocks.TALDAIN_WHITE_SAND.getBlock());
	}

	private static ISpender pouchSpender(Player player)
	{
		final PlayerSpender carried = new PlayerSpender(player);
		final List<IInvestitureStore> pouches = carried.reachableStores().stream()
				.filter(store -> store instanceof SandPouchInvestitureStore)
				.toList();
		return new ISpender()
		{
			@Override
			public AccessList access()
			{
				return carried.access();
			}

			@Override
			public List<IInvestitureStore> reachableStores()
			{
				return pouches;
			}

			@Override
			public Level level()
			{
				return carried.level();
			}

			@Override
			public Vec3 position()
			{
				return carried.position();
			}
		};
	}
}
