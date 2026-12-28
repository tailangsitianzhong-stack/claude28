package com.fastest.test;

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
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Writes out a strip of the land the game makes, turned so that the line to race along runs towards +x, for tools/gen_stage.py.
 *
 *   RACE_DUMP="x,z,dx,dz,file;..." RACE_SEED=2026 xvfb-run -a ./gradlew :race:runClientGameTest -Prace
 */
public class Dump implements FabricClientGameTest {
	/** Along the line, across it (the camera is on the +z side, so most of it is behind the line), and up. */
	static final int FROM = -96;
	static final int LONG = 2112;
	static final int LEFT = -160;
	static final int WIDE = 240;
	static final int LOW = 40;
	static final int HIGH = 180;

	@Override
	public void runTest(ClientGameTestContext context) {
		String asked = System.getenv("RACE_DUMP");
		if (asked == null) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> {
			s.setSeed(System.getenv("RACE_SEED"));
			s.setAllowCommands(true);
		}).create()) {
			for (String one : asked.split(";")) {
				String[] part = one.split(",");
				int x = Integer.parseInt(part[0]);
				int z = Integer.parseInt(part[1]);
				int dx = Integer.parseInt(part[2]);
				int dz = Integer.parseInt(part[3]);
				world.getServer().runOnServer(server -> strip(server.overworld(), x, z, dx, dz, Path.of(part[4])));
			}
		}
	}

	private static void strip(ServerLevel level, int x, int z, int dx, int dz, Path file) {
		long began = System.currentTimeMillis();
		// what points along the line becomes +x, and what is to its right +z
		Rotation turns = dx == 1 ? Rotation.NONE : dz == 1 ? Rotation.COUNTERCLOCKWISE_90 : dx == -1 ? Rotation.CLOCKWISE_180 : Rotation.CLOCKWISE_90;
		Map<BlockState, Integer> states = new HashMap<>();
		List<String> names = new ArrayList<>();
		short[] cells = new short[HIGH * WIDE * LONG];
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int s = 0; s < LONG; s++) {
			for (int t = 0; t < WIDE; t++) {
				int along = FROM + s;
				int across = LEFT + t;
				int wx = x + dx * along - dz * across;
				int wz = z + dz * along + dx * across;
				for (int y = 0; y < HIGH; y++) {
					BlockState state = level.getBlockState(at.set(wx, LOW + y, wz)).rotate(turns);
					int index = states.computeIfAbsent(state, found -> {
						names.add(BlockStateParser.serialize(found));
						return names.size() - 1;
					});
					cells[(y * WIDE + t) * LONG + s] = (short) index;
				}
			}
		}
		try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(file)), 1 << 20))) {
			out.writeInt(HIGH);
			out.writeInt(WIDE);
			out.writeInt(LONG);
			out.writeInt(names.size());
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
