# Hopper 4-Combination Matrix Benchmark & Conservation Suite (S18)

Measures full-target and idle hopper probe cost and verifies transfer invariants across all 4 combinations of `performance.hoppers.throttleFullTargetContainer` and `performance.hoppers.idle-backoff.enabled` without altering shipped server defaults or `tools-sv/integration/*`.

## Matrix Combinations (`performance.hoppers.enabled: true`)

| ID | `throttleFullTargetContainer` | `idle-backoff.enabled` | `idle-backoff.max-ticks` | Description |
|---|---:|---|---:|---|
| `M0_both_off` | `-1` | `false` | `8` | Shipped default in `ulyxspigot.yml` |
| `M1_throttle_only` | `8` | `false` | `8` | Throttles repeat `isFullContainer` scans on full targets |
| `M2_idle_backoff_only` | `-1` | `true` | `8` | Exponential `1 -> 2 -> 4 -> 8` backoff on qualifying idle inputs |
| `M3_both_on` | `8` | `true` | `8` | Both optimizations active together |

## Usage (GitHub Actions Runner / Linux)

After running `python3 build.py`:

```bash
EULA_TMP="$(mktemp /tmp/ulyx-hopper-eula-XXXXXX.txt)"
trap 'rm -f "$EULA_TMP"' EXIT
printf 'eula=true\n' > "$EULA_TMP"

python3 tools-sv/bench/hopper/run_hopper_matrix.py \
  --eula "$EULA_TMP" \
  --output-dir /tmp/ulyx-hopper-results
```

The runner:
1. Refuses any EULA path located inside the repository tree.
2. Executes `tools-sv/integration/test_transfers.py` unmodified.
3. Boots and restarts 4 isolated disposable worlds (`M0..M3`) verifying 8-tick transfer cooldown invariance under mid-cooldown item drop-ins, full-target push throttling vs independent input polling, `InventoryMoveItemEvent` / `InventoryPickupItemEvent` / `HopperInventorySearchEvent`, and 100% item conservation across restart (`1,735 / 1,735` items including mid-flight hopper chains).
4. Runs a warmed `ABCD-DCBA` interleaved benchmark on `idle_open_512`, `idle_capped_512`, `full_saturated_512`, `full_polling_512`, and `mixed_all_2048` hopper arrays, plus deterministic probe-count and boundary (`throttle=1` vs `2` vs `8`, `max-ticks=8` vs `40`, entity-in-chunk wake) audits.
