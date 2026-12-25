# Anti-Xray Runtime TCP Wire Probe (`tools-sv/antixray_probe/`)

Modular localhost runtime verification harness for UlyxSpigot Anti-Xray (`S21`..`S25`).

## How it works

1. `run_probe.py` creates a fresh `tempfile.TemporaryDirectory`, copies the built `UlyxSpigot-0.1.0.jar`, writes `eula=true` and `config/paper-world-defaults.yml` (`anticheat.anti-xray.enabled: true`) **only** inside that temporary folder, and starts a real server bound to `127.0.0.1:0`.
2. `AntiXrayProbePlugin` prepares all registered `ProbeScenario` fixtures before any player joins and emits `ANTI_XRAY_PROBE_READY`.
3. `LocalBotClient` connects over TCP `127.0.0.1:<port>`, completes Minecraft `1.21.11` Handshake → Login → Configuration → Play, decodes live `ClientboundLevelChunkWithLightPacket` and `ClientboundBlockUpdatePacket` / `ClientboundSectionBlocksUpdatePacket` frames, and runs all `ClientScenarioVerifier` assertions.
4. On completion, the temporary directory (world, `eula.txt`, logs, configs) is removed automatically.

## Extending for S22 / S23 / S24 / S25

- **Server setup / triggers**: implement `ProbeScenario` (either in `tools-sv/antixray_probe/` or `tools-sv/antixray_probe/scenarios/*.java`) and register it in `AntiXrayProbePlugin.onEnable()`.
- **Client wire assertions**: implement `ClientScenarioVerifier` and add it to `verifiers` in `LocalBotClient.main(...)`. Use `onChunkPacket(...)`, `onBlockUpdate(...)`, and `onPlayPacket(...)` (e.g., `ClientboundBlockEntityDataPacket` for S22 BlockEntity Shield or raytrace-culled block updates for S23).
