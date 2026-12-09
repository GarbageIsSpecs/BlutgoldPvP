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

/**
 * A big public aquarium hall: quartz walls, glass roof with prismarine beams, a giant tank with a dark prismarine frame,
 * a glass tunnel straight through the water, sand dunes, colour-grouped coral reefs, a kelp forest, a rock arch,
 * a small shipwreck and glowing sea pickles.
 */
final class AquariumMap {
	private final Builder b;

	// tank inside (water) area
	private static final int T1 = 6, T2 = 57;
	private static final int BOTTOM = -6, TOP = 12;
	// tunnel (air inside) along x
	private static final int TUN_Z1 = 31, TUN_Z2 = 32;

	AquariumMap(Builder b) {
		this.b = b;
	}

	private boolean tunnel(int x, int z) {
		return z >= TUN_Z1 - 1 && z <= TUN_Z2 + 1;
	}

	List<BlockPos> build() {
		hall();
		tankShell();

		// 1. fill the tank with water (no block updates needed, it is all source water)
		BlockState water = b.s(Blocks.WATER);
		for (int x = T1; x <= T2; x++)
			for (int z = T1; z <= T2; z++)
				for (int dy = BOTTOM; dy <= TOP; dy++) b.raw(x, dy, z, water);

		// 2. sand dunes on the bottom
		b.hills(BOTTOM, BOTTOM + 4, 10);
		for (int x = T1; x <= T2; x++)
			for (int z = T1; z <= T2; z++) {
				int top = b.h[x][z];
				for (int dy = BOTTOM; dy <= top; dy++) {
					int r = b.random.nextInt(12);
					b.set(x, dy, z, dy == top && r == 0 ? Blocks.GRAVEL : dy == top && r == 1 ? Blocks.CLAY : Blocks.SAND);
				}
			}

		// 3. the glass tunnel
		tunnel();

		// 4. reefs: one colour family per corner, like a painter would plan it
		reef(9, 9, 24, 26, Blocks.TUBE_CORAL_BLOCK, Blocks.TUBE_CORAL, Blocks.TUBE_CORAL_FAN);       // blue
		reef(38, 9, 54, 26, Blocks.BRAIN_CORAL_BLOCK, Blocks.BRAIN_CORAL, Blocks.BRAIN_CORAL_FAN);   // pink
		reef(9, 37, 24, 54, Blocks.BUBBLE_CORAL_BLOCK, Blocks.BUBBLE_CORAL, Blocks.BUBBLE_CORAL_FAN); // purple
		reef(38, 37, 54, 54, Blocks.FIRE_CORAL_BLOCK, Blocks.FIRE_CORAL, Blocks.FIRE_CORAL_FAN);     // red
		reef(42, 42, 54, 54, Blocks.HORN_CORAL_BLOCK, Blocks.HORN_CORAL, Blocks.HORN_CORAL_FAN);     // yellow mixed into red
		kelpForest(26, 8, 37, 24);
		kelpForest(26, 39, 37, 55);
		arch(14, 28);
		shipwreck(42, 15);
		seagrass();
		pickles();

		// 5. fish
		b.spawnFish(EntityTypes.TROPICAL_FISH, 24, T1 + 1, T1 + 1, T2 - 1, T2 - 1, this::tunnel);
		b.spawnFish(EntityTypes.COD, 10, T1 + 1, T1 + 1, T2 - 1, T2 - 1, this::tunnel);
		b.spawnFish(EntityTypes.SALMON, 8, T1 + 1, T1 + 1, T2 - 1, T2 - 1, this::tunnel);
		b.spawnFish(EntityTypes.SQUID, 5, T1 + 1, T1 + 1, T2 - 1, T2 - 1, this::tunnel);
		b.spawnFish(EntityTypes.GLOW_SQUID, 4, T1 + 1, T1 + 1, T2 - 1, T2 - 1, this::tunnel);
		b.spawnFish(EntityTypes.PUFFERFISH, 3, T1 + 1, T1 + 1, T2 - 1, T2 - 1, this::tunnel);
		b.spawnFish(EntityTypes.DOLPHIN, 2, T1 + 1, T1 + 1, T2 - 1, T2 - 1, this::tunnel);
		for (int i = 0; i < 4; i++) {
			int x = T1 + 2 + b.random.nextInt(T2 - T1 - 4), z = T1 + 2 + b.random.nextInt(T2 - T1 - 4);
			if (!tunnel(x, z)) b.spawnAt(EntityTypes.TURTLE, x, b.h[x][z] + 1, z);
		}
		return List.of(b.at(20, 0, 31), b.at(44, 0, 32), b.at(2, 0, 2), b.at(61, 0, 61));
	}

