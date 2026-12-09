package de.specs.morph;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import de.specs.morph.Maps.Builder;
import de.specs.morph.Maps.Palette;

/** A hillside village: stone plaza with fountain and market stalls, eight cottages at different heights, gardens and paths. */
final class VillageMap {
	private final Builder b;

	private record House(int x1, int z1, int x2, int z2, Palette p, Direction door, boolean chimney) {}

	private static final House[] HOUSES = {
			new House(4, 4, 12, 11, Palette.OAK, Direction.SOUTH, true),
			new House(20, 3, 28, 10, Palette.SPRUCE, Direction.SOUTH, false),
			new House(45, 4, 54, 12, Palette.BIRCH, Direction.SOUTH, true),
			new House(4, 25, 11, 34, Palette.DARK, Direction.EAST, true),
			new House(51, 26, 58, 34, Palette.OAK, Direction.WEST, false),
			new House(5, 48, 13, 55, Palette.SPRUCE, Direction.NORTH, true),
			new House(25, 51, 33, 58, Palette.BIRCH, Direction.NORTH, false),
			new House(45, 48, 54, 56, Palette.OAK, Direction.NORTH, true)};

	VillageMap(Builder b) {
		this.b = b;
	}

	List<BlockPos> build() {
		b.hills(-1, 8, 20);
		int plaza = 3;
		int[] levels = new int[HOUSES.length];
		for (int i = 0; i < HOUSES.length; i++) {
			House h = HOUSES[i];
			// the house sits at the average height of its spot, so they end up on different levels
			int sum = 0, n = 0;
			for (int x = h.x1(); x <= h.x2(); x++)
				for (int z = h.z1(); z <= h.z2(); z++) {
					sum += b.h[x][z];
					n++;
				}
			levels[i] = Math.round(sum / (float) n);
			b.pad(h.x1() - 1, h.z1() - 1, h.x2() + 1, h.z2() + 1, levels[i], 3);
		}
		b.pad(22, 22, 41, 41, plaza, 5);
		b.paintTerrain((x, z) -> b.s(Blocks.GRASS_BLOCK));

		// plaza: mixed stone floor
		for (int x = 22; x <= 41; x++)
			for (int z = 22; z <= 41; z++) {
				int r = b.random.nextInt(10);
				Block top = r < 4 ? Blocks.STONE_BRICKS : r < 6 ? Blocks.POLISHED_ANDESITE : r < 8 ? Blocks.COBBLESTONE : r < 9 ? Blocks.MOSSY_STONE_BRICKS : Blocks.GRAVEL;
				b.set(x, plaza, z, top);
			}
		fountain(29, 29);
		stalls();
		b.set(25, plaza + 1, 25, Blocks.BELL);
		for (int[] c : new int[][] {{22, 22}, {41, 22}, {22, 41}, {41, 41}}) b.lampPost(c[0], c[1], Blocks.SPRUCE_FENCE);
		// benches
		for (int x = 27; x <= 29; x++) b.set(x, plaza + 1, 38, b.stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH, false));
		for (int x = 34; x <= 36; x++) b.set(x, plaza + 1, 25, b.stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH, false));

		// houses + paths from the plaza to every door
		for (int i = 0; i < HOUSES.length; i++) {
			House h = HOUSES[i];
			b.house(h.x1(), h.z1(), h.x2(), h.z2(), levels[i] + 1, h.p(), h.door(), h.chimney());
			int mx = (h.x1() + h.x2()) / 2, mz = (h.z1() + h.z2()) / 2;
			int dx = switch (h.door()) { case WEST -> h.x1() - 2; case EAST -> h.x2() + 2; default -> mx; };
			int dz = switch (h.door()) { case NORTH -> h.z1() - 2; case SOUTH -> h.z2() + 2; default -> mz; };
			int px = Math.max(22, Math.min(41, dx)), pz = Math.max(22, Math.min(41, dz));
			b.path(dx, dz, px, dz, 2);
			b.path(px, dz, px, pz, 2);
			b.lampPost(dx + 2, dz + 1, Blocks.OAK_FENCE);
		}

		// gardens, a vegetable patch, trees, bushes and flowers
		b.flowerBed(14, 13, 18, 16);
		b.flowerBed(42, 15, 46, 18);
		b.flowerBed(15, 44, 19, 47);
		b.flowerBed(36, 52, 40, 55);
		veggies(14, 36, 19, 41);
		veggies(45, 38, 50, 43);
		int[][] trees = {{2, 18}, {16, 21}, {38, 6}, {60, 4}, {60, 18}, {61, 42}, {38, 60}, {2, 60}, {18, 60}, {60, 60}, {2, 42}};
		for (int i = 0; i < trees.length; i++) {
			if (i % 3 == 2) b.birch(trees[i][0], trees[i][1], 6);
			else b.oak(trees[i][0], trees[i][1], 5);
		}
		for (int i = 0; i < 18; i++) b.bush(b.random.nextInt(64), b.random.nextInt(64));
		b.plants(650, 0, 0, 63, 63, 0.15);

		b.spawn(EntityTypes.VILLAGER, 16, 22, 22, 41, 41);
		b.spawn(EntityTypes.CAT, 4, 18, 18, 45, 45);
		b.spawn(EntityTypes.CHICKEN, 5, 14, 36, 19, 41);
		b.spawn(EntityTypes.IRON_GOLEM, 1, 24, 34, 28, 38);
		return List.of(b.at(24, 30), b.at(39, 33), b.at(31, 24), b.at(33, 39));
	}

	/** Round-ish fountain: stone brick basin, a column with water pouring from the top. */
	private void fountain(int cx, int cz) {
		int g = b.ground(cx, cz);
		for (int x = cx; x <= cx + 5; x++)
			for (int z = cz; z <= cz + 5; z++) {
				boolean corner = (x == cx || x == cx + 5) && (z == cz || z == cz + 5);
				boolean edge = x == cx || x == cx + 5 || z == cz || z == cz + 5;
				if (corner) {
					b.set(x, g, z, Blocks.STONE_BRICKS);
					b.set(x, g + 1, z, Blocks.LANTERN);
				} else if (edge) {
					b.set(x, g, z, b.slab(Blocks.STONE_BRICK_SLAB, false));
				} else {
					b.set(x, g - 1, z, Blocks.WATER);
					b.set(x, g - 2, z, Blocks.STONE_BRICKS);
				}
			}
		for (int dy = -1; dy <= 2; dy++) {
			b.set(cx + 2, g + dy, cz + 2, b.brickMix());
			b.set(cx + 3, g + dy, cz + 3, b.brickMix());
			b.set(cx + 2, g + dy, cz + 3, b.brickMix());
			b.set(cx + 3, g + dy, cz + 2, b.brickMix());
		}
		b.fill(cx + 2, g + 3, cz + 2, cx + 3, g + 3, cz + 3, b.slab(Blocks.STONE_BRICK_SLAB, false));
		b.set(cx + 2, g + 3, cz + 2, Blocks.WATER);
	}

	/** Market stalls with striped wool roofs and goods. */
	private void stalls() {
		int[][] spots = {{23, 27}, {23, 33}, {37, 31}, {37, 36}};
		Block[][] colors = {{Blocks.WOOL.red(), Blocks.WOOL.white()}, {Blocks.WOOL.blue(), Blocks.WOOL.white()},
				{Blocks.WOOL.yellow(), Blocks.WOOL.orange()}, {Blocks.WOOL.green(), Blocks.WOOL.lime()}};
		Block[][] goods = {{Blocks.MELON, Blocks.PUMPKIN, Blocks.HAY_BLOCK}, {Blocks.BARREL, Blocks.BOOKSHELF, Blocks.BARREL},
				{Blocks.HAY_BLOCK, Blocks.COMPOSTER, Blocks.PUMPKIN}, {Blocks.BEE_NEST, Blocks.BARREL, Blocks.MELON}};
		for (int i = 0; i < spots.length; i++) {
			int x = spots[i][0], z = spots[i][1];
			int g = b.ground(x, z);
			for (int[] c : new int[][] {{0, 0}, {2, 0}, {0, 2}, {2, 2}}) {
				b.set(x + c[0], g, z + c[1], Blocks.SPRUCE_FENCE);
				b.set(x + c[0], g + 1, z + c[1], Blocks.SPRUCE_FENCE);
			}
			for (int ox = -1; ox <= 3; ox++)
				for (int oz = -1; oz <= 3; oz++) b.set(x + ox, g + 2, z + oz, colors[i][(ox + 1) % 2]);
			for (int k = 0; k < 3; k++) b.set(x + k, g, z + 1, goods[i][k]);
		}
	}

	private void veggies(int x1, int z1, int x2, int z2) {
		for (int x = x1; x <= x2; x++)
			for (int z = z1; z <= z2; z++) {
				int g = b.h[x][z];
				boolean edge = x == x1 || x == x2 || z == z1 || z == z2;
				if (edge) {
					b.set(x, g + 1, z, Blocks.OAK_FENCE);
				} else if (z == (z1 + z2) / 2) {
					b.set(x, g, z, Blocks.WATER);
				} else {
					b.set(x, g, z, b.s(Blocks.FARMLAND).setValue(BlockStateProperties.MOISTURE, 7));
					b.set(x, g + 1, z, b.s(x % 2 == 0 ? Blocks.CARROTS : Blocks.POTATOES).setValue(BlockStateProperties.AGE_7, 7));
				}
			}
	}
}
