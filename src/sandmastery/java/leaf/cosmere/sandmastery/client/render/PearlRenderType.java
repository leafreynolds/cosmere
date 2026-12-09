package leaf.cosmere.sandmastery.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import leaf.cosmere.sandmastery.common.Sandmastery;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

//the mother-of-pearl sheen drawn over pearl-textured blocks and items and over ribbons, see shaders/core/rendertype_pearl
public final class PearlRenderType extends RenderType
{
	private static ShaderInstance shader;

	public static void setShader(ShaderInstance loaded)
	{
		shader = loaded;
	}

	public static final RenderType PEARL = pearl("pearl", InventoryMenu.BLOCK_ATLAS, CULL);

	//the ribbons' own sand texture rather than the block atlas, and both sides drawn since a ribbon strip turns to face the camera
	public static final RenderType RIBBON_PEARL = pearl("ribbon_pearl", Sandmastery.rl("textures/block/white_sand.png"), NO_CULL);

	private static RenderType pearl(String name, ResourceLocation texture, CullStateShard cull)
	{
		return create(Sandmastery.MODID + ":" + name,
				DefaultVertexFormat.NEW_ENTITY,
				VertexFormat.Mode.QUADS,
				1536,
				false,
				true,
				CompositeState.builder()
						.setShaderState(new ShaderStateShard(() -> shader))
						.setTextureState(new TextureStateShard(texture, false, false))
						.setTransparencyState(TRANSLUCENT_TRANSPARENCY)
						.setLightmapState(LIGHTMAP)
						.setCullState(cull)
						//drawn over the block's own faces, so nudged toward the camera and kept out of the depth buffer
						.setLayeringState(VIEW_OFFSET_Z_LAYERING)
						.setWriteMaskState(COLOR_WRITE)
						.setOutputState(TRANSLUCENT_TARGET)
						.createCompositeState(false));
	}

	//only here to reach RenderType's protected state pieces, never built
	private PearlRenderType(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize, boolean affectsCrumbling, boolean sortOnUpload, Runnable setup, Runnable clear)
	{
		super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setup, clear);
	}
}
