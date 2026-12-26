# S13 — Báo Cáo Tích Hợp Phẫu Thuật Nhánh `integration/2026-12-26` & Kiểm Chứng Toàn Diện

- **Vai trò:** `S13` (`Branch Integrator & Red-Team/Runtime Patch Applicator`)
- **Ngày thực hiện:** `2026-12-26` (UTC: `2026-12-26T00:23:00Z`)
- **Nhánh tích hợp:** `integration/2026-12-26` (tách sạch từ `origin/main` @ `b654e3cf0867d4ef3fda698d7c6108f90061ef1e`)
- **Commit mã nguồn đã kiểm chứng XANH 100% trên cả 5 Workflow GitHub Actions:** `1e29c35396b692b4f679b5916c14b52c2448cf0e`
- **Phiên bản (`VERSION`):** `0.1.0` (giữ cố định tuyệt đối; không push `main`, không tạo tag/release, không chạm release cũ `universespigot-1.21.11-hmm`)
- **JAR tích hợp thực chứng (Run `51868999036`):** `UlyxSpigot-0.1.0.jar` (`58,716,464` bytes, SHA-256 `d5633c31f5467d81ce7b7a2928e520bb44796fa2bdf2c46cdfe0034ec6f8bb3b`)

---

## 1. Bảng Thứ Tự Merge 15 Nhánh Công Việc Lên `integration/2026-12-26`

Toàn bộ 15 nhánh công việc đã hoàn tất được merge tuần tự bằng `--no-ff` trên nền `origin/main` (`b654e3cf0867d4ef3fda698d7c6108f90061ef1e`) theo đúng thứ tự thiết kế (ghi nhận phán quyết đồng thuận `USER_MISTAKEN_NO_BOOTSTRAP_PAPER_REMAINS` từ S11, S12 và S19 nên có `0` commit sửa branding bootstrap):

| Thứ tự | Nhánh từ `origin` | Commit SHA gốc | Phụ trách | Trạng thái Merge & Giải xung đột |
|---:|---|---|---|---|
| `(a)` | `origin/agent/p3-kinghost` | `40b1204c65ad213f62b4ddc6c4c3820617976e7b` | S3 | Clean merge (`ort`) |
| `(b)` | `origin/agent/p2-ci-release` | `55bf31758927dcbbf156d21b2993db867f096f72` | S2 | Clean merge (`ort`) |
| `(c)` | `origin/agent/p9-probe` | `efafc50e79787a4daa71212b1a153ce446d9d6b0` | S9+S10+S20+S16 | Clean merge (`ort`) |
| `(d)` | `origin/agent/ax-optimize` | `f0e7cf1a7760020c82e43363a1cf3424c42057b9` | S21 | Giải xung đột `test.py` & `tools-sv/sources.txt` |
| `(e)` | `origin/agent/ax-config` | `7c03d2679303a9e28e0c1d71119ec9897dbb9b5d` | S25 | Giải xung đột `test.py`; chuẩn hoá offset hunk `WorldConfiguration.java.patch` |
| `(f)` | `origin/agent/ax-block-entities` | `7361cd8083f70700a2a230fa53ef37d0fb9068a9` | S22 | Giải xung đột `test.py` |
| `(g)` | `origin/agent/ax-raytrace` | `6cb6f3e8d54fec078a0bcb780566f5732135c460` | S23 | Giải xung đột import `UlyxConfig.java` & `test.py` |
| `(h)` | `origin/agent/ax-alerts` | `3ebc5912f0a8cf6bbd3634c66607680c34723292` | S24 | Giải xung đột import `UlyxConfig.java`, `test.py` & `tools-sv/sources.txt` |
| `(i)` | `origin/agent/perf-new-option` | `234ddf78961329490c29aedc498216fa39d38eff` | S26 | Giải xung đột `test.py` + vệ sinh gương tham chiếu (`RT-05`) |
| `(j1)` | `origin/agent/p5-chunk-bench` | `d2a31848e50e808847a2608f6040bbfee5fdd61d` | S5 | Clean merge (`ort`) |
| `(j2)` | `origin/agent/p5-wire` | `157ae2323844b90d1f8f50a39ac6c31d5bc73313` | S17 | Giải xung đột `test.py` |
| `(k1)` | `origin/agent/p6-redstone` | `87d6f7ed41f4b7e12bf3abc1da2527f8fb54bc2f` | S6 | Clean merge (`ort`) |
| `(k2)` | `origin/agent/p6-hopper` | `0d961bc1e25ea496812b0cf0f9a0bec3253474f8` | S18 | Clean merge (`ort`) |
| `(l)` | `origin/agent/s28-mineflayer-bench` | `3e628840ab1e64cab4de6832a97fce2fd18cc710` | S28 | Clean merge (`ort`) |
| `(m)` | `origin/agent/s27-checks` | `dd0ca28f3da45904ede67cd70608063745b55bb2` | S27 | Giải xung đột `test.py` |

