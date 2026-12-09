package de.specs.morph;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import de.specs.morph.Maps.Builder;

/** Hilly mixed forest: a winding stream with a wooden bridge, a pond, boulders, fallen logs, an old ruin and lots of undergrowth. */
final class ForestMap {
	private final Builder b;

	ForestMap(Builder b) {
		this.b = b;
	}

	private double streamX(int z) {
		return 30 + 9 * Math.sin(z / 9.0) + 3 * Math.sin(z / 4.0 + 1.3);
	}

	List<BlockPos> build() {
		b.hills(0, 10, 18);
		// stream valley: carve a channel and soften the banks
		for (int z = 0; z < Maps.SIZE; z++) {
			double cx = streamX(z);
			for (int x = 0; x < Maps.SIZE; x++) {
				double d = Math.abs(x - cx);
				if (d <= 1.6) b.h[x][z] = -2;
				else if (d <= 6) b.h[x][z] = Math.min(b.h[x][z], (int) Math.round(-1 + (d - 1.6) * 0.9));
			}
		}
		// pond in a bend
		for (int x = 40; x <= 50; x++)
			for (int z = 40; z <= 49; z++) {
				double dx = (x - 45) / 5.0, dz = (z - 44.5) / 4.5;
				double d = dx * dx + dz * dz;
				if (d < 1) b.h[x][z] = Math.min(b.h[x][z], -2);
				else if (d < 1.8) b.h[x][z] = Math.min(b.h[x][z], 0);
			}
		b.pad(10, 10, 16, 16, 5, 3); // ruin
		b.paintTerrain((x, z) -> {
			int r = b.random.nextInt(14);
			return b.s(r == 0 ? Blocks.PODZOL : r == 1 ? Blocks.COARSE_DIRT : r == 2 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
		});
		// water + gravel bed in the channel and pond
		for (int x = 0; x < Maps.SIZE; x++)
			for (int z = 0; z < Maps.SIZE; z++) {
				if (b.h[x][z] == -2) {
					b.set(x, -2, z, Blocks.GRAVEL);
					b.set(x, -1, z, Blocks.WATER);
					if (b.random.nextInt(10) == 0) b.set(x, -2, z, Blocks.SAND);
				}
			}
		// make sure the banks hold the water
		for (int x = 0; x < Maps.SIZE; x++)
			for (int z = 0; z < Maps.SIZE; z++) {
				if (b.h[x][z] != -2) continue;
				for (Direction d : Direction.Plane.HORIZONTAL) {
					int nx = x + d.getStepX(), nz = z + d.getStepZ();
					if (nx < 0 || nz < 0 || nx >= Maps.SIZE || nz >= Maps.SIZE) continue;
					if (b.h[nx][nz] < -1) continue;
					if (b.air(nx, -1, nz)) b.set(nx, -1, nz, Blocks.DIRT);
				}
			}
		for (int i = 0; i < 18; i++) {
			int x = 40 + b.random.nextInt(11), z = 40 + b.random.nextInt(10);
			if (b.get(x, -1, z).is(Blocks.WATER) && b.air(x, 0, z)) b.set(x, 0, z, Blocks.LILY_PAD);
		}

		// wooden bridge over the stream
		int bz = 32;
		int bx = (int) Math.round(streamX(bz));
		for (int x = bx - 4; x <= bx + 4; x++) {
			int dy = Math.max(1, b.ground(x, bz));
			b.set(x, dy - 1, bz, Blocks.SPRUCE_PLANKS);
			b.set(x, dy - 1, bz + 1, Blocks.SPRUCE_PLANKS);
			b.set(x, dy, bz - 1, Blocks.SPRUCE_FENCE);
			b.set(x, dy, bz + 2, Blocks.SPRUCE_FENCE);
		}
		b.set(bx - 4, b.ground(bx - 4, bz - 1) + 1, bz - 1, Blocks.LANTERN);
		b.set(bx + 4, b.ground(bx + 4, bz + 2) + 1, bz + 2, Blocks.LANTERN);

		ruin(10, 10);

		// boulders on the hills
		for (int i = 0; i < 9; i++) {
			int x = 3 + b.random.nextInt(58), z = 3 + b.random.nextInt(58);
			if (Math.abs(x - streamX(z)) < 6) continue;
			b.boulder(x, z, 1 + b.random.nextInt(2));
		}
		// trees: spruce on high ground, oak and birch lower
		int placed = 0;
		for (int tries = 0; tries < 400 && placed < 48; tries++) {
			int x = 2 + b.random.nextInt(60), z = 2 + b.random.nextInt(60);
			if (Math.abs(x - streamX(z)) < 4 || (x >= 38 && x <= 52 && z >= 38 && z <= 51) || (x >= 7 && x <= 19 && z >= 7 && z <= 19)) continue;
			if (Math.abs(x - 32) < 3 && Math.abs(z - 32) < 3) continue;
			if (!b.get(x, b.ground(x, z) - 1, z).isSolid() || !b.air(x, b.ground(x, z), z)) continue;
			int g = b.h[x][z];
			if (g >= 7) b.spruce(x, z, 8 + b.random.nextInt(4));
			else if (b.random.nextInt(3) == 0) b.birch(x, z, 5 + b.random.nextInt(3));
			else b.oak(x, z, 4 + b.random.nextInt(3));
			placed++;
		}
		for (int i = 0; i < 6; i++) {
			int x = 2 + b.random.nextInt(54), z = 2 + b.random.nextInt(58);
			if (Math.abs(x - streamX(z)) < 5) continue;
			b.fallenLog(x, z, 4 + b.random.nextInt(3), b.random.nextBoolean() ? Direction.Axis.X : Direction.Axis.Z);
		}
		for (int i = 0; i < 45; i++) b.bush(b.random.nextInt(64), b.random.nextInt(64));
		for (int i = 0; i < 25; i++) {
			int x = b.random.nextInt(64), z = b.random.nextInt(64);
			int g = b.ground(x, z);
			if (b.air(x, g, z) && b.get(x, g - 1, z).is(Blocks.GRASS_BLOCK)) {
				b.set(x, g, z, b.s(Blocks.SWEET_BERRY_BUSH).setValue(BlockStateProperties.AGE_3, 3));
			}
		}
		for (int i = 0; i < 40; i++) {
			int x = b.random.nextInt(64), z = b.random.nextInt(64);
			int g = b.ground(x, z);
			if (b.air(x, g, z) && b.get(x, g - 1, z).isSolid()) b.set(x, g, z, b.random.nextBoolean() ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM);
		}
		b.plants(1200, 0, 0, 63, 63, 0.08);

		b.spawn(EntityTypes.FOX, 8, 2, 2, 61, 61);
		b.spawn(EntityTypes.SHEEP, 6, 2, 2, 61, 61);
		b.spawn(EntityTypes.PIG, 5, 2, 2, 61, 61);
		b.spawn(EntityTypes.COW, 4, 2, 2, 61, 61);
		b.spawn(EntityTypes.FROG, 5, 38, 38, 52, 51);
		int bridgeY = Math.max(1, b.ground(bx, bz));
		return List.of(b.at(bx - 1, bridgeY, bz), b.at(bx + 1, bridgeY, bz + 1), b.at(bx, bridgeY, bz), b.at(bx, bridgeY, bz + 1));
	}

	/** Remains of an old stone hut: broken mossy walls, a campfire and a chest. */
	private void ruin(int x1, int z1) {
		int g = b.ground(x1 + 3, z1 + 3);
		for (int x = x1; x <= x1 + 6; x++)
			for (int z = z1; z <= z1 + 6; z++) {
				boolean edge = x == x1 || x == x1 + 6 || z == z1 || z == z1 + 6;
				if (!edge) {
					if (b.random.nextInt(3) == 0) b.set(x, g - 1, z, b.brickMix());
					continue;
				}
				int hgt = 1 + b.random.nextInt(4);
				if ((x == x1 + 3 && z == z1 + 6)) continue; // doorway
				for (int dy = 0; dy < hgt; dy++) b.set(x, g + dy, z, b.random.nextInt(3) == 0 ? b.stoneMix() : b.brickMix());
				if (b.random.nextInt(3) == 0) b.set(x, g + hgt, z, Blocks.MOSS_CARPET);
			}
		b.set(x1 + 3, g, z1 + 3, Blocks.CAMPFIRE);
		b.set(x1 + 1, g, z1 + 1, Blocks.CHEST);
		b.set(x1 + 5, g, z1 + 1, Blocks.BARREL);
		b.set(x1 + 2, g, z1 + 4, b.slab(Blocks.SPRUCE_SLAB, false));
	}
}
