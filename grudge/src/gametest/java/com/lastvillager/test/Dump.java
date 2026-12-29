package com.lastvillager.test;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Writes out a square of the land the game makes, for tools/gen_land.py.
 *
 *   GRUDGE_DUMP="x,z,size,file" GRUDGE_SEED=4242 xvfb-run -a ./gradlew :grudge:runClientGameTest -Pgrudge
 */
public class Dump implements FabricClientGameTest {
	private static final int LOW = 40;
	private static final int HIGH = 110;

	@Override
	public void runTest(ClientGameTestContext context) {
		String asked = System.getenv("GRUDGE_DUMP");
		if (asked == null) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> {
			s.setSeed(System.getenv("GRUDGE_SEED"));
			s.setAllowCommands(true);
		}).create()) {
			String[] part = asked.split(",");
			world.getServer().runOnServer(server -> square(server.overworld(), Integer.parseInt(part[0]), Integer.parseInt(part[1]), Integer.parseInt(part[2]), Path.of(part[3])));
		}
	}

	private static void square(ServerLevel level, int x, int z, int size, Path file) {
		long began = System.currentTimeMillis();
		Map<BlockState, Integer> states = new HashMap<>();
		List<String> names = new ArrayList<>();
		short[] cells = new short[HIGH * size * size];
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int cx = 0; cx < size; cx += 16) {
			for (int cz = 0; cz < size; cz += 16) {
				for (int i = 0; i < 16; i++) {
					for (int k = 0; k < 16; k++) {
						for (int y = 0; y < HIGH; y++) {
							BlockState state = level.getBlockState(at.set(x + cx + i, LOW + y, z + cz + k));
							cells[(y * size + cz + k) * size + cx + i] = (short) (int) states.computeIfAbsent(state, found -> {
								names.add(BlockStateParser.serialize(found));
								return names.size() - 1;
							});
						}
					}
				}
			}
		}
		try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(file)), 1 << 20))) {
			for (int head : new int[] {HIGH, size, size, LOW, z, x, names.size()}) {
				out.writeInt(head);
			}
			for (String name : names) {
				out.writeUTF(name);
			}
			for (short cell : cells) {
				out.writeShort(cell);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		System.out.println("[dump] " + file + " " + names.size() + " kinds in " + (System.currentTimeMillis() - began) / 1000 + " s");
	}
}
