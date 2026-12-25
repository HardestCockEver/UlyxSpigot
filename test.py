from pathlib import Path
import os
import subprocess
import tempfile

os.chdir(Path(__file__).resolve().parent)
classpath = os.pathsep.join(["work/source.jar", "work/new-api.jar", "tools-sv/annotations.jar", "tools-sv/checker.jar", "tools-sv/bstats-base.jar", *map(str, Path("smoke/libraries").rglob("*.jar"))])
tests = [
    "PacketRegression",
    "net.minecraft.network.protocol.game.ChunkRegression",
    "org.ulyxspigot.ulyxspigot.network.FilterRegression",
    "PerformanceConfigRegression",
    "org.ulyxspigot.ulyxspigot.AdaptiveRegression",
    "PaletteTest",
    "org.ulyxspigot.ulyxspigot.async.Regression",
    "net.minecraft.server.level.WorldTickRegression",
    "net.minecraft.world.inventory.InventoryRegression",
    "net.minecraft.world.level.block.entity.HopperRegression",
    "MetricsRegression",
    "net.minecraft.network.protocol.game.ChunkWireRegression",
    "MovementDefaultsRegression",
    "io.papermc.paper.antixray.AntiXrayEquivalenceRegression",
    "AntiXrayConfigRegression",
    "net.minecraft.network.protocol.game.BlockEntityShieldRegression",
    "org.ulyxspigot.ulyxspigot.antixray.LineOfSightHiderRegression",
    "MiningPatternRegression",
    "net.minecraft.world.level.block.entity.FurnaceRegression",
    "RuntimeBugFixesRegression",
    "ConfigUsageAudit",
]
with tempfile.TemporaryDirectory() as tmp:
    files = ["tools-sv/" + name.split(".")[-1] + ".java" for name in tests]
    subprocess.run(["javac", "-proc:none", "--add-modules", "jdk.incubator.vector", "-nowarn", "-cp", classpath, "-d", tmp, *files], check=True)
    for name in tests:
        cp = os.pathsep.join(str(Path(entry).resolve()) for entry in classpath.split(os.pathsep))
        subprocess.run(["java", "-XX:+UseSerialGC", "-Xmx460m", "-Dulyxspigot.metrics.test=true", "--add-modules", "jdk.incubator.vector", "-cp", tmp + os.pathsep + cp, name], cwd=tmp, check=True, timeout=120)
