package de.specs.morph;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import de.specs.morph.Maps.Builder;
import de.specs.morph.Maps.Palette;

/** Farm on rolling hills: farmhouse with garden, red barn, four crop fields, pastures, chicken coop, pond, orchard trees. */
final class FarmMap {
	private final Builder b;

	FarmMap(Builder b) {
		this.b = b;
	}

	List<BlockPos> build() {
		b.hills(-1, 6, 22);
		b.pad(7, 7, 18, 16, 2, 4);      // farmhouse
		b.pad(39, 5, 56, 20, 2, 4);     // barn
		b.pad(5, 35, 30, 58, 1, 4);     // fields
		b.pad(23, 21, 37, 33, 2, 4);    // yard with the well
		b.pad(19, 5, 29, 15, 2, 3);     // chicken coop
		b.pad(31, 37, 37, 45, 1, 3);    // pond
		b.paintTerrain((x, z) -> b.s(b.random.nextInt(45) == 0 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK));

		// pond with sugar cane and lily pads
		for (int x = 30; x <= 38; x++)
			for (int z = 36; z <= 46; z++) {
				double dx = (x - 34) / 4.2, dz = (z - 41) / 5.2;
				double d = dx * dx + dz * dz;
				if (d < 1.0) {
					int g = b.h[x][z];
					b.set(x, g, z, Blocks.WATER);
					if (d < 0.55) b.set(x, g - 1, z, Blocks.WATER);
					b.set(x, g - 2, z, Blocks.CLAY);
					if (b.random.nextInt(9) == 0) b.set(x, g + 1, z, Blocks.LILY_PAD);
				} else if (d < 1.4) {
					int g = b.h[x][z];
					b.set(x, g, z, b.random.nextBoolean() ? Blocks.SAND : Blocks.GRASS_BLOCK);
					if (b.random.nextInt(4) == 0) {
						b.set(x, g + 1, z, Blocks.SUGAR_CANE);
						b.set(x, g + 2, z, Blocks.SUGAR_CANE);
					}
				}
			}

		// buildings
		b.house(8, 8, 17, 15, 3, Palette.OAK, Direction.SOUTH, true);
		barn();
		b.house(21, 7, 26, 11, 3, Palette.SPRUCE, Direction.SOUTH, false); // chicken coop

		// farmhouse garden with picket fence
		b.flowerBed(8, 18, 11, 21);
		b.flowerBed(14, 18, 17, 21);
		b.fenceLine(6, 17, 6, 23, Blocks.OAK_FENCE);
		b.fenceLine(6, 23, 19, 23, Blocks.OAK_FENCE);
		b.fenceLine(19, 23, 19, 17, Blocks.OAK_FENCE);
		b.set(12, b.ground(12, 23), 23, b.s(Blocks.OAK_FENCE_GATE).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));

		// chicken run around the coop
		b.fenceLine(19, 13, 19, 18, Blocks.SPRUCE_FENCE);
		b.fenceLine(19, 18, 29, 18, Blocks.SPRUCE_FENCE);
		b.fenceLine(29, 18, 29, 5, Blocks.SPRUCE_FENCE);
		b.fenceLine(29, 5, 19, 5, Blocks.SPRUCE_FENCE);
		b.fenceLine(19, 5, 19, 6, Blocks.SPRUCE_FENCE);

		fields();
		pastures();

		// yard: well, hay, paths and lamps
		b.well(29, 26);
		b.path(12, 17, 12, 27, 3);
		b.path(12, 27, 37, 27, 3);
		b.path(30, 27, 30, 34, 3);
		b.path(37, 27, 38, 13, 3);
		b.path(30, 20, 24, 13, 2);
		b.lampPost(26, 24, Blocks.OAK_FENCE);
		b.lampPost(34, 30, Blocks.OAK_FENCE);
		b.lampPost(15, 29, Blocks.OAK_FENCE);
		b.haystack(34, 22);
		b.haystack(25, 31);
		b.set(33, b.ground(33, 31), 31, Blocks.COMPOSTER);
		b.set(24, b.ground(24, 22), 22, Blocks.BARREL);

		// trees around the edges (an orchard feel)
		int[][] oaks = {{3, 3}, {2, 22}, {3, 31}, {60, 3}, {36, 3}, {61, 23}, {2, 61}, {33, 61}, {60, 62}, {46, 24}, {2, 46}};
		for (int[] t : oaks) b.oak(t[0], t[1], 5 + b.random.nextInt(2));
		int[][] birches = {{31, 3}, {61, 44}, {14, 61}, {35, 50}};
		for (int[] t : birches) b.birch(t[0], t[1], 6);
		for (int i = 0; i < 14; i++) b.bush(b.random.nextInt(64), b.random.nextInt(64));
		b.plants(700, 0, 0, 63, 63, 0.12);