Ngoài các báo cáo đã đi theo 15 nhánh trên, toàn bộ 7 báo cáo kiểm toán chỉ-đọc (`P1-clean-build.md`, `P4-bstats-audit.md`, `P7-async-pathfinding.md`, `P7-world-ticking.md`, `P9C-brand-adjudication.md`, `P9D-brand-cross-verification.md`, `S19-redteam-audit.md`) đã được gom đầy đủ vào `audits/2026-12-26/` (tổng cộng 26 báo cáo chuyên đề + báo cáo tích hợp `S13-integration-report.md` này = **27** tệp trong `audits/2026-12-26/`).

---

## 2. Đối Chiếu Phẫu Thuật Từng Hạng Mục `RT-01..RT-07` & Các Bản Vá Lỗi Thực Nghiệm S28/S6

1. **`[RT-01]` Gộp khóa gốc `anti-xray:` duy nhất trong `ulyxspigot.yml` & `UlyxConfig.java`:**
   - Đã gom cả 3 khối con (`block-entities:`, `line-of-sight:`, `mining-alerts:`) vào **đúng 1 khóa gốc `anti-xray:` duy nhất** trong `paper-server/src/main/resources/configurations/ulyxspigot.yml` (cả 3 khối con + `performance.idle-furnace-backoff` đều giữ `enabled: false` mặc định).
   - Kiểm chứng bằng bộ phân tích PyYAML `StrictUniqueKeyLoader` đệ quy: **0 khóa YAML trùng lặp** ở mọi cấp độ trên `ulyxspigot.yml` và toàn bộ 10 tệp `.github/workflows/*.yml`.
   - Trong `UlyxConfig.java`, cả 4 luồng nạp mới (`BlockEntityShield.invalidateCache()`, `MiningPatternAlerts.onConfigReload(...)`, `idleFurnaceMaxTicks`, `LineOfSightHider.reconfigure(...)`) chạy độc lập không ghi đè nhau; `PerformanceConfigRegression` kiểm chứng đủ **73** khóa `performance.*` và `ConfigUsageAudit` kiểm chứng đủ **236** khóa YAML + **227** trường active của `UlyxConfig`.

2. **`[RT-02]` Vá bù asset đứt mạng idempotent trong `.github/workflows/release.yml`:**
   - Khi `GET /repos/{owner}/{repo}/releases/tags/$tag` trả `HTTP 200`, script trích JSON body qua `python3` kiểm tra `.assets` đối với đủ 3 tệp bắt buộc (`$RELEASE_JAR`, `${RELEASE_JAR}.sha256`, `build-info.txt`):
     - Nếu có bất kỳ asset nào `size <= 0`: báo lỗi và `exit 1` (tuyệt đối không `--clobber`).
     - Nếu đủ cả 3 asset với `size > 0`: `exit 0`.
     - Nếu thiếu 1..3 asset do đứt mạng ở lượt chạy trước: gọi `gh release upload "$tag" "${missing[@]}" --repo "$GITHUB_REPOSITORY"` (không `--clobber`) rồi truy vấn lại API xác nhận đủ cả 3 asset có `size > 0` trước khi `exit 0`.

