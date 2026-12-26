#!/usr/bin/env node
import mineflayer from 'mineflayer';
import readline from 'node:readline';
import { Vec3 } from 'vec3';

function parseArgs(argv) {
  const out = {
    host: '127.0.0.1',
    port: 25565,
    bots: 50,
    offset: 0,
    totalBots: 0,
    version: '1.21.11',
    initialDelayMs: 0,
    joinDelayMs: 75,
    joinRetries: 0,
    connectTimeoutMs: 25000,
    spawnTimeoutMs: 120000,
    settleTimeoutMs: 15000,
    viewDistanceChunks: 0,
    floorY: Number.NaN,
    prefix: 'UlyxBot',
  };
  for (let i = 2; i < argv.length; i++) {
    const k = argv[i];
    const v = argv[i + 1];
    if (k === '--host' && v) { out.host = v; i++; }
    else if (k === '--port' && v) { out.port = Number(v); i++; }
    else if (k === '--bots' && v) { out.bots = Number(v); i++; }
    else if (k === '--offset' && v) { out.offset = Number(v); i++; }
    else if (k === '--total-bots' && v) { out.totalBots = Number(v); i++; }
    else if (k === '--version' && v) { out.version = v; i++; }
    else if (k === '--initial-delay-ms' && v) { out.initialDelayMs = Number(v); i++; }
    else if (k === '--join-delay-ms' && v) { out.joinDelayMs = Number(v); i++; }
    else if (k === '--join-retries' && v) { out.joinRetries = Number(v); i++; }
    else if (k === '--connect-timeout-ms' && v) { out.connectTimeoutMs = Number(v); i++; }
    else if (k === '--spawn-timeout-ms' && v) { out.spawnTimeoutMs = Number(v); i++; }
    else if (k === '--settle-timeout-ms' && v) { out.settleTimeoutMs = Number(v); i++; }
    else if (k === '--view-distance' && v) { out.viewDistanceChunks = Number(v); i++; }
    else if (k === '--floor-y' && v) { out.floorY = Number(v); i++; }
    else if (k === '--prefix' && v) { out.prefix = v; i++; }
  }
  if (!out.totalBots || out.totalBots < out.bots) {
    out.totalBots = out.offset + out.bots;
  }
  return out;
}

const cfg = parseArgs(process.argv);

function emitEvent(obj) {
  process.stdout.write(`ULYXSWARM_EVENT ${JSON.stringify(obj)}\n`);
}

let currentMode = 'idle';
let shuttingDown = false;
let joinPhaseComplete = false;

const metrics = {
  requestedBots: cfg.bots,
  spawnedBots: 0,
  activeBots: 0,
  physicsEnabledVerified: 0,
  totalPhysicsTicks: 0,
  totalDistanceBlocks: 0,
  totalChunksLoaded: 0,
  totalChunksUnloaded: 0,
  totalChunkPaletteReads: 0,
  totalForcedMoves: 0,
  buriedDiamondExposedReads: 0,
  buriedStoneHiddenReads: 0,
  buriedBlockEntitiesExposedReads: 0,
  buriedBlockEntitiesShieldedReads: 0,
  lineOfSightBlockUpdatesReceived: 0,
  tortureDigAttempts: 0,
  joinPhaseTimeoutRecoveries: 0,
  preSpawnNetworkDrops: [],
  kicks: [],
  unexpectedDisconnects: [],
  clientErrors: [],
  decodeErrors: [],
};

// Intercept console.error / stderr warnings emitted by protodef or prismarine-chunk
const origConsoleError = console.error.bind(console);
console.error = (...args) => {
  const msg = args.map((a) => (a instanceof Error ? `${a.name}: ${a.message}` : String(a))).join(' ');
  if (/protodef|PartialReadError|prismarine-chunk|palette|chunk|packet/i.test(msg)) {
    if (metrics.decodeErrors.length < 50) {
      metrics.decodeErrors.push(msg.slice(0, 400));
    }
  }
  origConsoleError(...args);
};

