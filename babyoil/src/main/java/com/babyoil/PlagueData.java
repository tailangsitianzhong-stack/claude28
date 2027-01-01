package com.babyoil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** How far it has come, for the whole world. */
public final class PlagueData extends SavedData {
	private static final Codec<PlagueData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("natural", true).forGetter(d -> d.natural),
			Codec.BOOL.optionalFieldOf("on", false).forGetter(d -> d.on),
			Codec.BOOL.optionalFieldOf("over", false).forGetter(d -> d.over),
			Codec.BOOL.optionalFieldOf("boss", false).forGetter(d -> d.boss),
			Codec.INT.optionalFieldOf("stage", 0).forGetter(d -> d.stage),
			Codec.INT.optionalFieldOf("cured", 0).forGetter(d -> d.cured),
			Codec.DOUBLE.optionalFieldOf("speed", 1.0).forGetter(d -> d.speed)
	).apply(i, PlagueData::new));
	private static final SavedDataType<PlagueData> TYPE = new SavedDataType<>(BabyOil.id("plague"), PlagueData::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	/** Whether it may begin by itself. */
	boolean natural;
	boolean on;
	/** The golem is dead: it does not come back by itself. */
	boolean over;
	/** The golem is here. */
	boolean boss;
	/** 1: somebody has turned; 2: the village; 3: rain, rivers and, when enough are cured, the golem. */
	int stage;
	int cured;
	double speed;

	// not kept
	/** All of them look at whoever is near. */
	long staresUntil, staresNext;
	long rains;
	int bossComes = -1;
	@Nullable Wave wave;
	/** At the very end it is the one who won. */
	java.util.@Nullable UUID last;
	int lastIn;

	PlagueData() {
		this(true, false, false, false, 0, 0, 1);
	}

	private PlagueData(boolean natural, boolean on, boolean over, boolean boss, int stage, int cured, double speed) {
		this.natural = natural;
		this.on = on;
		this.over = over;
		this.boss = boss;
		this.stage = stage;
		this.cured = cured;
		this.speed = speed;
	}

	static PlagueData of(ServerLevel level) {
		return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
	}
}