	/** The hall around the tank: floor, walls with windows, glass roof. */
	private void hall() {
		for (int x = 0; x < Maps.SIZE; x++)
			for (int z = 0; z < Maps.SIZE; z++) {
				boolean border = x == 0 || z == 0 || x == 63 || z == 63;
				boolean pattern = (x + z) % 4 == 0;
				b.raw(x, -1, z, b.s(border ? Blocks.QUARTZ_PILLAR : pattern ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE));
				for (int dy = -Maps.DEPTH; dy < -1; dy++) b.raw(x, dy, z, b.s(Blocks.STONE));
			}
		// walls: quartz with pillars and tall windows
		for (int i = 0; i < Maps.SIZE; i++) {
			for (int dy = 0; dy <= 15; dy++) {
				for (int[] p : new int[][] {{i, 0}, {i, 63}, {0, i}, {63, i}}) {
					boolean pillar = i % 8 == 0 || i == 63;
					boolean window = !pillar && dy >= 3 && dy <= 11 && (i % 8 == 3 || i % 8 == 4 || i % 8 == 5);
					BlockState s = pillar ? b.s(Blocks.QUARTZ_PILLAR) : window ? b.s(Blocks.GLASS_PANE) : dy == 0 || dy == 15 ? b.s(Blocks.SMOOTH_QUARTZ) : b.s(Blocks.QUARTZ_BLOCK);
					b.set(p[0], dy, p[1], s);
				}
			}
		}
		// glass roof with dark prismarine beams and sea lanterns
		for (int x = 0; x < Maps.SIZE; x++)
			for (int z = 0; z < Maps.SIZE; z++) {
				boolean beam = x % 8 == 0 || z % 8 == 0;
				boolean lamp = x % 8 == 0 && z % 8 == 0;
				b.set(x, 16, z, lamp ? Blocks.SEA_LANTERN : beam ? Blocks.DARK_PRISMARINE : Blocks.GLASS);
			}
		// benches and planters along the walkway
		for (int i = 10; i <= 54; i += 11) {
			b.set(i, 0, 2, b.stairs(Blocks.QUARTZ_STAIRS, Direction.NORTH, false));
			b.set(i + 1, 0, 2, b.stairs(Blocks.QUARTZ_STAIRS, Direction.NORTH, false));
			b.set(i, 0, 61, b.stairs(Blocks.QUARTZ_STAIRS, Direction.SOUTH, false));
			b.set(i + 1, 0, 61, b.stairs(Blocks.QUARTZ_STAIRS, Direction.SOUTH, false));
			planter(i + 4, 2);
			planter(i + 4, 61);
		}
		for (int i = 10; i <= 54; i += 11) {
			if (Math.abs(i - 31) < 4) continue;
			b.set(2, 0, i, b.stairs(Blocks.QUARTZ_STAIRS, Direction.WEST, false));
			b.set(61, 0, i, b.stairs(Blocks.QUARTZ_STAIRS, Direction.EAST, false));
			planter(2, i + 4);
			planter(61, i + 4);
		}
	}

	private void planter(int x, int z) {
		b.set(x, 0, z, Blocks.MOSS_BLOCK);
		b.set(x, 1, z, b.random.nextBoolean() ? Blocks.AZALEA : Blocks.FLOWERING_AZALEA);
	}