process.on('uncaughtException', (err) => {
  const msg = err ? `${err.name}: ${err.message}` : 'unknown uncaughtException';
  if (metrics.decodeErrors.length < 50) {
    metrics.decodeErrors.push(`uncaught: ${msg.slice(0, 400)}`);
  }
  emitEvent({ event: 'fatal_error', message: msg });
});

process.on('unhandledRejection', (reason) => {
  const msg = reason instanceof Error ? `${reason.name}: ${reason.message}` : String(reason);
  if (metrics.decodeErrors.length < 50) {
    metrics.decodeErrors.push(`unhandledRejection: ${msg.slice(0, 400)}`);
  }
});

const bots = [];

function liveBotCounts() {
  let spawned = 0;
  let active = 0;
  let physics = 0;
  for (const e of bots) {
    if (e.spawned) {
      spawned++;
      if (e.bot?.physicsEnabled === true) {
        physics++;
      }
    }
    if (e.online) {
      active++;
    }
  }
  return { spawned, active, physics };
}

// Exact Vanilla Minecraft mouse step at default 100% sensitivity (s=0.5 -> f=0.5 -> f^3*8*0.15 = 0.15 deg/px)
const MOUSE_GCD_RAD = (0.15 * Math.PI) / 180;
const MAX_TURN_PIXELS_PER_TICK = 160; // <= 24 deg/tick local; <= 10.8 deg/tick WAN

function wrapAngleRad(angle) {
  let a = angle;
  while (a <= -Math.PI) a += Math.PI * 2;
  while (a > Math.PI) a -= Math.PI * 2;
  return a;
}

function quantizedLook(bot, desiredYaw, desiredPitch) {
  if (!bot?.entity) return;
  const maxTurnPx = cfg.joinRetries > 0 ? 72 : MAX_TURN_PIXELS_PER_TICK;
  const curYaw = Number.isFinite(bot.entity.yaw) ? bot.entity.yaw : 0;
  const curPitch = Number.isFinite(bot.entity.pitch) ? bot.entity.pitch : 0;
  const diffYaw = wrapAngleRad(desiredYaw - curYaw);
  const clampedTargetPitch = Math.max(-0.55, Math.min(0.55, desiredPitch));
  const diffPitch = clampedTargetPitch - curPitch;
  const pxYaw = Math.max(-maxTurnPx, Math.min(maxTurnPx, Math.round(diffYaw / MOUSE_GCD_RAD)));
  const pxPitch = Math.max(-64, Math.min(64, Math.round(diffPitch / MOUSE_GCD_RAD)));
  if (pxYaw === 0 && pxPitch === 0) return;
  const nextYaw = curYaw + pxYaw * MOUSE_GCD_RAD;
  const nextPitch = Math.max(-1.45, Math.min(1.45, curPitch + pxPitch * MOUSE_GCD_RAD));
  bot.look(nextYaw, nextPitch, true);
}

function clearControls(bot) {
  for (const state of ['forward', 'back', 'left', 'right', 'jump', 'sprint', 'sneak']) {
    try {
      bot.setControlState(state, false);
    } catch {
      // ignore if disconnected
    }
  }
}

