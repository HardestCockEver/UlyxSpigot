package org.ulyxspigot.ulyxspigot.network;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SpellParticleOption;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public final class FilterRegression {
    private static final BlockPos POSITION = new BlockPos(15, 64, -17);

    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // Exercise the configured packet filters without writing a server configuration.
        withFlag("loaded", () -> {
            for (boolean fast : new boolean[]{false, true}) {
                withFlag("fastPacketFilters", fast, () -> {
                    testSounds();
                    testSpawnerParticles();
                    testParticlePackets();
                    testMixedLevelEvents();
                });
            }
        });
        new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8)
            .println("PASS: sound and particle packets, both filter modes, spawn boundaries, and mixed bundles");
    }

    private static void testSounds() {
        checkSounds("soundsDisableFootStepSounds",
            List.of(Holder.direct(SoundEvents.STONE_STEP), Holder.direct(SoundEvents.CAMEL_STEP_SAND),
                Holder.direct(SoundEvents.SKELETON_HORSE_STEP_WATER)),
            List.of(Holder.direct(SoundEvents.STONE_BREAK), directSound("minecraft:entity.test.misstep"),
                directSound("example:block.stone.step"), SoundEvents.SHIELD_BLOCK));
        checkSounds("soundsDisableShieldSounds",
            List.of(SoundEvents.SHIELD_BLOCK, Holder.direct(SoundEvent.createFixedRangeEvent(SoundEvents.SHIELD_BREAK.value().location(), 8.0F))),
            List.of(Holder.direct(SoundEvents.STONE_STEP), directSound("example:item.shield.block")));
        checkSounds("soundsDisablePiglinAngerSound",
            List.of(Holder.direct(SoundEvents.PIGLIN_ANGRY), Holder.direct(SoundEvents.ZOMBIFIED_PIGLIN_ANGRY)),
            List.of(Holder.direct(SoundEvents.PIGLIN_AMBIENT), Holder.direct(SoundEvents.ZOMBIFIED_PIGLIN_AMBIENT)));
        checkSounds("soundsDisableNewCombatSounds",
            List.of(Holder.direct(SoundEvents.PLAYER_ATTACK_CRIT), Holder.direct(SoundEvents.PLAYER_ATTACK_SWEEP),
                Holder.direct(SoundEvents.MACE_SMASH_GROUND_HEAVY)), List.of(SoundEvents.SHIELD_BLOCK));
        checkSounds("soundsDisablePistonSounds",
            List.of(Holder.direct(SoundEvents.PISTON_EXTEND), Holder.direct(SoundEvents.PISTON_CONTRACT)),
            List.of(Holder.direct(SoundEvents.STONE_STEP)));
        withFlag("soundsDisableShieldSounds", () -> {
            var shield = new ClientboundSoundPacket(SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0, 0, 0, 1.0F, 1.0F, 0L);
            var keep = particles(ParticleTypes.HEART);
            var bundle = new ClientboundBundlePacket(List.of(shield, keep));
            if (!(UlyxPacketFilters.filter(bundle, null) instanceof ClientboundBundlePacket filtered)
                || !List.of(keep).equals(filtered.subPackets())) {
                throw new AssertionError("Shield sound escaped filtering inside a bundle");
            }
        });
    }

    private static void checkSounds(String flag, List<Holder<SoundEvent>> matching, List<Holder<SoundEvent>> unrelated) {
        List<Packet<?>> affected = soundPackets(matching);
        for (Packet<?> packet : affected) {
            assertBlocked(flag + " off", packet, null, false);
        }
        withFlag(flag, () -> {
            for (Packet<?> packet : affected) {
                assertBlocked(flag + " on", packet, null, true);
            }
            for (Packet<?> packet : soundPackets(unrelated)) {
                assertBlocked(flag + " unrelated sound", packet, null, false);
            }
        });
    }

    private static List<Packet<?>> soundPackets(List<Holder<SoundEvent>> sounds) {
        List<Packet<?>> packets = new ArrayList<>();
        for (Holder<SoundEvent> sound : sounds) {
            packets.add(new ClientboundSoundPacket(sound, SoundSource.BLOCKS, 15, 64, -17, 1.0F, 1.0F, 0L));
            RegistryAccess registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
            var data = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
            try {
                SoundEvent.STREAM_CODEC.encode(data, sound);
                data.writeEnum(SoundSource.NEUTRAL);
                data.writeVarInt(42);
                data.writeFloat(1.0F);
                data.writeFloat(1.0F);
                data.writeLong(0L);
                packets.add(ClientboundSoundEntityPacket.STREAM_CODEC.decode(data));
            } finally {
                data.release();
            }
        }
        return packets;
    }

    private static Holder<SoundEvent> directSound(String id) {
        return Holder.direct(SoundEvent.createVariableRangeEvent(Identifier.parse(id)));
    }

    private static void testSpawnerParticles() {
        var smoke = particles(ParticleTypes.SMOKE);
        var flame = particles(ParticleTypes.FLAME);
        var burst = levelEvent(LevelEvent.PARTICLES_MOBBLOCK_SPAWN);
        Predicate<BlockPos> adjacentSpawner = POSITION.east()::equals;
        assertBlocked("spawner lookup disabled", smoke, adjacentSpawner, false);
        assertBlocked("spawn burst disabled", burst, null, false);
        withFlag("particlesDisableSpawnerParticles", () -> {
            for (BlockPos location : List.of(POSITION, POSITION.above(), POSITION.below(), POSITION.north(),
                POSITION.south(), POSITION.east(), POSITION.west())) {
                assertBlocked("smoke near spawner " + location, smoke, location::equals, true);
                assertBlocked("flame near spawner " + location, flame, location::equals, true);
            }
            assertBlocked("diagonal spawner", smoke, POSITION.east().north()::equals, false);
            assertBlocked("no loaded spawner", smoke, pos -> false, false);
            assertBlocked("no tick-thread lookup", smoke, null, false);
            assertBlocked("unrelated particle near spawner", particles(ParticleTypes.LARGE_SMOKE), pos -> {
                throw new AssertionError("Unrelated particles must not read blocks");
            }, false);
            assertBlocked("spawn burst without world lookup", burst, null, true);
            assertBlocked("global level event", new ClientboundLevelEventPacket(LevelEvent.PARTICLES_MOBBLOCK_SPAWN, POSITION, 0, true), null, false);
            assertBlocked("unrelated smoke event", levelEvent(LevelEvent.PARTICLES_SHOOT_SMOKE), null, false);

            var keepSound = new ClientboundSoundPacket(SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0, 0, 0, 1.0F, 1.0F, 0L);
            var keepParticle = particles(ParticleTypes.HEART);
            var mixed = new ClientboundBundlePacket(List.of(keepSound, smoke, burst, keepParticle));
            Packet<?> result = UlyxPacketFilters.filter(mixed, adjacentSpawner);
            if (!(result instanceof ClientboundBundlePacket filtered)
                || !List.of(keepSound, keepParticle).equals(filtered.subPackets())
                || !List.of(keepSound, smoke, burst, keepParticle).equals(mixed.subPackets())) {
                throw new AssertionError("Mixed bundle lost unrelated packets, changed order, or mutated the original");
            }
            assertBlocked("fully blocked bundle", new ClientboundBundlePacket(List.of(smoke, burst)), adjacentSpawner, true);
            assertBlocked("unchanged bundle", new ClientboundBundlePacket(List.of(keepSound, keepParticle)), adjacentSpawner, false);
        });
    }

    private static void testParticlePackets() {
        var splash = particles(ParticleTypes.SPLASH);
        var bubble = particles(ParticleTypes.BUBBLE_COLUMN_UP);
        var sweep = particles(ParticleTypes.SWEEP_ATTACK);
        var damage = particles(ParticleTypes.DAMAGE_INDICATOR);
        var crit = animation(ClientboundAnimatePacket.CRITICAL_HIT);
        var death = entityEvent(EntityEvent.POOF);
        assertBlocked("combat particles enabled", crit, null, false);
        assertBlocked("death particles enabled", death, null, false);
        withFlag("particlesDisableWaterSplashParticles", () -> {
            assertBlocked("splash", splash, null, true);
            assertBlocked("splash option leaves bubble columns alone", bubble, null, false);
        });
        withFlag("particlesDisableBubbleColumnParticles", () -> {
            assertBlocked("upward bubble column", bubble, null, true);
            assertBlocked("downward bubble column", particles(ParticleTypes.CURRENT_DOWN), null, true);
            assertBlocked("bubble option leaves generic splashes alone", splash, null, false);
        });
        withFlag("particlesDisableEffectParticles", () -> {
            assertBlocked("entity effect", particles(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, -1)), null, true);
            assertBlocked("instant effect", particles(SpellParticleOption.create(ParticleTypes.INSTANT_EFFECT, -1, 1.0F)), null, true);
            assertBlocked("spell effect", particles(SpellParticleOption.create(ParticleTypes.EFFECT, -1, 1.0F)), null, true);
            assertBlocked("effect option leaves splash particles alone", splash, null, false);
        });
        withFlag("particlesDisableNewCombatParticles", () -> {
            assertBlocked("sweep", sweep, null, true);
            assertBlocked("damage indicator", damage, null, true);
            assertBlocked("critical animation", crit, null, true);
            assertBlocked("magic critical animation", animation(ClientboundAnimatePacket.MAGIC_CRITICAL_HIT), null, true);
            assertBlocked("mace smash event", levelEvent(LevelEvent.PARTICLES_SMASH_ATTACK), null, true);
            assertBlocked("arm swing animation", animation(ClientboundAnimatePacket.SWING_MAIN_HAND), null, false);
        });
        withFlag("combatDisableSweepingEdge", () -> {
            assertBlocked("sweeping edge option suppresses sweep", sweep, null, true);
            assertBlocked("sweeping edge option leaves damage particles alone", damage, null, false);
            assertBlocked("sweeping edge option leaves critical animation alone", crit, null, false);
        });
        withFlag("particlesDisableDeathParticles", () -> {
            assertBlocked("death poof", death, null, true);
            assertBlocked("death event still animates", entityEvent(EntityEvent.DEATH), null, false);
        });
    }

    private static void testMixedLevelEvents() {
        var stone = Blocks.STONE.defaultBlockState();
        int stoneId = Block.getId(stone);
        var random = RandomSource.create(42L);
        if (!(UlyxPacketFilters.levelEventPacket(LevelEvent.PARTICLES_DESTROY_BLOCK, POSITION, stoneId, true, random)
            instanceof ClientboundLevelEventPacket original) || original.getData() != stoneId) {
            throw new AssertionError("Normal block breaks must retain their original level event");
        }
        withFlag("particlesDisableBlockBreakParticles", () -> {
            var blockParticle = new BlockParticleOption(ParticleTypes.BLOCK, stone);
            if (!UlyxPacketFilters.shouldBlockParticle(blockParticle, true) || UlyxPacketFilters.shouldBlockParticle(blockParticle, false)) {
                throw new AssertionError("Block-particle suppression must respect the player source");
            }
            Packet<?> replacement = UlyxPacketFilters.levelEventPacket(LevelEvent.PARTICLES_DESTROY_BLOCK, POSITION, stoneId, true, random);
            var sound = assertReplacementSound(replacement, SoundEvents.STONE_BREAK, SoundSource.BLOCKS);
            if (sound.getVolume() != (stone.getSoundType().getVolume() + 1.0F) / 2.0F
                || sound.getPitch() != stone.getSoundType().getPitch() * 0.8F) {
                throw new AssertionError("Replacement block sound volume or pitch changed");
            }
            if (!(UlyxPacketFilters.levelEventPacket(LevelEvent.PARTICLES_DESTROY_BLOCK, POSITION, stoneId, false, random)
                instanceof ClientboundLevelEventPacket)) {
                throw new AssertionError("Non-player block breaks must retain their particles");
            }
        });
        withFlag("particlesDisableEffectParticles", () -> {
            for (int event : new int[]{LevelEvent.PARTICLES_SPELL_POTION_SPLASH, LevelEvent.PARTICLES_INSTANT_POTION_SPLASH}) {
                var sound = assertReplacementSound(UlyxPacketFilters.levelEventPacket(event, POSITION, 0, false, random),
                    SoundEvents.SPLASH_POTION_BREAK, SoundSource.NEUTRAL);
                if (sound.getVolume() != 1.0F || sound.getPitch() < 0.9F || sound.getPitch() > 1.0F) {
                    throw new AssertionError("Replacement potion sound volume or pitch changed");
                }
            }
        });
    }

    private static ClientboundSoundPacket assertReplacementSound(Packet<?> replacement, SoundEvent expected, SoundSource source) {
        if (!(replacement instanceof ClientboundSoundPacket sound) || !sound.getSound().value().location().equals(expected.location())
            || sound.getSource() != source || sound.getX() != POSITION.getX() + 0.5 || sound.getY() != POSITION.getY() + 0.5
            || sound.getZ() != POSITION.getZ() + 0.5) {
            throw new AssertionError("Expected sound-only replacement for " + expected.location() + ", got " + replacement);
        }
        return sound;
    }

    private static ClientboundLevelParticlesPacket particles(ParticleOptions particle) {
        return new ClientboundLevelParticlesPacket(particle, false, false, 15.75, 64.25, -16.25, 0, 0, 0, 0, 1);
    }

    private static ClientboundLevelEventPacket levelEvent(int event) {
        return new ClientboundLevelEventPacket(event, POSITION, 0, false);
    }

    private static ClientboundAnimatePacket animation(int action) {
        var data = new FriendlyByteBuf(Unpooled.buffer());
        try {
            data.writeVarInt(42);
            data.writeByte(action);
            return ClientboundAnimatePacket.STREAM_CODEC.decode(data);
        } finally {
            data.release();
        }
    }

    private static ClientboundEntityEventPacket entityEvent(byte event) {
        var data = new FriendlyByteBuf(Unpooled.buffer());
        try {
            data.writeInt(42);
            data.writeByte(event);
            return ClientboundEntityEventPacket.STREAM_CODEC.decode(data);
        } finally {
            data.release();
        }
    }

    private static void assertBlocked(String description, Packet<?> packet, Predicate<BlockPos> lookup, boolean expected) {
        Packet<?> actual = UlyxPacketFilters.filter(packet, lookup);
        if (actual != (expected ? null : packet)) {
            throw new AssertionError(description + " (fast=" + UlyxConfig.useFastPacketFilters() + ", packet="
                + packet.getClass().getSimpleName() + "): expected " + (expected ? "drop" : "unchanged packet"));
        }
    }

    private static void withFlag(String name, Runnable test) {
        withFlag(name, true, test);
    }

    private static void withFlag(String name, boolean value, Runnable test) {
        boolean original = setFlag(name, value);
        try {
            test.run();
        } finally {
            setFlag(name, original);
        }
    }

    private static boolean setFlag(String name, boolean value) {
        try {
            var field = UlyxConfig.class.getDeclaredField(name);
            field.setAccessible(true);
            boolean original = field.getBoolean(null);
            field.setBoolean(null, value);
            return original;
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError("Could not set test flag " + name, ex);
        }
    }
}