3. **`[RT-03a & RT-03b]` Vá `SIGTERM` & khôi phục RAM `server.properties` trong `tools-sv/kinghost_deploy_test.py`:**
   - Khai báo `class SigtermInterrupt(BaseException): pass` (kế thừa trực tiếp `BaseException` nên không bao giờ bị các khối `except Exception:` trong `wait_for_done` nuốt mất), ném `SigtermInterrupt` trong `_handle_sigterm`, và bắt `BaseException` ở `__main__` (cho `SystemExit` đi qua, còn lại lọc qua `GLOBAL_REDACTOR.redact(exc)` rồi `raise SystemExit(1)`).
   - Trong `finally:` bước khôi phục `server.properties`: khi `properties is not None`, luôn khôi phục trực tiếp từ ảnh chụp gốc `properties` trong RAM (`set_level_name(properties, original_level)`) kèm đối chiếu SHA-256 của tệp sau khi ghi lại, loại bỏ hoàn toàn rủi ro dùng nhầm `current_props` bị cắt cụt.

4. **`[RT-04a, RT-04b, RT-04c]` + Bản vá S6 (`UlyxRailOptimizations` & `Clamp -1`) + Bài test `tools-sv/RuntimeBugFixesRegression.java`:**
   - **`RT-04a` (`PistonBaseBlock.java.patch`)**: Đổi điều kiện limiter trong `triggerEvent` thành `if (id == 0 && !UlyxRedstoneLimiter.tryAcquirePiston(level))`, bảo đảm mọi sự kiện thu đầu piston (`id == 1` hoặc `2`) luôn hoàn tất ngay cả khi `maxPistonPerTick = 0`.
   - **`RT-04b` (`ObserverBlock.java.patch`)**: Tách nhánh tắt xung `if ((Boolean)state.getValue(POWERED))` (`15 -> 0` + `updateNeighborsInFront`) ra ngoài `UlyxRedstoneLimiter.tryAcquireObserver(level)` (`else if (UlyxRedstoneLimiter.tryAcquireObserver(level))`), triệt tiêu hoàn toàn lỗi observer chết cứng vĩnh viễn ở tín hiệu `15` và tránh tốn kép 2 quota mỗi xung.
   - **`RT-04c` (`ServerGamePacketListenerImpl.java.patch` + `RegionizedPlayerChunkLoader.java.patch`)**:
     - Chỉ cộng `++this.aboveGroundTickCount` (và `++this.aboveGroundVehicleTickCount`) khi `this.awaitingPositionFromClient == null` VÀ `isChunkSent(...)` là `true`; đồng thời reset sạch `this.clientIsFloating = false; this.clientVehicleIsFloating = false; this.resetFlyingTicks();` trong `internalTeleport(...)` để trạng thái nhảy trước khi teleport không bao giờ rò sang giai đoạn nạp chunk đích.
     - Trong `RegionizedPlayerChunkLoader.java.patch`: miễn trừ ngắt `chunkSendBudgetNanos` khi phần tử đầu `sendQueue` là chunk tâm chân người chơi (`(pendingSendX != this.player.chunkPosition().x || pendingSendZ != this.player.chunkPosition().z)`).
   - **S6 `UlyxRailOptimizations.java`**: Khi `cached != null`, trả thẳng `return cached.booleanValue();` (`0` lần truy vấn lặp `hasNeighborSignal` và `0` đệ quy thừa khi `cached == Boolean.TRUE`).
   - **S6 `Clamp -1` (`UlyxConfig.java`)**: Đổi `Math.max(0, ...)` sang `Math.max(-1, ...)` cho 6 bộ đếm mỗi tick của `limiters.redstone` (`maxRedstonePerTick`, `maxPistonPerTick`, `maxHopperPerTick`, `maxDispenserPerTick`, `maxDropperPerTick`, `maxObserverPerTick`), bảo toàn ngữ nghĩa `-1 = không giới hạn` của `UlyxRedstoneLimiter`.
   - **`tools-sv/RuntimeBugFixesRegression.java`**: Kiểm chứng trực tiếp cả 5 nhóm trên (chạy thực `PistonBaseBlock#triggerEvent` `id=0/1/2` ở `maxPistonPerTick=0`, `ObserverBlock#tick` cạnh xuống/cạnh lên ở `maxObserverPerTick=0`, cấu hình `-1` không giới hạn, `UlyxRailOptimizations` cache hit `Boolean.TRUE`/`FALSE` với `0` truy vấn tín hiệu, và kiểm chứng bytecode ASM9 cho `ServerGamePacketListenerImpl#tickPlayer`, `RegionizedPlayerChunkLoader$PlayerChunkLoaderData`, `PlayerList#remove`).