function applyModeOnTick(entry) {
  const { bot, globalIndex } = entry;
  if (entry.abandoned || !entry.online || !bot.entity || !bot.entity.position || shuttingDown) return;

  entry.tickCount++;
  metrics.totalPhysicsTicks++;

  const pos = bot.entity.position;
  if (entry.lastPos) {
    const dx = pos.x - entry.lastPos.x;
    const dz = pos.z - entry.lastPos.z;
    const dist = Math.hypot(dx, dz);
    if (Number.isFinite(dist) && dist < 32) {
      entry.distance += dist;
      metrics.totalDistanceBlocks += dist;
    }
  }
  entry.lastPos = pos.clone();

  const cx = Math.floor(pos.x) >> 4;
  const cz = Math.floor(pos.z) >> 4;
  entry.visitedChunks.add(`${cx},${cz}`);

  const t = entry.tickCount;
  const isRemoteWan = cfg.joinRetries > 0;

  if (currentMode === 'idle') {
    if (entry.wasMoving) {
      clearControls(bot);
      entry.wasMoving = false;
    }
    // Gentle 2-pixel mouse glance every 5s while waiting for sibling shards so 120s AFK plugins never kick early joiners
    if ((t + globalIndex * 7) % 100 === 20 && bot.entity) {
      const nudge = ((t / 100) % 2 === 0 ? 2 : -2) * MOUSE_GCD_RAD;
      quantizedLook(bot, (bot.entity.yaw || 0) + nudge, 0);
    }
    return;
  }

  entry.wasMoving = true;

  if (currentMode === 'crowded_physics') {
    bot.setControlState('sneak', false);
    bot.setControlState('forward', true);
    if (isRemoteWan) {
      // Ground-verified walking avoids third-party anticheat sprint-collision setback loops & mid-air hover kicks
      bot.setControlState('sprint', false);
      bot.setControlState('jump', false);
    } else {
      bot.setControlState('sprint', true);
      const jumpPhase = (t + globalIndex * 5) % 16;
      bot.setControlState('jump', Boolean(bot.entity.onGround) && jumpPhase === 0);
    }

    // Smooth GCD-quantized inward turn whenever approaching the glass perimeter (x or z outside [3.2, 12.8])
    const nearWall = pos.x < 3.2 || pos.x > 12.8 || pos.z < 3.2 || pos.z > 12.8;
    if (nearWall && (t + globalIndex) % 2 === 0) {
      const toCenterX = 8.0 - pos.x;
      const toCenterZ = 8.0 - pos.z;
      const baseYaw = Math.atan2(-toCenterX, -toCenterZ);
      quantizedLook(bot, baseYaw + (Math.random() - 0.5) * 0.35, 0);
    } else if ((t + globalIndex * 3) % 14 === 0) {
      const yaw = (Math.random() * Math.PI * 2) - Math.PI;
      const pitch = (Math.random() - 0.5) * 0.25;
      quantizedLook(bot, yaw, pitch);
    }

    // Exercise packet-reducer (hand swing) without flooding packet-limiter
    if ((t + globalIndex * 7) % 30 === 0) {
      try {
        bot.swingArm('right');
      } catch {
        // ignore
      }
    }
  } else if (currentMode === 'chunk_dash') {
    // Radial fan-out across chunk borders in all 360 degrees with GCD-quantized aim
    const angle = (2 * Math.PI * globalIndex) / Math.max(1, cfg.totalBots);
    const targetYaw = Math.atan2(-Math.cos(angle), -Math.sin(angle));
    if (t % 4 === 1) {
      quantizedLook(bot, targetYaw, 0);
    }
    bot.setControlState('sneak', false);
    bot.setControlState('forward', true);
    if (isRemoteWan) {
      bot.setControlState('sprint', false);
      bot.setControlState('jump', false);
    } else {
      bot.setControlState('sprint', true);
      bot.setControlState('jump', Boolean(bot.entity.onGround) && (t + globalIndex) % 14 === 0);
    }
  } else if (currentMode === 'torture_packets') {
    // On local disposable servers (cfg.joinRetries === 0), also exercise direct survival block digging on bots 0..3
    if (!isRemoteWan && globalIndex < 4 && !entry.tortureDigDone) {
      if (!entry.tortureDigStarted) {
        entry.tortureDigStarted = true;
        entry.tortureDigTick = t;
        clearControls(bot);
        try {
          const targetVec = new Vec3(Math.floor(pos.x) + 1, Math.floor(pos.y) - 1, Math.floor(pos.z));
          const targetBlock = bot.blockAt(targetVec, false);
          if (targetBlock && targetBlock.name !== 'air' && targetBlock.name !== 'bedrock' && bot.canDigBlock(targetBlock)) {
            metrics.tortureDigAttempts++;
            bot.dig(targetBlock, true).catch(() => {}).finally(() => {
              entry.tortureDigDone = true;
            });
          } else {
            entry.tortureDigDone = true;
          }
        } catch {
          entry.tortureDigDone = true;
        }
        return;
      }
      if (t - entry.tortureDigTick < 28) {
        clearControls(bot);
        return;
      }
      try {
        bot.stopDigging();
      } catch {
        // ignore
      }
      entry.tortureDigDone = true;
    }

    // 100% vanilla-legal metadata transitions (forward vs stopped+sneak), GCD-quantized look, and staggered hotbar/swing
    const moving = (t % 16) < 10;
    bot.setControlState('forward', moving);
    bot.setControlState('sprint', !isRemoteWan && moving && (t % 16) < 6);
    bot.setControlState('sneak', !moving && (t % 16) >= 12);
    bot.setControlState('jump', !isRemoteWan && moving && Boolean(bot.entity.onGround) && (t + globalIndex) % 20 === 0);
    if (t % 4 === 0) {
      const desiredYaw = wrapAngleRad((t * 0.09 + globalIndex * 0.5) - Math.PI);
      const desiredPitch = Math.sin(t * 0.15 + globalIndex) * 0.3;
      quantizedLook(bot, desiredYaw, desiredPitch);
    }
    if ((t + globalIndex) % 16 === 2) {
      try {
        bot.setQuickBarSlot((t + globalIndex) % 9);
      } catch {
        // ignore
      }
    } else if ((t + globalIndex) % 16 === 7) {
      try {
        bot.swingArm('right');
      } catch {
        // ignore
      }
    }
  }
}

