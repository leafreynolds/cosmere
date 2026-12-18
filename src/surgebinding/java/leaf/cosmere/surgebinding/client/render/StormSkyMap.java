package leaf.cosmere.surgebinding.client.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.nio.FloatBuffer;

//height where open sky starts, around the camera
public final class StormSkyMap
{
	public static final int SIZE = 128;
	private static final int MOVE = 8;
	private static final int REFRESH_TICKS = 10;

	private static final FloatBuffer DATA = BufferUtils.createFloatBuffer(SIZE * SIZE);

	private static int texture = -1;
	private static int originX = Integer.MIN_VALUE;
	private static int originZ;
	private static long builtAt;

	private StormSkyMap()
	{
	}

	public static int originX()
	{
		return originX;
	}

	public static int originZ()
	{
		return originZ;
	}

	//leaves don't count as a roof
	private static int openFrom(ClientLevel level, int x, int z)
	{
		//clients only get the motion blocking heightmap
		final int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, top - 1, z);
		final int floor = Math.max(level.getMinBuildHeight(), top - 32);
		while (cursor.getY() >= floor && level.getBlockState(cursor).is(BlockTags.LEAVES))
		{
			cursor.move(0, -1, 0);
		}
		return cursor.getY() + 1;
	}

	public static int update(ClientLevel level, Vec3 cam)
	{
		final int cx = Mth.floor(cam.x) - SIZE / 2;
		final int cz = Mth.floor(cam.z) - SIZE / 2;
		final long now = level.getGameTime();
		final boolean moved = Math.abs(cx - originX) >= MOVE || Math.abs(cz - originZ) >= MOVE;
		if (texture != -1 && !moved && now - builtAt < REFRESH_TICKS && now >= builtAt)
		{
			return texture;
		}
		originX = cx;
		originZ = cz;
		builtAt = now;

		DATA.clear();
		for (int z = 0; z < SIZE; z++)
		{
			for (int x = 0; x < SIZE; x++)
			{
				DATA.put(openFrom(level, cx + x, cz + z));
			}
		}
		DATA.flip();

		if (texture == -1)
		{
			texture = TextureUtil.generateTextureId();
			GlStateManager._bindTexture(texture);
			GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
			GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
			GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL30.GL_CLAMP_TO_EDGE);
			GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL30.GL_CLAMP_TO_EDGE);
		}
		else
		{
			GlStateManager._bindTexture(texture);
		}
		GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 4);
		GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0);
		GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0);
		GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0);
		GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_R32F, SIZE, SIZE, 0, GL11.GL_RED, GL11.GL_FLOAT, DATA);
		GlStateManager._bindTexture(0);
		return texture;
	}
}
