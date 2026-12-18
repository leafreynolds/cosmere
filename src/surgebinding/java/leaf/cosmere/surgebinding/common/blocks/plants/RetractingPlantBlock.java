package leaf.cosmere.surgebinding.common.blocks.plants;

import leaf.cosmere.surgebinding.common.highstorm.StormWarning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

public abstract class RetractingPlantBlock extends RosharPlantBlock
{
	public static final BooleanProperty RETRACTED = BooleanProperty.create("retracted");
	//furthest any plant notices a player
	public static final int MAX_SENSE = 2;

	public RetractingPlantBlock(Properties properties)
	{
		super(properties.randomTicks());
		registerDefaultState(defaultBlockState().setValue(RETRACTED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
	{
		super.createBlockStateDefinition(builder);
		builder.add(RETRACTED);
	}

	//zero waits to be touched
	public double senseRange()
	{
		return 0;
	}

	protected int reopenDelay(RandomSource random)
	{
		return 60 + random.nextInt(80);
	}

	protected void onRetract(Level level, BlockPos pos)
	{
	}

	public boolean isRetracted(BlockState state)
	{
		return state.getValue(RETRACTED);
	}

	public void retract(Level level, BlockPos pos, BlockState state)
	{
		if (!state.getValue(RETRACTED))
		{
			level.setBlock(pos, state.setValue(RETRACTED, true), Block.UPDATE_CLIENTS);
			onRetract(level, pos);
		}
		level.scheduleTick(pos, this, reopenDelay(level.random));
	}

	protected void open(Level level, BlockPos pos, BlockState state)
	{
		level.setBlock(pos, state.setValue(RETRACTED, false), Block.UPDATE_CLIENTS);
	}

	//something still close enough to keep it shut
	protected boolean disturbed(Level level, BlockPos pos)
	{
		final double range = senseRange();
		if (range > 0)
		{
			final Vec3 centre = pos.getCenter();
			return level.hasNearbyAlivePlayer(centre.x, centre.y, centre.z, range);
		}
		return !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty();
	}

	//a storm is over this spot or due within the warning window
	public static boolean stormNear(Level level, BlockPos pos)
	{
		return level instanceof ServerLevel server && StormWarning.stormNear(server, pos);
	}

	@Override
	protected void entityInside(@NotNull BlockState state, Level level, @NotNull BlockPos pos, @NotNull Entity entity)
	{
		if (!level.isClientSide && entity instanceof LivingEntity && !state.getValue(RETRACTED))
		{
			retract(level, pos, state);
		}
	}

	//standing on the shell shuts it
	@Override
	public void stepOn(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state, @NotNull Entity entity)
	{
		if (!level.isClientSide && entity instanceof LivingEntity && !state.getValue(RETRACTED))
		{
			retract(level, pos, state);
		}
	}

	@Override
	protected void tick(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, @NotNull RandomSource random)
	{
		if (!state.getValue(RETRACTED) || stormNear(level, pos))
		{
			//storms reopen on a random tick
			return;
		}
		if (disturbed(level, pos))
		{
			level.scheduleTick(pos, this, reopenDelay(random));
			return;
		}
		open(level, pos, state);
	}

	@Override
	protected void randomTick(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, @NotNull RandomSource random)
	{
		final boolean storm = stormNear(level, pos);
		if (storm && !state.getValue(RETRACTED))
		{
			level.setBlock(pos, state.setValue(RETRACTED, true), Block.UPDATE_CLIENTS);
		}
		else if (!storm
				&& state.getValue(RETRACTED)
				&& !level.getBlockTicks().hasScheduledTick(pos, this)
				&& !disturbed(level, pos))
		{
			open(level, pos, state);
		}
	}

	//footsteps startle the plants round them, sneaking makes no footsteps
	public static void startleAround(Level level, Vec3 at)
	{
		final BlockPos feet = BlockPos.containing(at);
		final BlockPos min = feet.offset(-MAX_SENSE, -1, -MAX_SENSE);
		final BlockPos max = feet.offset(MAX_SENSE, 1, MAX_SENSE);
		//one chunk check rules out a whole section with no plants in it
		for (int sx = SectionPos.blockToSectionCoord(min.getX()); sx <= SectionPos.blockToSectionCoord(max.getX()); sx++)
		{
			for (int sz = SectionPos.blockToSectionCoord(min.getZ()); sz <= SectionPos.blockToSectionCoord(max.getZ()); sz++)
			{
				final ChunkAccess chunk = level.getChunk(sx, sz, ChunkStatus.FULL, false);
				if (chunk == null)
				{
					continue;
				}
				for (int sy = SectionPos.blockToSectionCoord(min.getY()); sy <= SectionPos.blockToSectionCoord(max.getY()); sy++)
				{
					final int index = level.getSectionIndexFromSectionY(sy);
					if (index < 0 || index >= chunk.getSectionsCount()
							|| !chunk.getSection(index).maybeHas(state -> state.getBlock() instanceof RetractingPlantBlock))
					{
						continue;
					}
					startleInSection(level, at, chunk.getSection(index), min, max, SectionPos.of(sx, sy, sz));
				}
			}
		}
	}

	static void startleInSection(Level level, Vec3 at, LevelChunkSection section, BlockPos min, BlockPos max, SectionPos sectionPos)
	{
		final int x0 = Math.max(min.getX(), sectionPos.minBlockX());
		final int y0 = Math.max(min.getY(), sectionPos.minBlockY());
		final int z0 = Math.max(min.getZ(), sectionPos.minBlockZ());
		final int x1 = Math.min(max.getX(), sectionPos.maxBlockX());
		final int y1 = Math.min(max.getY(), sectionPos.maxBlockY());
		final int z1 = Math.min(max.getZ(), sectionPos.maxBlockZ());
		for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1))
		{
			final BlockState state = section.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
			if (!(state.getBlock() instanceof RetractingPlantBlock plant) || state.getValue(RETRACTED))
			{
				continue;
			}
			final double range = plant.senseRange();
			if (range > 0 && pos.getCenter().distanceToSqr(at) <= range * range)
			{
				plant.retract(level, pos.immutable(), state);
			}
		}
	}
}