function inspectLoadedChunk(entry, point) {
  const { bot } = entry;
  try {
    const baseY = Number.isFinite(cfg.floorY)
      ? cfg.floorY
      : (bot.entity?.position ? Math.floor(bot.entity.position.y) - 1 : 1);
    // Decode surface block palette + underground diamond/iron layers from prismarine-chunk
    const bSurface = bot.blockAt(new Vec3(point.x + 8, baseY, point.z + 8), false);
    const bDeep = bot.blockAt(new Vec3(point.x + 8, -46, point.z + 8), false);
    const bMid = bot.blockAt(new Vec3(point.x + 8, -6, point.z + 8), false);
    if (bSurface && bDeep && bMid) {
      metrics.totalChunkPaletteReads += 3;
    }
    // Check the buried 4-ore vault signature & 6-face enclosed CHEST/ENDER_CHEST BlockEntityShield in chunk (0, 0)
    if (point.x === 0 && point.z === 0 && entry.globalIndex < 5) {
      const vy = Math.max(-63, baseY - 4);
      const v0 = bot.blockAt(new Vec3(5, vy, 5), false);
      const v1 = bot.blockAt(new Vec3(6, vy, 5), false);
      const v2 = bot.blockAt(new Vec3(7, vy, 5), false);
      const v3 = bot.blockAt(new Vec3(8, vy, 5), false);
      if (v0 && v1 && v2 && v3) {
        if (
          v0.name === 'diamond_ore' &&
          v1.name === 'deepslate_diamond_ore' &&
          v2.name === 'gold_ore' &&
          v3.name === 'iron_ore'
        ) {
          metrics.buriedDiamondExposedReads++;
        } else {
          metrics.buriedStoneHiddenReads++;
        }
      }
    }
  } catch (err) {
    const msg = err instanceof Error ? `${err.name}: ${err.message}` : String(err);
    if (metrics.decodeErrors.length < 50) {
      metrics.decodeErrors.push(`chunkDecode(${point.x},${point.z}): ${msg.slice(0, 300)}`);
    }
  }
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

function attemptSingleConnect(index) {
  return new Promise((resolve) => {
    const globalIndex = cfg.offset + index;
    const username = `${cfg.prefix}_${String(globalIndex).padStart(2, '0')}`;
    const useShortView = cfg.viewDistanceChunks > 0 && cfg.viewDistanceChunks <= 4;
    const botOpts = {
      host: cfg.host,
      port: cfg.port,
      username,
      version: cfg.version,
      auth: 'offline',
      physicsEnabled: true,
      viewDistance: useShortView ? 'tiny' : 'normal',
      connectTimeout: cfg.connectTimeoutMs,
      checkTimeoutInterval: 120000,
    };
    if (cfg.viewDistanceChunks > 0) {
      botOpts.clientSettings = { viewDistance: cfg.viewDistanceChunks };
    }
    const bot = mineflayer.createBot(botOpts);

    const entry = {
      index,
      globalIndex,
      username,
      bot,
      abandoned: false,
      spawned: false,
      online: false,
      dropReason: '',
      droppedByTimeoutOnly: false,
      mapChunk0Checked: false,
      tickCount: 0,
      distance: 0,
      lastPos: null,
      wasMoving: false,
      tortureDigStarted: false,
      tortureDigDone: false,
      tortureDigTick: 0,
      visitedChunks: new Set(),
    };

    let settled = false;
    let wasKicked = false;
    let failReason = 'spawnTimeout';

    const finishAttempt = (ok) => {
      if (!settled) {
        settled = true;
        clearTimeout(spawnTimer);
        if (ok) {
          const existingIdx = bots.findIndex((b) => b.index === entry.index);
          if (existingIdx !== -1) {
            bots.splice(existingIdx, 1, entry);
          } else {
            bots.push(entry);
          }
        } else {
          entry.abandoned = true;
          entry.online = false;
          entry.spawned = false;
        }
        resolve({ ok, kicked: wasKicked, reason: failReason, username, bot });
      }
    };

    const spawnTimer = setTimeout(() => {
      failReason = `spawnTimeout(${cfg.spawnTimeoutMs}ms)`;
      finishAttempt(false);
    }, cfg.spawnTimeoutMs);

    bot.once('spawn', () => {
      if (settled || shuttingDown || entry.abandoned) return;
      entry.spawned = true;
      entry.online = true;
      bot.physicsEnabled = true;
      finishAttempt(true);
      const counts = liveBotCounts();
      metrics.spawnedBots = counts.spawned;
      metrics.activeBots = counts.active;
      metrics.physicsEnabledVerified = counts.physics;
      if (counts.spawned % 10 === 0 || counts.spawned === cfg.bots) {
        emitEvent({
          event: 'spawn_progress',
          spawned: counts.spawned,
          requested: cfg.bots,
        });
      }
    });

    bot.on('physicsTick', () => applyModeOnTick(entry));

    bot.on('forcedMove', () => {
      if (!entry.abandoned) {
        metrics.totalForcedMoves++;
      }
    });

    bot.on('chunkColumnLoad', (point) => {
      if (entry.abandoned) return;
      metrics.totalChunksLoaded++;
      if ((point.x === 0 && point.z === 0 && entry.globalIndex < 5) || (metrics.totalChunksLoaded + index) % 12 === 0) {
        inspectLoadedChunk(entry, point);
      }
    });

    bot.on('chunkColumnUnload', () => {
      if (!entry.abandoned) {
        metrics.totalChunksUnloaded++;
      }
    });

    bot.on('kicked', (reason) => {
      if (entry.abandoned) return;
      const text = typeof reason === 'string' ? reason : JSON.stringify(reason);
      const isTransientJoinTimeout =
        !joinPhaseComplete &&
        cfg.joinRetries > 0 &&
        /disconnect\.timeout|Timed out|starting up|try again in a moment|"Disconnected"/i.test(text);
      if (isTransientJoinTimeout) {
        entry.droppedByTimeoutOnly = true;
        entry.dropReason = text.slice(0, 220);
        failReason = `timeout:${text.slice(0, 200)}`;
      } else {
        wasKicked = true;
        entry.droppedByTimeoutOnly = false;
        failReason = `kicked:${text.slice(0, 220)}`;
        if (!shuttingDown && metrics.kicks.length < 50) {
          metrics.kicks.push({ bot: username, reason: text.slice(0, 300) });
        }
      }
      finishAttempt(false);
    });

    bot.on('error', (err) => {
      if (entry.abandoned) return;
      const msg = err instanceof Error ? `${err.name}: ${err.message}` : String(err);
      failReason = msg.slice(0, 240);
      if (/protodef|PartialReadError|chunk|palette/i.test(msg) && metrics.decodeErrors.length < 50) {
        metrics.decodeErrors.push(`${username}: ${msg.slice(0, 300)}`);
      }
      const isTransientJoinReset = !joinPhaseComplete && cfg.joinRetries > 0 && /ECONNRESET|ETIMEDOUT|EPIPE|keepAliveError/i.test(msg);
      if (isTransientJoinReset) {
        entry.droppedByTimeoutOnly = true;
        entry.dropReason = msg.slice(0, 220);
      } else if (entry.spawned && !shuttingDown && metrics.clientErrors.length < 50) {
        metrics.clientErrors.push({ bot: username, error: msg.slice(0, 300) });
      }
      finishAttempt(false);
    });

    if (bot._client) {
      if (entry.globalIndex < 5) {
        const onMapChunk0 = (pkt) => {
          if (entry.abandoned) return;
          if (pkt?.x === 0 && pkt?.z === 0 && !entry.mapChunk0Checked) {
            entry.mapChunk0Checked = true;
            bot._client.removeListener('map_chunk', onMapChunk0);
            const baseY = Number.isFinite(cfg.floorY) ? cfg.floorY : 1;
            const vy = Math.max(-63, baseY - 4);
            const list = Array.isArray(pkt?.blockEntities)
              ? pkt.blockEntities
              : (Array.isArray(pkt?.chunkData?.blockEntities) ? pkt.chunkData.blockEntities : []);
            let foundVaultBe = false;
            for (const be of list) {
              if (be && be.y === vy) {
                foundVaultBe = true;
                break;
              }
            }
            if (foundVaultBe) {
              metrics.buriedBlockEntitiesExposedReads++;
            } else {
              metrics.buriedBlockEntitiesShieldedReads++;
            }
          }
        };
        bot._client.on('map_chunk', onMapChunk0);
        bot._client.on('block_change', (pkt) => {
          if (entry.abandoned) return;
          const loc = pkt?.location;
          const baseY = Number.isFinite(cfg.floorY) ? cfg.floorY : 1;
          const vy = Math.max(-63, baseY - 4);
          if (loc && loc.y === vy && loc.x >= 4 && loc.x <= 10 && loc.z >= 8 && loc.z <= 11) {
            metrics.lineOfSightBlockUpdatesReceived++;
          }
        });
      }
      bot._client.on('error', (err) => {
        if (entry.abandoned) return;
        const msg = err instanceof Error ? `${err.name}: ${err.message}` : String(err);
        failReason = msg.slice(0, 240);
        if (/protodef|PartialReadError|chunk|palette/i.test(msg) && metrics.decodeErrors.length < 50) {
          metrics.decodeErrors.push(`${username}._client: ${msg.slice(0, 300)}`);
        }
      });
    }

    bot.on('end', (reason) => {
      if (entry.abandoned) return;
      if (entry.online) {
        entry.online = false;
        metrics.activeBots = liveBotCounts().active;
      }
      if (entry.spawned) {
        if (!joinPhaseComplete && cfg.joinRetries > 0 && (entry.droppedByTimeoutOnly || /socketClosed|keepAliveError|timeout/i.test(String(reason)))) {
          entry.droppedByTimeoutOnly = true;
        } else if (!shuttingDown && metrics.unexpectedDisconnects.length < 50) {
          metrics.unexpectedDisconnects.push({ bot: username, reason: String(reason).slice(0, 300) });
        }
      } else if (failReason === 'spawnTimeout') {
        failReason = `end:${String(reason).slice(0, 200)}`;
      }
      finishAttempt(false);
    });
  });
}

async function createOneBotWithRetry(index) {
  const maxAttempts = Math.max(1, 1 + cfg.joinRetries);
  let lastResult = null;
  for (let attempt = 1; attempt <= maxAttempts; attempt++) {
    if (shuttingDown) return false;
    const res = await attemptSingleConnect(index);
    if (res.ok) {
      return true;
    }
    lastResult = res;
    try {
      res.bot?.removeAllListeners?.('spawn');
      res.bot?.removeAllListeners?.('physicsTick');
    } catch {
      // ignore
    }
    try {
      res.bot?.quit?.();
    } catch {
      // ignore
    }
    try {
      res.bot?._client?.end?.();
    } catch {
      // ignore
    }
    if (res.kicked || shuttingDown) {
      return false;
    }
    if (attempt < maxAttempts) {
      await sleep(1800 + (index % 5) * 260);
    }
  }
  if (lastResult && !lastResult.kicked && metrics.preSpawnNetworkDrops.length < 60) {
    metrics.preSpawnNetworkDrops.push({
      bot: lastResult.username,
      reason: String(lastResult.reason || 'connect_failed').slice(0, 260),
    });
  }
  return false;
}

function buildSummary() {
  const counts = liveBotCounts();
  metrics.spawnedBots = counts.spawned;
  metrics.activeBots = counts.active;
  metrics.physicsEnabledVerified = counts.physics;
  const uniqueChunksAcrossSwarm = new Set();
  let minBotTicks = Infinity;
  let maxBotDistance = 0;
  for (const e of bots) {
    for (const c of e.visitedChunks) uniqueChunksAcrossSwarm.add(c);
    if (e.spawned) {
      minBotTicks = Math.min(minBotTicks, e.tickCount);
      maxBotDistance = Math.max(maxBotDistance, e.distance);
    }
  }
  if (!Number.isFinite(minBotTicks)) minBotTicks = 0;

  return {
    requestedBots: metrics.requestedBots,
    spawnedBots: counts.spawned,
    activeBots: counts.active,
    physicsEnabledVerified: counts.physics,
    mode: currentMode,
    totalPhysicsTicks: metrics.totalPhysicsTicks,
    minBotPhysicsTicks: minBotTicks,
    totalDistanceBlocks: Number(metrics.totalDistanceBlocks.toFixed(2)),
    maxSingleBotDistanceBlocks: Number(maxBotDistance.toFixed(2)),
    visitedChunks: Array.from(uniqueChunksAcrossSwarm),
    uniqueChunksVisitedBySwarm: uniqueChunksAcrossSwarm.size,
    totalChunksLoaded: metrics.totalChunksLoaded,
    totalChunksUnloaded: metrics.totalChunksUnloaded,
    totalChunkPaletteReads: metrics.totalChunkPaletteReads,
    totalForcedMoves: metrics.totalForcedMoves,
    buriedDiamondExposedReads: metrics.buriedDiamondExposedReads,
    buriedStoneHiddenReads: metrics.buriedStoneHiddenReads,
    buriedBlockEntitiesExposedReads: metrics.buriedBlockEntitiesExposedReads,
    buriedBlockEntitiesShieldedReads: metrics.buriedBlockEntitiesShieldedReads,
    lineOfSightBlockUpdatesReceived: metrics.lineOfSightBlockUpdatesReceived,
    tortureDigAttempts: metrics.tortureDigAttempts,
    joinPhaseTimeoutRecoveries: metrics.joinPhaseTimeoutRecoveries,
    preSpawnNetworkDropCount: metrics.preSpawnNetworkDrops.length,
    preSpawnNetworkDrops: metrics.preSpawnNetworkDrops,
    kickCount: metrics.kicks.length,
    kicks: metrics.kicks,
    unexpectedDisconnectCount: metrics.unexpectedDisconnects.length,
    unexpectedDisconnects: metrics.unexpectedDisconnects,
    clientErrorCount: metrics.clientErrors.length,
    clientErrors: metrics.clientErrors,
    decodeErrorCount: metrics.decodeErrors.length,
    decodeErrors: metrics.decodeErrors,
  };
}

async function disconnectAllAndExit() {
  shuttingDown = true;
  currentMode = 'idle';
  const summary = buildSummary();
  emitEvent({ event: 'summary', summary });
  for (const entry of bots) {
    try {
      clearControls(entry.bot);
      entry.bot.quit();
    } catch {
      // ignore
    }
  }
  await sleep(400);
  process.exit(0);
}

const rl = readline.createInterface({ input: process.stdin, terminal: false });
rl.on('line', (line) => {
  const trimmed = line.trim();
  if (!trimmed) return;
  try {
    const msg = JSON.parse(trimmed);
    if (msg.cmd === 'set_mode' && typeof msg.mode === 'string') {
      currentMode = msg.mode;
      if (currentMode === 'idle') {
        for (const e of bots) clearControls(e.bot);
      }
      emitEvent({ event: 'mode_ack', mode: currentMode, activeBots: liveBotCounts().active });
    } else if (msg.cmd === 'status') {
      emitEvent({ event: 'status', summary: buildSummary() });
    } else if (msg.cmd === 'quit') {
      void disconnectAllAndExit();
    }
  } catch (err) {
    emitEvent({ event: 'bad_cmd', error: String(err) });
  }
});

async function main() {
  const t0 = Date.now();
  if (cfg.initialDelayMs > 0) {
    await sleep(cfg.initialDelayMs);
  }
  const spawnPromises = [];
  for (let i = 0; i < cfg.bots; i++) {
    spawnPromises.push(createOneBotWithRetry(i));
    if (cfg.joinDelayMs > 0 && i + 1 < cfg.bots) {
      await sleep(cfg.joinDelayMs);
    }
  }
  await Promise.all(spawnPromises);

  async function waitForChunkStreamSettle(maxWaitMs) {
    const settleDeadline = Date.now() + maxWaitMs;
    const minQuietIntervals = maxWaitMs > 20000 ? 3 : 2;
    const minChunksPerBot = cfg.viewDistanceChunks > 0 && cfg.viewDistanceChunks <= 4 ? 20 : 25;
    let prevChunks = -1;
    let quietIntervals = 0;
    while (Date.now() < settleDeadline && liveBotCounts().spawned > 0) {
      await sleep(500);
      const curChunks = metrics.totalChunksLoaded;
      const minExpected = liveBotCounts().spawned * minChunksPerBot;
      if (curChunks >= minExpected && curChunks === prevChunks) {
        quietIntervals++;
        if (quietIntervals >= minQuietIntervals) break;
      } else {
        quietIntervals = 0;
        prevChunks = curChunks;
      }
    }
  }

  await waitForChunkStreamSettle(cfg.settleTimeoutMs);

  // On high-latency WAN links (cfg.joinRetries > 0), recover any bot that timed out during the initial login/settle storm
  if (cfg.joinRetries > 0 && !shuttingDown) {
    const droppedEntries = bots.filter((e) => e.spawned && !e.online && e.droppedByTimeoutOnly);
    if (droppedEntries.length > 0) {
      for (const stale of droppedEntries) {
        stale.abandoned = true;
        const pos = bots.indexOf(stale);
        if (pos !== -1) {
          bots.splice(pos, 1);
        }
        await sleep(600);
        const recovered = await createOneBotWithRetry(stale.index);
        if (recovered) {
          metrics.joinPhaseTimeoutRecoveries++;
        }
      }
      await waitForChunkStreamSettle(12000);
    }
  }

  if (typeof global.gc === 'function') {
    try {
      global.gc();
    } catch {
      // ignore
    }
  }
  await sleep(250);
  joinPhaseComplete = true;
  const finalCounts = liveBotCounts();
  metrics.spawnedBots = finalCounts.spawned;
  metrics.activeBots = finalCounts.active;
  metrics.physicsEnabledVerified = finalCounts.physics;
  emitEvent({
    event: 'all_spawned',
    spawned: finalCounts.spawned,
    active: finalCounts.active,
    requested: cfg.bots,
    physicsEnabledVerified: finalCounts.physics,
    joinDurationMs: Date.now() - t0,
    joinPhaseTimeoutRecoveries: metrics.joinPhaseTimeoutRecoveries,
    preSpawnNetworkDrops: metrics.preSpawnNetworkDrops,
    kicks: metrics.kicks,
    clientErrors: metrics.clientErrors,
  });
}

main().catch((err) => {
  emitEvent({ event: 'fatal_error', message: String(err) });
  process.exit(1);
});