5. **`[RT-05]` Vệ sinh Provenance & Đồng bộ gương `fork/`:**
   - Đã khôi phục `paper-server/src/minecraft/java/net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity.java` sạch 100% về `origin/main`, và đồng bộ byte-for-byte `UlyxConfig.java`, `ulyxspigot.yml`, `UlyxRailOptimizations.java` sang `fork/src/main/`.

6. **`[RT-06]` Cải thiện `LineOfSightHider` & Hook thoát server:**
   - Thêm cooldown `20` tick (`FAIL_OPEN_COOLDOWN_TICKS = 20`) sau `failOpenAndReset` khi vượt ngân sách `max-micros-per-tick`, worker quá hạn `maxWorkerDelayTicks` hoặc `RejectedExecutionException` (cập nhật bài test `LineOfSightHiderRegression.java` kiểm chứng cả giai đoạn chặn quét trong 20 tick lẫn tự hồi phục sau tick `+20`, đồng thời tránh lỗi nhiễu thời gian thực cold-JIT/SerialGC trong vòng warmup benchmark).
   - Gắn `org.ulyxspigot.ulyxspigot.antixray.LineOfSightHider.onPlayerDisconnect(player);` ngay cạnh `MiningPatternAlerts.onPlayerQuit(player.getUUID());` trong `PlayerList.java.patch`.

7. **`[RT-07]` Chuẩn hoá `tools-sv/sources.txt`, `test.py` & `.github/workflows/mineflayer-stress.yml`:**
   - `tools-sv/sources.txt`: chính xác **162** dòng duy nhất (`153` gốc + `9` tệp nguồn mới).
   - `test.py`: chính xác **21** bộ test hồi quy (`PerformanceConfigRegression` ở vị trí thứ 4, `RuntimeBugFixesRegression` ở vị trí thứ 20, `ConfigUsageAudit` ở vị trí thứ 21 cuối cùng).
   - `.github/workflows/mineflayer-stress.yml`: bổ sung trigger push cho `'integration/**'` (`--target local --bots 50`) và `'agent/kinghost-bench-**'` (tự động chuyển sang `--target kinghost --confirm isolated-kinghost-bench --bots 50` với nhóm `concurrency: mineflayer-stress-kinghost-serial`, `cancel-in-progress: false` và che bí mật `KINGHOST_API_TOKEN` / `KINGHOST_SERVER_ID`). Ngoài ra trong harness Mineflayer (`bot_swarm.mjs` & `run_stress.py`), chờ luồng chunk đăng nhập ban đầu lắng xuống + thu gom rác V8 trước khi bắt đầu các cửa sổ đo vật lý và đối chiếu chữ ký đủ 4 khối quặng hầm ngầm để tránh xác suất trùng ngẫu nhiên `1/28` của `EngineMode.OBFUSCATE`.

---

## 3. Bằng Chứng Xanh 100% Trên Cả 5 Workflow GitHub Actions (`1e29c35396b692b4f679b5916c14b52c2448cf0e`)