	/** Glass walls between pillars of dark prismarine, solid base below the floor. */
	private void tankShell() {
		for (int x = T1 - 1; x <= T2 + 1; x++)
			for (int z = T1 - 1; z <= T2 + 1; z++) {
				boolean wall = x == T1 - 1 || x == T2 + 1 || z == T1 - 1 || z == T2 + 1;
				if (!wall) continue;
				boolean pillar = (x == T1 - 1 || x == T2 + 1) && (z - T1) % 6 == 0 || (z == T1 - 1 || z == T2 + 1) && (x - T1) % 6 == 0;
				for (int dy = BOTTOM - 1; dy <= TOP + 1; dy++) {
					Block block = dy < 0 ? Blocks.PRISMARINE_BRICKS : dy == TOP + 1 || pillar ? Blocks.DARK_PRISMARINE : Blocks.GLASS;
					b.set(x, dy, z, block);
				}
			}
		for (int x = T1; x <= T2; x++)
			for (int z = T1; z <= T2; z++) b.set(x, BOTTOM - 1, z, Blocks.PRISMARINE_BRICKS);
		// sea lanterns along the top rim
		for (int x = T1; x <= T2; x += 6) {
			b.set(x, TOP + 1, T1 - 1, Blocks.SEA_LANTERN);
			b.set(x, TOP + 1, T2 + 1, Blocks.SEA_LANTERN);
		}
	}

	/** A walkable glass tube straight through the tank. */
	private void tunnel() {
		for (int x = T1 - 1; x <= T2 + 1; x++) {
			for (int z = TUN_Z1 - 1; z <= TUN_Z2 + 1; z++) {
				boolean side = z == TUN_Z1 - 1 || z == TUN_Z2 + 1;
				// floor and the sand under it
				for (int dy = BOTTOM; dy <= -1; dy++) b.set(x, dy, z, dy == -1 ? (side ? Blocks.DARK_PRISMARINE : (x % 4 == 0 ? Blocks.SEA_LANTERN : Blocks.SMOOTH_QUARTZ)) : Blocks.SAND);
				for (int dy = 0; dy <= 3; dy++) {
					if (side || dy == 3) b.set(x, dy, z, x % 6 == 0 && (dy == 3 || dy == 0) ? Blocks.DARK_PRISMARINE : Blocks.GLASS);
					else b.set(x, dy, z, Blocks.AIR);
				}
			}
		}
		// keep the sand dunes from covering the tunnel sides
		for (int x = T1; x <= T2; x++) {
			for (int z : new int[] {TUN_Z1 - 2, TUN_Z2 + 2}) b.h[x][z] = Math.min(b.h[x][z], -2);
			for (int z = TUN_Z1 - 1; z <= TUN_Z2 + 1; z++) b.h[x][z] = -1;
		}
	}

	private void reef(int x1, int z1, int x2, int z2, Block block, Block coral, Block fan) {
		for (int i = 0; i < 16; i++) {
			int cx = x1 + b.random.nextInt(x2 - x1 + 1), cz = z1 + b.random.nextInt(z2 - z1 + 1);
			int r = 1 + b.random.nextInt(2);
			int height = 1 + b.random.nextInt(4);
			for (int ox = -r; ox <= r; ox++)
				for (int oz = -r; oz <= r; oz++) {
					int x = cx + ox, z = cz + oz;
					if (x < T1 || z < T1 || x > T2 || z > T2 || tunnel(x, z) || ox * ox + oz * oz > r * r + 1) continue;
					int g = b.h[x][z];
					int hh = Math.max(1, height - Math.abs(ox) - Math.abs(oz));
					for (int dy = 1; dy <= hh; dy++) b.set(x, g + dy, z, block);
					b.h[x][z] = g + hh;
					int roll = b.random.nextInt(4);
					if (roll < 2) b.set(x, g + hh + 1, z, wet(coral));
					else if (roll == 2) b.set(x, g + hh + 1, z, wet(fan));
				}
		}
	}

	private BlockState wet(Block b2) {
		return b.s(b2).setValue(BlockStateProperties.WATERLOGGED, true);
	}

