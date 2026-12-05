/*
 * File updated ~ 8 - 10 - 2024 ~ Leaf
 */

package leaf.cosmere.allomancy;

import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.items.MetalVialItem;
import leaf.cosmere.allomancy.common.registries.AllomancyItems;
import leaf.cosmere.api.helpers.RegistryHelper;
import leaf.cosmere.api.providers.IItemProvider;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.model.generators.ItemModelBuilder;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelBuilder;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

public class AllomancyItemModelsGen extends ItemModelProvider
{

	public AllomancyItemModelsGen(PackOutput generator, ExistingFileHelper existingFileHelper)
	{
		super(generator, Allomancy.MODID, existingFileHelper);
	}

	@Override
	protected void registerModels()
	{
		for (IItemProvider itemRegistryObject : AllomancyItems.ITEMS.getAllItems())
		{
			String path = itemRegistryObject.getRegistryName().getPath();
			Item item = itemRegistryObject.asItem();

			//blocks have their own model rules
			if (item instanceof BlockItem)
			{
				continue;
			}

			if (item == AllomancyItems.METAL_VIAL.get())
			{
				metalVial(path);
				continue;
			}

			//else normal item texture rules apply
			simpleItem(path, path);
		}

	}

	//item/generated only takes five layers, so filled vials are built a pixel at a time
	// from the vial and shavings sprites, each step of shavings gets its own tint
	private void metalVial(String path)
	{
		final boolean[][] glass = opaquePixels(path);
		final boolean[][] shavings = opaquePixels(path + "_shavings");

		//pixels fill bottom row first, left to right
		final List<int[]> fillOrder = new ArrayList<>();
		for (int y = 15; y >= 0; y--)
		{
			for (int x = 0; x < 16; x++)
			{
				if (shavings[x][y])
				{
					fillOrder.add(new int[]{x, y});
				}
			}
		}

		ItemModelBuilder base = getBuilder(path + "_filled")
				.texture("particle", modLoc("item/" + path))
				.texture("glass", modLoc("item/" + path))
				.texture("shavings", modLoc("item/" + path + "_shavings"))
				.guiLight(BlockModel.GuiLight.FRONT);
		generatedTransforms(base);

		ItemModelBuilder vial = simpleItem(path, path);
		for (int fill = 1; fill <= MetalVialItem.FILL_STEPS; fill++)
		{
			//which step each shown pixel belongs to, -1 for the glass
			final int[][] step = new int[16][16];
			for (int[] row : step)
			{
				Arrays.fill(row, -2);
			}
			for (int x = 0; x < 16; x++)
			{
				for (int y = 0; y < 16; y++)
				{
					if (glass[x][y])
					{
						step[x][y] = -1;
					}
				}
			}
			//the filled pixels still rise from the bottom, but which step each one shows
			// is shuffled so the metals look mixed, seeded so the models don't change between runs
			final List<Integer> steps = new ArrayList<>();
			for (int i = 0; i < fillOrder.size(); i++)
			{
				final int pixelStep = i * MetalVialItem.FILL_STEPS / fillOrder.size();
				if (pixelStep < fill)
				{
					steps.add(pixelStep);
				}
			}
			Collections.shuffle(steps, new Random(fill));
			for (int i = 0; i < steps.size(); i++)
			{
				step[fillOrder.get(i)[0]][fillOrder.get(i)[1]] = steps.get(i);
			}

			ItemModelBuilder filled = getBuilder(path + "_filled_" + fill).parent(base);
			for (int x = 0; x < 16; x++)
			{
				for (int y = 0; y < 16; y++)
				{
					if (step[x][y] != -2)
					{
						pixel(filled, step, x, y);
					}
				}
			}
			vial.override()
					.predicate(MetalVialItem.FILL, fill)
					.model(filled)
					.end();
		}
	}

	//a one pixel cube, sides only where nothing is next to it, like item/generated
	private static void pixel(ItemModelBuilder model, int[][] step, int x, int y)
	{
		final int tint = step[x][y];
		final String texture = tint < 0 ? "#glass" : "#shavings";
		ModelBuilder<ItemModelBuilder>.ElementBuilder element = model.element()
				.from(x, 15 - y, 7.5f)
				.to(x + 1, 16 - y, 8.5f);
		for (Direction dir : Direction.values())
		{
			final int nx = x + dir.getStepX();
			//model y points up, texture y points down
			final int ny = y - dir.getStepY();
			final boolean covered = dir.getAxis() != Direction.Axis.Z
					&& nx >= 0 && nx < 16 && ny >= 0 && ny < 16
					&& step[nx][ny] != -2;
			if (covered)
			{
				continue;
			}
			ModelBuilder<ItemModelBuilder>.ElementBuilder.FaceBuilder face = element.face(dir)
					.texture(texture)
					.uvs(dir == Direction.NORTH ? x + 1 : x, y, dir == Direction.NORTH ? x : x + 1, y + 1);
			if (tint >= 0)
			{
				//tint 0 is the glass, so steps start at 1
				face.tintindex(tint + 1);
			}
		}
	}

	private boolean[][] opaquePixels(String texture)
	{
		final ResourceLocation loc = modLoc(texture.startsWith("item/") ? texture : "item/" + texture);
		try (InputStream stream = existingFileHelper.getResource(loc, PackType.CLIENT_RESOURCES, ".png", "textures").open())
		{
			final BufferedImage image = ImageIO.read(stream);
			final boolean[][] opaque = new boolean[16][16];
			for (int x = 0; x < 16; x++)
			{
				for (int y = 0; y < 16; y++)
				{
					opaque[x][y] = (image.getRGB(x, y) >>> 24) != 0;
				}
			}
			return opaque;
		}
		catch (IOException e)
		{
			throw new UncheckedIOException("couldn't read " + loc, e);
		}
	}

	//same display as item/generated
	private static void generatedTransforms(ItemModelBuilder model)
	{
		model.transforms()
				.transform(ItemDisplayContext.GROUND).translation(0, 2, 0).scale(0.5f).end()
				.transform(ItemDisplayContext.HEAD).rotation(0, 180, 0).translation(0, 13, 7).end()
				.transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND).translation(0, 3, 1).scale(0.55f).end()
				.transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND).rotation(0, -90, 25).translation(1.13f, 3.2f, 1.13f).scale(0.68f).end()
				.transform(ItemDisplayContext.FIXED).rotation(0, 180, 0).end()
				.end();
	}

	public String getPath(Supplier<? extends Item> itemSupplier)
	{
		ResourceLocation location = RegistryHelper.get(itemSupplier.get());
		return location.getPath();
	}

	public ItemModelBuilder simpleItem(String path, String texturePath)
	{
		return this.getBuilder(path)
				.parent(new ModelFile.UncheckedModelFile("item/generated"))
				.texture("layer0", modLoc("item/" + texturePath));
	}
}