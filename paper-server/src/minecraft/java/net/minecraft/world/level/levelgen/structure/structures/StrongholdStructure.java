package net.minecraft.world.level.levelgen.structure.structures;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.Structure.StructureSettings;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.structures.StrongholdPieces.StartPiece;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class StrongholdStructure extends Structure {
    public static final MapCodec<StrongholdStructure> CODEC = simpleCodec(StrongholdStructure::new);

    public StrongholdStructure(StructureSettings settings) {
        super(settings);
    }

    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return Optional.of(new GenerationStub(context.chunkPos().getWorldPosition(), structurePiecesBuilder -> generatePieces(structurePiecesBuilder, context)));
    }

    private static void generatePieces(StructurePiecesBuilder builder, GenerationContext context) {
        int i = 0;

        StartPiece startPiece;
        do {
            builder.clear();
            context.random().setLargeFeatureSeed(context.seed() + i++, context.chunkPos().x, context.chunkPos().z);
            StrongholdPieces.resetPieces();
            startPiece = new StartPiece(context.random(), context.chunkPos().getBlockX(2), context.chunkPos().getBlockZ(2));
            builder.addPiece(startPiece);
            startPiece.addChildren(startPiece, builder, context.random());
            List<StructurePiece> list = startPiece.pendingChildren;

            while (!list.isEmpty()) {
                int randomInt = context.random().nextInt(list.size());
                StructurePiece structurePiece = list.remove(randomInt);
                structurePiece.addChildren(startPiece, builder, context.random());
            }

            int maxY = UlyxConfig.getBehaviorStructuresStrongholdMaxYLevel() == 321
                ? context.chunkGenerator().getSeaLevel()
                : UlyxConfig.getBehaviorStructuresStrongholdMaxYLevel();
            int minY = UlyxConfig.getBehaviorStructuresStrongholdMinYLevel() == -65
                ? context.chunkGenerator().getMinY()
                : UlyxConfig.getBehaviorStructuresStrongholdMinYLevel();
            builder.moveBelowSeaLevel(maxY, minY, context.random(), 10);
        } while (builder.isEmpty() || startPiece.portalRoomPiece == null);
    }

    public StructureType<?> type() {
        return StructureType.STRONGHOLD;
    }
}