	private void kelpForest(int x1, int z1, int x2, int z2) {
		for (int x = x1; x <= x2; x++)
			for (int z = z1; z <= z2; z++) {
				if (tunnel(x, z) || b.random.nextInt(3) != 0) continue;
				int g = b.h[x][z];
				int hgt = 5 + b.random.nextInt(TOP - g - 5);
				for (int dy = 1; dy < hgt; dy++) b.set(x, g + dy, z, Blocks.KELP_PLANT);
				b.set(x, g + hgt, z, Blocks.KELP);
			}
	}

	/** Natural stone arch to swim through. */
	private void arch(int cx, int cz) {
		for (int i = -5; i <= 5; i++) {
			int x = cx + i;
			int top = (int) Math.round(7 - i * i * 0.22);
			for (int z = cz - 1; z <= cz + 1; z++) {
				if (tunnel(x, z)) continue;
				int g = b.h[x][z];
				if (Math.abs(i) >= 4) for (int dy = g + 1; dy <= g + top; dy++) b.set(x, dy, z, b.stoneMix());
				else {
					b.set(x, g + top, z, b.stoneMix());
					b.set(x, g + top - 1, z, b.random.nextBoolean() ? b.stoneMix() : b.s(Blocks.MOSSY_COBBLESTONE));
				}
			}
		}
	}

	/** A small sunken ship, half buried in the sand. */
	private void shipwreck(int x1, int z1) {
		int g = b.h[x1 + 4][z1 + 2];
		for (int i = 0; i <= 9; i++) {
			int width = i < 2 ? 1 : i > 7 ? 1 : 2;
			for (int w = -width; w <= width; w++) {
				int x = x1 + i, z = z1 + 2 + w;
				boolean side = Math.abs(w) == width;
				b.set(x, g, z, Blocks.SPRUCE_PLANKS);
				if (side) {
					b.set(x, g + 1, z, Blocks.SPRUCE_PLANKS);
					if (b.random.nextInt(3) > 0) b.set(x, g + 2, z, b.s(Blocks.SPRUCE_SLAB));
				}
			}
		}
		for (int dy = 1; dy <= 6; dy++) b.set(x1 + 4, g + dy, z1 + 2, b.log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
		b.set(x1 + 3, g + 5, z1 + 2, b.log(Blocks.SPRUCE_LOG, Direction.Axis.X));
		b.set(x1 + 5, g + 5, z1 + 2, b.log(Blocks.SPRUCE_LOG, Direction.Axis.X));
		b.set(x1 + 6, g + 1, z1 + 2, b.s(Blocks.CHEST).setValue(BlockStateProperties.WATERLOGGED, true));
		b.set(x1 + 2, g + 1, z1 + 2, b.s(Blocks.BARREL));
	}

	private void seagrass() {
		for (int i = 0; i < 500; i++) {
			int x = T1 + b.random.nextInt(T2 - T1 + 1), z = T1 + b.random.nextInt(T2 - T1 + 1);
			if (tunnel(x, z)) continue;
			int g = b.h[x][z] + 1;
			if (!b.get(x, g, z).is(Blocks.WATER) || !b.get(x, g - 1, z).isSolid()) continue;
			if (b.random.nextInt(4) == 0 && b.get(x, g + 1, z).is(Blocks.WATER)) {
				b.set(x, g, z, b.s(Blocks.TALL_SEAGRASS).setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
				b.set(x, g + 1, z, b.s(Blocks.TALL_SEAGRASS).setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
			} else {
				b.set(x, g, z, Blocks.SEAGRASS);
			}
		}
	}

	/** Sea pickles: soft green lights on the sea floor. */
	private void pickles() {
		for (int i = 0; i < 90; i++) {
			int x = T1 + b.random.nextInt(T2 - T1 + 1), z = T1 + b.random.nextInt(T2 - T1 + 1);
			if (tunnel(x, z)) continue;
			int g = b.h[x][z] + 1;
			if (!b.get(x, g, z).is(Blocks.WATER) || !b.get(x, g - 1, z).isSolid()) continue;
			b.set(x, g, z, wet(Blocks.SEA_PICKLE).setValue(BlockStateProperties.PICKLES, 2 + b.random.nextInt(3)));
		}
	}
}