		// animals
		b.spawn(EntityTypes.COW, 8, 41, 27, 60, 41);
		b.spawn(EntityTypes.SHEEP, 8, 41, 27, 60, 41);
		b.spawn(EntityTypes.HORSE, 2, 41, 27, 60, 41);
		b.spawn(EntityTypes.PIG, 10, 41, 46, 60, 60);
		b.spawn(EntityTypes.CHICKEN, 12, 20, 12, 28, 17);
		b.spawn(EntityTypes.CAT, 2, 9, 17, 17, 22);
		return List.of(b.at(29, 29), b.at(31, 29), b.at(27, 29), b.at(31, 24));
	}

	private void barn() {
		b.house(40, 6, 55, 19, 3, Palette.BARN, Direction.WEST, false);
		// big barn doors on the south side (3 wide, 3 high)
		for (int x = 46; x <= 48; x++)
			for (int dy = 3; dy <= 5; dy++) b.set(x, dy, 19, Blocks.AIR);
		b.set(45, 6, 20, b.stairs(Blocks.DARK_OAK_STAIRS, Direction.EAST, true));
		b.set(49, 6, 20, b.stairs(Blocks.DARK_OAK_STAIRS, Direction.WEST, true));
		b.fill(46, 6, 20, 48, 6, 20, b.slab(Blocks.DARK_OAK_SLAB, true));
		// hay loft and stalls inside
		b.fill(41, 3, 7, 44, 4, 9, Blocks.HAY_BLOCK);
		b.fill(51, 3, 7, 54, 3, 10, Blocks.HAY_BLOCK);
		for (int z = 8; z <= 17; z += 3) b.set(50, 3, z, Blocks.SPRUCE_FENCE);
		b.set(42, 3, 17, Blocks.CAULDRON);
		b.set(43, 3, 17, Blocks.BARREL);
		// hay bales outside
		b.haystack(57, 21);
		b.haystack(41, 22);
	}

	private void fields() {
		Block[] crops = {Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS};
		int[][] plots = {{6, 36, 16, 45}, {19, 36, 29, 45}, {6, 48, 16, 57}, {19, 48, 29, 57}};
		for (int i = 0; i < plots.length; i++) {
			int[] p = plots[i];
			Block crop = crops[i];
			for (int x = p[0]; x <= p[2]; x++)
				for (int z = p[1]; z <= p[3]; z++) {
					int g = b.h[x][z];
					boolean edge = x == p[0] || x == p[2] || z == p[1] || z == p[3];
					if (edge) {
						b.set(x, g, z, b.log(Blocks.OAK_LOG, (z == p[1] || z == p[3]) ? Direction.Axis.X : Direction.Axis.Z));
						continue;
					}
					boolean water = z == (p[1] + p[3]) / 2;
					if (water) {
						b.set(x, g, z, Blocks.WATER);
						continue;
					}
					b.set(x, g, z, b.s(Blocks.FARMLAND).setValue(BlockStateProperties.MOISTURE, 7));
					BlockState c = b.s(crop);
					if (crop == Blocks.BEETROOTS) c = c.setValue(BlockStateProperties.AGE_3, 3);
					else c = c.setValue(BlockStateProperties.AGE_7, 7);
					b.set(x, g + 1, z, c);
				}
		}
		// paths between the fields, composter in the middle, scarecrows
		b.path(17, 35, 17, 58, 2);
		b.path(5, 46, 30, 46, 2);
		b.set(17, b.ground(17, 46), 46, Blocks.COMPOSTER);
		b.scarecrow(11, 41);
		b.scarecrow(24, 53);
		b.lampPost(30, 46, Blocks.OAK_FENCE);
		b.lampPost(5, 47, Blocks.OAK_FENCE);
	}

	private void pastures() {
		// cow/sheep/horse meadow and pig pen, the fences follow the hills
		b.fenceLine(40, 26, 62, 26, Blocks.OAK_FENCE);
		b.fenceLine(62, 26, 62, 62, Blocks.OAK_FENCE);
		b.fenceLine(62, 62, 40, 62, Blocks.OAK_FENCE);
		b.fenceLine(40, 62, 40, 26, Blocks.OAK_FENCE);
		b.fenceLine(40, 43, 62, 43, Blocks.OAK_FENCE);
		b.set(40, b.ground(40, 30), 30, b.s(Blocks.OAK_FENCE_GATE).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
		b.set(40, b.ground(40, 50), 50, b.s(Blocks.OAK_FENCE_GATE).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
		// water troughs and a feeding spot
		for (int[] t : new int[][] {{50, 33}, {52, 52}}) {
			int g = b.h[t[0]][t[1]];
			b.set(t[0], g, t[1], Blocks.WATER);
			b.set(t[0] + 1, g, t[1], Blocks.WATER);
		}
		b.haystack(57, 37);
		b.haystack(46, 56);
		b.oak(55, 31, 5);
		b.oak(48, 58, 5);
		// pig mud
		for (int x = 54; x <= 59; x++)
			for (int z = 48; z <= 53; z++) if (b.random.nextInt(3) > 0) b.set(x, b.h[x][z], z, Blocks.MUD);
	}
}
