# Kiểm toán tái cấu trúc đa phiên bản & dọn gọn repo — 27/12/2026

## Tóm tắt kết quả

| Chỉ số | Trước (`main` @ `cf9ea71e517e`) | Sau (`integration/2026-12-27-multiver`, Phase 1 commit `de6e723`) | Ghi chú |
| --- | ---: | ---: | --- |
| Tổng tệp theo dõi (`git ls-files`) | `5.806` | `277` (trước khi thêm `26.2/` & audit) | Giảm `>92%` ngay cả sau khi thêm trọn vẹn `26.2/` |
| Tệp `*.jar` theo dõi | `1` (`gradle-wrapper.jar`) | `0` | Đã xóa ngoại lệ `!gradle/wrapper/gradle-wrapper.jar` trong `.gitignore` |
| Dòng xóa trong Phase 1 | — | `-599.069` | Gỡ sạch cây mã thừa không đi vào build |
| Phiên bản Minecraft hỗ trợ | `1` (`1.21.11`) | `2` (`1.21.11` + `26.2`) | Thư mục gốc tách bạch `1.21.11/` & `26.2/` |
| Bộ kiểm thử `test.py` | `21` | `23` | Thêm `ParallelWorldScratchRegression` & `WorldOwnershipGuardRegression` |

## Cấu trúc thư mục mới

```
UlyxSpigot/
├── 1.21.11/           # Paper 1.21.11 #133 (JDK 21, Vineflower 1.11.2, 122 patches, 41 custom srv, 5 API)
├── 26.2/              # Paper 26.2 #135 (JDK 25, Vineflower 1.12.0, 122 patches, 41 custom srv, 5 API, test-src/)
├── tools-sv/          # Shared build/test/verify/branding/probe/updater helpers
├── build.py           # Unified entry: --mc 1.21.11|26.2|all
├── source-build.py    # Multi-version compiler & bundler
├── test.py            # Multi-version runner (23 suites)
├── update-paper.py    # PaperMC Fill v3 update checker/applier
├── VERSION            # Fixed "0.1.0\n"
└── .github/workflows/ # Matrix CI/Release + multiworld-parallel + update-paper + KingHost (mc_version)
```

## Những gì đã gỡ khỏi Git

- `sv-source/` (mã decompile tham chiếu, không đi vào build)
- `fork/` (bản gương cũ)
- `paper-api/` và `paper-server/` đầy đủ (chỉ giữ đúng `5` tệp API SIMD/Map và `41` tệp server tùy chỉnh cho mỗi phiên bản)
- `paper-generator/`, `build-data/`, `test-plugin/`, `scripts/`, `gradle/` wrapper (`gradle-wrapper.jar`), `CONTRIBUTING.md`, `README-Paper.md`, `SECURITY.md`

## Điều kiện phát hành & tương thích

- `VERSION` giữ cố định `b'0.1.0\n'` (`6` bytes).
- Tên asset phát hành: `UlyxSpigot-1.21.11-0.1.0.jar` (+ `.sha256`), `UlyxSpigot-26.2-0.1.0.jar` (+ `.sha256`) và `build-info.txt` (tổng `5` assets mỗi tag `ulyxspigot-0.1.0-<short_sha>`).
- Không ghi đè bất kỳ release cũ nào (`universespigot-1.21.11-hmm`, `ulyxspigot-0.1.0-cf9ea71e517e`, ...).
- `git ls-files "*.jar"` rỗng (`0` dòng).