| Workflow | Run ID | Sự kiện | Trạng thái / Kết luận | Điểm kiểm chứng cốt lõi |
|---|---:|---|---|---|
| **CI** (`ci.yml`) | [`51869008437`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51869008437) | `workflow_dispatch` | **`completed / success`** | Áp sạch toàn bộ 69 patch `--fuzz=0`, biên dịch 162 nguồn server, `ApiCheck` + `Verify` + `--version == 0.1.0`, vượt qua **21/21** bài regression (`73` khóa perf, `236` khóa YAML, `227` trường active). |
| **Bootstrap evidence** (`bootstrap-evidence.yml`) | [`51868999021`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51868999021) | `push` | **`completed / success`** | Kiểm chứng đầy đủ kịch bản khởi động A..E + `brand_probe` runtime: thương hiệu `UlyxSpigot 0.1.0`, `0` rò rỉ chữ `"Paper"` ở bootstrap, ngưỡng di chuyển `Double.MAX_VALUE` hoạt động chuẩn. |
| **Anti-Xray Check** (`antixray-check.yml`) | [`51868999024`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51868999024) | `push` | **`completed / success`** | ABBA microbenchmark, tương đương bit-for-bit trên `8,065,536` byte gói chunk và probe bot đào hang thực tế trên server sống. |
| **Chunk Snapshot Benchmark** (`chunk-bench.yml`) | [`51868999009`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51868999009) | `push` | **`completed / success`** | Benchmark ABBA snapshot chunk + codec wire parity trên server thực. |
| **Mineflayer stress benchmark** (`mineflayer-stress.yml`) | [`51868999036`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51868999036) | `push` (`--target local --bots 50`) | **`completed / success`** | **`allProfilesPassed: true`**: đủ `50/50` bot vật lý sống sót qua cả 4 profile (`baseline`, `optimized_all`, `antixray_hide`, `antixray_obfuscate`), **`0` kick `flying`**, **`0` disconnect**, **`0` lỗi giải mã**, **`stuckUnpoweredExtendedPistons == 0`**, **`stuckPoweredObservers == 0`**, **`discoveredBugs == []`**. |

### Tóm tắt kết quả Mineflayer 50-bot Vật lý + Farm Redstone Nặng (Run `51868999036`)

| Profile | Spawned / Active | Kicks / Disconnects / Decode Err | Đẩy / Kéo / Observer (360t) | Emerald (128 Hopper) | Sắt Lò Nung (64 Lò) | Hầm Quặng Lộ / Đã Ẩn | Walk MSPT (`walk_1` / `walk_2`) | Farm MSPT (`farm_1` / `farm_2`) |
|---|---|---|---:|---:|---:|---|---|---|
| `baseline` | **`50 / 50`** | **`0 / 0 / 0`** | `3840 / 3840 / 7680` | `3584 / 3584` | `4096 / 4096` | `5 / 0` (tắt AX) | `6.892 / 5.974 ms` | `16.399 / 11.460 ms` |
| `optimized_all` | **`50 / 50`** | **`0 / 0 / 0`** | `3840 / 3840 / 7680` | `3584 / 3584` | `4096 / 4096` | `5 / 0` (tắt AX) | `6.898 / 5.859 ms` | `17.891 / 11.506 ms` |
| `antixray_hide` | **`50 / 50`** | **`0 / 0 / 0`** | `3840 / 3840 / 7680` | `3584 / 3584` | `4096 / 4096` | **`0 / 5`** (ẩn 100%) | `6.886 ms` | `16.620 ms` |
| `antixray_obfuscate` | **`50 / 50`** | **`0 / 0 / 0`** | `3840 / 3840 / 7680` | `3584 / 3584` | `4096 / 4096` | **`0 / 5`** (ẩn 100%) | `7.049 ms` | `16.693 ms` |

- **Kiểm chứng hồi quy trực tiếp lỗi Limiter trên Server sống (`ULYX_DIAG.limiterRepro`, Run `51868999036`):**
  - `stuckUnpoweredExtendedPistons = 0` (trước khi vá: `2/4`)
  - `displacedBlocksOnUnpoweredRig = 0` (trước khi vá: `2/4`)
  - `stuckPoweredObserversAfterQuiescence = 0`, `stillBrickedObserversAfterRetry = 0`
  - `discoveredBugs = []`

---

## 4. Trạng Thái Sẵn Sàng Cho Bước Tiếp Theo

- Nhánh `integration/2026-12-26` đã sạch tuyệt đối, toàn bộ 5/5 workflow kiểm chứng trên GitHub-hosted runners đều xanh 100%, và `.github/workflows/mineflayer-stress.yml` đã sẵn sàng kích hoạt kiểm thử 50 bot Mineflayer cô lập lên KingHost thông qua nhánh mẫu `agent/kinghost-bench-**` (hoặc `workflow_dispatch` `--target kinghost`) trước khi phê duyệt gộp vào `main`.
