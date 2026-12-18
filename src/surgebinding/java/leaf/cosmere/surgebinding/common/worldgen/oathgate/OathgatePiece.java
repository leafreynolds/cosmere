/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.worldgen.oathgate;

import leaf.cosmere.surgebinding.common.registries.SurgebindingWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.neoforge.common.world.PieceBeardifierModifier;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

//a levelling beard would leave a square shelf
public class OathgatePiece extends StructurePiece implements PieceBeardifierModifier
{
	private final OathgateLayout layout;
	private final OathgateLayout.Part part;

	public OathgatePiece(OathgateLayout layout, OathgateLayout.Part part)
	{
		super(SurgebindingWorldgen.OATHGATE_PIECE.get(), 0, layout.box(part));
		this.layout = layout;
		this.part = part;
	}

	public OathgatePiece(StructurePieceSerializationContext context, CompoundTag tag)
	{
		super(SurgebindingWorldgen.OATHGATE_PIECE.get(), tag);
		this.layout = OathgateLayout.load(tag.getCompound("layout"));
		this.part = OathgateLayout.Part.valueOf(tag.getString("part").toUpperCase(Locale.ROOT));
	}

	public OathgateLayout layout()
	{
		return layout;
	}

	public OathgateLayout.Part part()
	{
		return part;
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag)
	{
		CompoundTag l = new CompoundTag();
		layout.save(l);
		tag.put("layout", l);
		tag.putString("part", part.name().toLowerCase(Locale.ROOT));
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
	                        RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pivot)
	{
		draw(new WorldCanvas(level, box), level.getLevel().getServer().getStructureManager());
	}

	public void draw(BlockCanvas canvas, StructureTemplateManager templates)
	{
		if (part == OathgateLayout.Part.TOWER)
		{
			NohadonsStairways.draw(layout, canvas);
			return;
		}
		if (part == OathgateLayout.Part.PLATFORM)
		{
			var template = OathgateTemplates.find(templates, layout.kind(), layout.site());
			if (!layout.kind().cognitive())
			{
				int roomHeight = template.map(t -> t.size().getY()).orElse(0);
				OathgatePlatform.draw(layout, canvas, roomHeight);
				template.ifPresent(t -> OathgateTemplates.draw(t, layout, canvas));
				return;
			}
			template.ifPresent(t ->
			{
				OathgateTemplates.draw(t, layout, canvas);
				ShadesmarDressing.draw(layout, t, canvas);
			});
		}
		else if (layout.kind().cognitive())
		{
			//bridges and walkways would cut through statues
			Set<Long> guard = new HashSet<>();
			OathgateTemplates.find(templates, layout.kind(), layout.site())
					.ifPresent(t -> guard(guard, t, layout));
			if (layout.hasLink())
			{
				OathgateLayout next = layout.nextUrithiruLayout();
				OathgateTemplates.find(templates, next.kind(), next.site())
						.ifPresent(t -> guard(guard, t, next));
			}
			ShadesmarPaths.draw(layout, part, new GuardedCanvas(canvas, guard));
		}
		//approach only levels the ground
	}

	private static void guard(Set<Long> guard, OathgateTemplates.Template t, OathgateLayout g)
	{
		guard.addAll(OathgateTemplates.occupied(t, g));
		guard.addAll(ShadesmarDressing.occupied(g, t));
	}

	//roshar platforms are round inside a square box
	public boolean covers(int x, int z)
	{
		BoundingBox box = getBoundingBox();
		if (x < box.minX() || x > box.maxX() || z < box.minZ() || z > box.maxZ())
		{
			return false;
		}
		if (layout.kind().cognitive() || part == OathgateLayout.Part.TOWER)
		{
			return true;
		}
		return part == OathgateLayout.Part.PLATFORM && OathgatePlatform.covers(layout, x, z);
	}

	@Override
	public BoundingBox getBeardifierBox()
	{
		return layout.beardBox(part);
	}

	@Override
	public TerrainAdjustment getTerrainAdjustment()
	{
		return TerrainAdjustment.NONE;
	}

	@Override
	public int getGroundLevelDelta()
	{
		return 0;
	}
}
