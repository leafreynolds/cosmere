package leaf.cosmere.common.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StructureBlock;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StructureMode;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import javax.annotation.Nullable;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

//build spaces for worldgen templates
public final class StructureBuilds
{
	//no setting changes
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	//problems with a finished box
	public interface Check
	{
		List<Component> problems(ServerLevel level, BoundingBox box);
	}

	//box size and where layer 0 sits
	//floor layer counts up from the box bottom
	public record Preset(Vec3i size, int floorLayer, @Nullable Check check)
	{
	}

	//id prefix to preset
	private static final Map<String, Preset> PRESETS = new ConcurrentHashMap<>();

	private StructureBuilds()
	{
	}

	//covers every id under the prefix
	public static void register(String idPrefix, Preset preset)
	{
		PRESETS.put(idPrefix, preset);
	}

	public static Map<String, Preset> presets()
	{
		return Map.copyOf(PRESETS);
	}

	//longest prefix wins
	public static Optional<Preset> preset(ResourceLocation id)
	{
		String name = id.toString();
		return PRESETS.entrySet().stream()
				.filter(e -> name.startsWith(e.getKey()))
				.max(Comparator.comparingInt(e -> e.getKey().length()))
				.map(Map.Entry::getValue);
	}

	//size when none is given
	public static Optional<Vec3i> defaultSize(ServerLevel level, ResourceLocation id)
	{
		Optional<Vec3i> template = level.getStructureManager().get(id).map(StructureTemplate::getSize);
		return preset(id).map(p -> template.map(t -> fit(p.size(), t)).orElse(p.size())).or(() -> template);
	}

	//big enough for the old template too
	private static Vec3i fit(Vec3i box, Vec3i template)
	{
		return new Vec3i(Math.max(box.getX(), template.getX()), Math.max(box.getY(), template.getY()),
				Math.max(box.getZ(), template.getZ()));
	}

	public static int floorLayer(ResourceLocation id)
	{
		return preset(id).map(Preset::floorLayer).orElse(0);
	}

	//floor is the centre block of layer 0
	public static StructureBuildData.Build setup(ServerLevel level, ResourceLocation id, BlockPos floor, Vec3i size)
	{
		int layer = floorLayer(id);
		BlockPos origin = new BlockPos(floor.getX() - size.getX() / 2, floor.getY() - layer,
				floor.getZ() - size.getZ() / 2);
		StructureBuildData.Build build = new StructureBuildData.Build(id, level.dimension(), origin, size, layer);

		BlockState voidState = Blocks.STRUCTURE_VOID.defaultBlockState();
		BoundingBox box = build.box();
		for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(),
				box.maxX(), box.maxY(), box.maxZ()))
		{
			level.setBlock(p, voidState, QUIET);
		}

		//start from the current template
		level.getStructureManager().get(id).ifPresent(t ->
		{
			Vec3i ts = t.getSize();
			BlockPos at = origin.offset((size.getX() - ts.getX()) / 2, 0, (size.getZ() - ts.getZ()) / 2);
			t.placeInWorld(level, at, at, new StructurePlaceSettings(), RandomSource.create(), QUIET);
		});

		//vanilla blocks for anyone who prefers them
		BlockPos corner = new BlockPos(origin.getX() - 1, origin.getY() + layer, origin.getZ() - 1);
		structureBlock(level, corner, build, StructureMode.SAVE);
		structureBlock(level, corner.north(), build, StructureMode.LOAD);

		StructureBuildData.get(level.getServer()).put(build);
		return build;
	}

	private static void structureBlock(ServerLevel level, BlockPos at, StructureBuildData.Build build,
	                                   StructureMode mode)
	{
		level.setBlock(at, Blocks.STRUCTURE_BLOCK.defaultBlockState().setValue(StructureBlock.MODE, mode), QUIET);
		if (level.getBlockEntity(at) instanceof StructureBlockEntity block)
		{
			block.setStructureName(build.id());
			block.setMode(mode);
			block.setStructurePos(build.origin().subtract(at));
			block.setStructureSize(build.size());
			block.setIgnoreEntities(true);
			block.setShowBoundingBox(true);
			block.setChanged();
			BlockState state = level.getBlockState(at);
			level.sendBlockUpdated(at, state, state, Block.UPDATE_ALL);
		}
	}

	public record Export(boolean saved, Path path, List<Component> problems)
	{
	}

	//save the box as the template
	public static Export export(ServerLevel level, StructureBuildData.Build build, String author)
	{
		List<Component> problems = new ArrayList<>();
		preset(build.id()).map(Preset::check).ifPresent(c -> problems.addAll(c.problems(level, build.box())));

		StructureTemplateManager manager = level.getStructureManager();
		//fresh object, old parse caches miss
		manager.remove(build.id());
		StructureTemplate template = manager.getOrCreate(build.id());
		template.fillFromWorld(level, build.origin(), build.size(), false, Blocks.STRUCTURE_VOID);
		template.setAuthor(author);
		boolean saved = manager.save(build.id());
		Path path = manager.createAndValidatePathToGeneratedStructure(build.id(), ".nbt");
		return new Export(saved, path, problems);
	}
}
