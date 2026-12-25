/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.registries;

import leaf.cosmere.common.registration.impl.BiomeSourceDeferredRegister;
import leaf.cosmere.common.registration.impl.BiomeSourceRegistryObject;
import leaf.cosmere.common.registration.impl.DensityFunctionTypeDeferredRegister;
import leaf.cosmere.common.registration.impl.DensityFunctionTypeRegistryObject;
import leaf.cosmere.common.registration.impl.StructurePieceTypeDeferredRegister;
import leaf.cosmere.common.registration.impl.StructurePieceTypeRegistryObject;
import leaf.cosmere.common.registration.impl.StructurePlacementTypeDeferredRegister;
import leaf.cosmere.common.registration.impl.StructurePlacementTypeRegistryObject;
import leaf.cosmere.common.registration.impl.StructureTypeDeferredRegister;
import leaf.cosmere.common.registration.impl.StructureTypeRegistryObject;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.worldgen.KharbranthCleft;
import leaf.cosmere.surgebinding.common.worldgen.KholinarHill;
import leaf.cosmere.surgebinding.common.worldgen.RosharBiomeSource;
import leaf.cosmere.surgebinding.common.worldgen.RosharMapDensityFunction;
import leaf.cosmere.surgebinding.common.worldgen.RosharRivers;
import leaf.cosmere.surgebinding.common.worldgen.ShatteredPlains;
import leaf.cosmere.surgebinding.common.worldgen.ThaylenLait;
import leaf.cosmere.surgebinding.common.worldgen.UrithiruPlateau;
import leaf.cosmere.surgebinding.common.worldgen.horneater.HorneaterCalderaTerrain;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgatePiece;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgatePlacement;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateStructure;

public class SurgebindingWorldgen
{
	public static final BiomeSourceDeferredRegister BIOME_SOURCES = new BiomeSourceDeferredRegister(Surgebinding.MODID);
	public static final DensityFunctionTypeDeferredRegister DENSITY_FUNCTION_TYPES =
			new DensityFunctionTypeDeferredRegister(Surgebinding.MODID);

	public static final BiomeSourceRegistryObject<RosharBiomeSource> ROSHAR_BIOME_SOURCE =
			BIOME_SOURCES.register("roshar_map", () -> RosharBiomeSource.CODEC);

	public static final DensityFunctionTypeRegistryObject<RosharMapDensityFunction> ROSHAR_MAP_DENSITY =
			DENSITY_FUNCTION_TYPES.register("roshar_map", () -> RosharMapDensityFunction.MAP_CODEC);
	public static final DensityFunctionTypeRegistryObject<UrithiruPlateau> URITHIRU_PLATEAU =
			DENSITY_FUNCTION_TYPES.register("urithiru_plateau", () -> UrithiruPlateau.MAP_CODEC);
	public static final DensityFunctionTypeRegistryObject<ShatteredPlains> SHATTERED_PLAINS =
			DENSITY_FUNCTION_TYPES.register("shattered_plains", () -> ShatteredPlains.MAP_CODEC);
	public static final DensityFunctionTypeRegistryObject<KharbranthCleft> KHARBRANTH_CLEFT =
			DENSITY_FUNCTION_TYPES.register("kharbranth_cleft", () -> KharbranthCleft.MAP_CODEC);
	public static final DensityFunctionTypeRegistryObject<KholinarHill> KHOLINAR_HILL =
			DENSITY_FUNCTION_TYPES.register("kholinar_hill", () -> KholinarHill.MAP_CODEC);
	public static final DensityFunctionTypeRegistryObject<ThaylenLait> THAYLEN_LAIT =
			DENSITY_FUNCTION_TYPES.register("thaylen_lait", () -> ThaylenLait.MAP_CODEC);
	//the horneater peaks' calderas
	public static final DensityFunctionTypeRegistryObject<HorneaterCalderaTerrain> HORNEATER_CALDERAS =
			DENSITY_FUNCTION_TYPES.register("horneater_calderas", () -> HorneaterCalderaTerrain.MAP_CODEC);
	public static final DensityFunctionTypeRegistryObject<RosharRivers> ROSHAR_RIVERS =
			DENSITY_FUNCTION_TYPES.register("roshar_rivers", () -> RosharRivers.MAP_CODEC);

	public static final StructureTypeDeferredRegister STRUCTURE_TYPES = new StructureTypeDeferredRegister(Surgebinding.MODID);
	public static final StructurePlacementTypeDeferredRegister STRUCTURE_PLACEMENTS =
			new StructurePlacementTypeDeferredRegister(Surgebinding.MODID);
	public static final StructurePieceTypeDeferredRegister STRUCTURE_PIECES =
			new StructurePieceTypeDeferredRegister(Surgebinding.MODID);

	public static final StructureTypeRegistryObject<OathgateStructure> OATHGATE =
			STRUCTURE_TYPES.registerCodec("oathgate", () -> OathgateStructure.CODEC);
	public static final StructurePlacementTypeRegistryObject<OathgatePlacement> OATHGATE_PLACEMENT =
			STRUCTURE_PLACEMENTS.registerCodec("oathgate_sites", () -> OathgatePlacement.CODEC);
	public static final StructurePieceTypeRegistryObject OATHGATE_PIECE =
			STRUCTURE_PIECES.register("oathgate", () -> OathgatePiece::new);
}
