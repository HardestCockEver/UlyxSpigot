# Báo cáo Kiểm toán & Cứng hoá CI/Release (Prompt 2 — S2)

- **Ngày kiểm toán:** 2026-12-26 (UTC: 2026-12-25T21:36Z)
- **Vai trò:** `S2` (Hạ tầng CI & Release)
- **Nhánh làm việc:** `agent/p2-ci-release` (tách từ `main` tại `b654e3cf0867d4ef3fda698d7c6108f90061ef1e`)
- **Commit sửa workflow:** `f4dad9949f5b87e017fe72c62eb6c5d2fb316266`
- **Phạm vi đọc & đối chiếu:** `.github/workflows/ci.yml`, `.github/workflows/release.yml`, `README.md` (mục *GitHub Actions, releases and KingHost*), `VERSION`, `source-build.py`, `test.py`.

---

## 1. Danh sách vấn đề phát hiện (trên mốc gốc `b654e3c`)

| Mã | Mức độ | Vị trí (`file:line` trên `b654e3c`) | Mô tả chi tiết vấn đề | Biện pháp khắc phục tối thiểu |
|---|---|---|---|---|
| **P2-01** | **HIGH** | `.github/workflows/release.yml:102-105` | `if gh release view "$tag" --repo "$GITHUB_REPOSITORY" >/dev/null 2>&1` ẩn toàn bộ `stdout`/`stderr` và gộp **mọi** mã thoát khác `0` (lỗi mạng, DNS, timeout, HTTP `429` rate-limit, HTTP `5xx`, lỗi token `401`/`403`) thành trường hợp *"chưa có release"* rồi gọi thẳng `gh release create`. Khi GitHub API chập chờn lúc rerun, bước kiểm tra mất khả năng chẩn đoán lỗi hạ tầng. | Truy vấn trực tiếp `gh api -i "repos/${GITHUB_REPOSITORY}/releases/tags/${tag}"` và phân tách 3 nhánh rõ ràng: `HTTP 200` (`rc=0`) → bỏ qua êm (`exit 0`); `HTTP 404` → tạo release mới (không dùng `--clobber`); mọi mã HTTP khác hoặc rỗng (lỗi mạng/5xx/429/401/403) → in `stderr` và `exit 1`. |
| **P2-02** | **HIGH** | `.github/workflows/release.yml:8-9,15-21,30-31`<br>`.github/workflows/ci.yml:17-23` | Trong `release.yml`, quyền mức workflow `contents: read` bị ghi đè hoàn toàn bởi job duy nhất `release` có `permissions: contents: write`. Hệ quả: (1) suốt quá trình `apt-get`, `python3 build.py` (tải file ngoài qua `curl`, chạy công cụ Java) và `python3 test.py`, runner giữ token `contents: write`; (2) `actions/checkout@v4` mặc định ghi token vào `.git/config` trên đĩa (`persist-credentials: true`); (3) kể cả khi kích hoạt `workflow_dispatch` từ nhánh khác `main`, job vẫn được cấp token `contents: write` trước khi bước `Require main branch` dừng job. Trong `ci.yml`, job `build` chưa khai báo tường minh `permissions: contents: read` ở mức job và chưa tắt `persist-credentials`. | Tách `release.yml` thành 2 job theo nguyên tắc quyền tối thiểu từng job: `build` (`permissions: contents: read`, chặn nhánh khác `main` ngay bước 1 `Require main branch`, build + test + đóng gói bundle) và `release` (`needs: build`, `if: ${{ github.ref == 'refs/heads/main' }}`, `permissions: contents: write`, `timeout-minutes: 15`, chỉ tải bundle đã xác thực SHA-256 và gọi Release API). Đặt `persist-credentials: false` cho mọi bước `actions/checkout@v4` và khai báo rõ `permissions: contents: read` cho `jobs.build` của `ci.yml`. |
| **P2-03** | **MEDIUM** | `.github/workflows/ci.yml:62-64`<br>`.github/workflows/release.yml:59-61,84-88` | Chưa có chốt kiểm chứng cứng `VERSION == 0.1.0` (chỉ `version="$(cat VERSION)"` không loại `\r` và không so khớp `"0.1.0"`), chưa kiểm tra tên asset cố định `UlyxSpigot-0.1.0.jar`, chưa kiểm tra `HEAD == $GITHUB_SHA` trên đường release, và chưa có chốt chặn tường minh cấm đụng tag lịch sử `universespigot-1.21.11-hmm` cùng khuôn dạng `^ulyxspigot-0\.1\.0-[0-9a-f]{12,40}$`. | Thêm kiểm chứng cứng `version == "0.1.0"` ở bước `Package build info` của cả hai workflow; trong `Create GitHub Release`, kiểm tra lại `GITHUB_REF == refs/heads/main`, `RELEASE_VERSION == 0.1.0`, `RELEASE_JAR == UlyxSpigot-0.1.0.jar`, khớp tiền tố `GITHUB_SHA` với `short_sha`, cấm tuyệt đối `tag == "universespigot-1.21.11-hmm"` và bắt buộc khớp regex `^ulyxspigot-0\.1\.0-[0-9a-f]{12,40}$`. |
| **P2-04** | **MEDIUM** | `.github/workflows/ci.yml:46-53,64-65,82-91`<br>`.github/workflows/release.yml:61-62` | (1) **Mất idempotency khi rerun `ci.yml`:** `actions/upload-artifact@v4` tạo artifact bất biến trong phạm vi một `workflow run` (`run_id`). Do thiếu `overwrite: true` ở cả `Upload patch diagnostics on failure` và `Upload build artifact`, thao tác `gh run rerun` (`Re-run all jobs` / `Re-run failed jobs`) trong cùng `run_id` sẽ vấp `409 Conflict: an artifact with this name already exists on the workflow run`.<br>(2) **Thiếu file từng phần không làm fail `upload-artifact`:** `if-no-files-found: error` với 3 đường dẫn nhiều dòng chỉ báo lỗi khi **0/3** file khớp; nếu có `build-info.txt` nhưng thiếu `.jar` hoặc `.jar.sha256` (hoặc file rỗng `0 byte`), bước upload vẫn pass. Bước `Package build info` mới chỉ kiểm tra `test -s "$jar"`, chưa kiểm tra `test -s` cho `.sha256`, `build-info.txt`, `release-notes.md` và chưa chạy `sha256sum -c`. | Thêm `overwrite: true` cho mọi bước `actions/upload-artifact@v4` (giữ `if-no-files-found: error` cho artifact chính và `ignore` có chủ đích cho `.rej` khi build lỗi); bổ sung vòng lặp kiểm tra `[ -s "$required_file" ]` cho toàn bộ tệp bắt buộc cùng `sha256sum -c "${jar}.sha256"` ở cả lúc đóng gói lẫn trước khi tạo release. |
| **P2-05** | **LOW** | `.github/workflows/ci.yml:37-42,55-80`<br>`.github/workflows/release.yml:11-13,25-28,45-110` | (1) Các bước `run:` chưa bật đồng nhất `shell: bash` + `set -euo pipefail` (mặc định của GitHub Actions chỉ có `-eo pipefail`, thiếu `-u` bắt biến chưa định nghĩa).<br>(2) `release.yml:84-86` nội suy trực tiếp `${{ steps.meta.outputs.* }}` vào thân script bash thay vì truyền qua `env:`.<br>(3) `release.yml:12` dùng `group: release-main` tĩnh cho mọi nhánh: nếu có lượt `workflow_dispatch` thử từ nhánh khác `main` đúng lúc `main` đang có 1 run chạy + 1 run `pending`, lượt nhánh ngoài có thể chiếm/huỷ slot `pending` của `release-main`. | Bật `shell: bash` + `set -euo pipefail` cho toàn bộ bước `run:`; truyền `needs.build.outputs.*` qua `env:` (`RELEASE_VERSION`, `RELEASE_JAR`, `RELEASE_SHORT_SHA`); đổi `concurrency.group` của `release.yml` sang `release-${{ github.ref }}` (`cancel-in-progress: false`) để giữ hàng đợi tuần tự không huỷ trên `refs/heads/main` mà cô lập các nhánh khác. |
| **P2-06** | **LOW (Docs — chuyển S14)** | `README.md:30` vs `.github/workflows/ci.yml:4-7` | `README.md:30` mô tả *"Pushes and pull requests build and test on GitHub-hosted Ubuntu runners (`.github/workflows/ci.yml`)..."*, trong khi `.github/workflows/ci.yml:4-5` chỉ tự chạy `push:` trên `branches: [main]` (cùng `pull_request:` và `workflow_dispatch:`). | Không sửa `README.md` trong phạm vi S2. Chuyển đề xuất cho **S14** làm rõ câu chữ tại `README.md:30` thành *"Pushes to `main`, pull requests, and manual dispatches build and test..."* (giữ nguyên trigger hiện tại để không đốt phút runner trùng lặp cho mọi nhánh làm việc chưa mở PR). |

---

## 2. Bảng đối chiếu toàn bộ ràng buộc & hạng mục kiểm tra của Prompt 2

| Hạng mục kiểm tra | Trạng thái sau sửa | Bằng chứng (`file:line` trên `agent/p2-ci-release`) |
|---|---|---|
| Chỉ tạo release từ nhánh `main` (`push` hoặc `workflow_dispatch` từ `main`) | **ĐẠT (3 lớp bảo vệ)** | (1) `release.yml:26-32` (`Require main branch` chặn ngay đầu job `build`); (2) `release.yml:140` (`if: ${{ github.ref == 'refs/heads/main' }}` chặn ở mức job `release`); (3) `release.yml:158-161` (`[ "${GITHUB_REF:-}" != "refs/heads/main" ]` chặn cứng trong bash trước mọi lệnh gọi `gh`). |
| Tag theo commit dạng `ulyxspigot-0.1.0-<short-sha>` | **ĐẠT** | `release.yml:90,170-173`: `short_sha="$(git rev-parse --short=12 HEAD)"`, `tag="ulyxspigot-${RELEASE_VERSION}-${RELEASE_SHORT_SHA}"`, kiểm chứng regex `^ulyxspigot-0\.1\.0-[0-9a-f]{12,40}$` và tiền tố khớp `GITHUB_SHA` (`release.yml:166-169`). |
| Tên asset cố định `UlyxSpigot-0.1.0.jar` kèm `.sha256` và `build-info.txt` | **ĐẠT** | `ci.yml:83`, `release.yml:81,162-165,204`: ép cứng `RELEASE_JAR == "UlyxSpigot-0.1.0.jar"` và chỉ đính kèm đúng 3 tệp `"$RELEASE_JAR"`, `"${RELEASE_JAR}.sha256"`, `build-info.txt` vào `gh release create` (`release-notes.md` chỉ truyền qua `--notes-file`). |
| `VERSION` luôn là `0.1.0` | **ĐẠT** | `VERSION:1` = `0.1.0`; kiểm chứng cứng tại `ci.yml:79-82`, `release.yml:77-80` và `release.yml:162-165`. |
| Tuyệt đối không ghi đè release đã tồn tại, kể cả `universespigot-1.21.11-hmm` (đã có thì bỏ qua êm) | **ĐẠT** | `release.yml:171` cấm cứng `tag == "universespigot-1.21.11-hmm"`; `release.yml:183-201` gọi `gh api -i "repos/${GITHUB_REPOSITORY}/releases/tags/${tag}"`: `HTTP 200` → log & `exit 0` (bỏ qua êm); `HTTP 404` → `gh release create` không có `--clobber`; lỗi khác → `exit 1`. |
| Quyền `contents` tối thiểu từng job | **ĐẠT** | `ci.yml:9-10,21-22` (`jobs.build`: `contents: read`); `release.yml:8-9,19-20` (`jobs.build`: `contents: read`); `release.yml:143-144` (`jobs.release`: `contents: write`); mọi `actions/checkout@v4` đều đặt `persist-credentials: false` (`ci.yml:26-27`, `release.yml:36-37`). |
| Concurrency (CI huỷ lượt cũ, release xếp hàng không huỷ) | **ĐẠT** | `ci.yml:12-14`: `group: ci-${{ github.ref }}`, `cancel-in-progress: true`. `release.yml:11-13`: `group: release-${{ github.ref }}`, `cancel-in-progress: false`. |
| Timeout từng job | **ĐẠT** | `ci.yml:20` (`timeout-minutes: 60`), `release.yml:18` (`jobs.build`: `timeout-minutes: 60`), `release.yml:142` (`jobs.release`: `timeout-minutes: 15`). |
| `upload-artifact` khi thiếu file phải fail | **ĐẠT** | `ci.yml:96-101,115` và `release.yml:113-118,133`: kiểm tra `[ -s "$required_file" ]` cho từng file bắt buộc + `sha256sum -c` trước bước upload có `if-no-files-found: error`. |
| `release-notes` có commit đầy đủ và checksum | **ĐẠT** | `release.yml:101-112`: ghi đủ `Commit: ${GITHUB_SHA}` (40 hex, đã đối chiếu khớp `git rev-parse HEAD` tại `release.yml:86-89`), `SHA-256:` kèm nội dung `${jar}.sha256`, và `git log -1 --pretty=format:'%s%n%b'`. |
| Đường chạy lại workflow (rerun) giữ nguyên tính idempotent | **ĐẠT** | `ci.yml:62,116` & `release.yml:134` có `overwrite: true` tránh `409 Conflict` khi rerun cùng `run_id` (đã chứng minh thực tế bằng `run_attempt: 2` trên GitHub Actions); `release.yml:193-196` bỏ qua êm (`exit 0`) khi tag đã có release (`HTTP 200`). |

---

## 3. Diff tối thiểu đã sửa (`b654e3c..f4dad99`)

```diff
diff --git a/.github/workflows/ci.yml b/.github/workflows/ci.yml
index 35ecf23..5f7101e 100644
--- a/.github/workflows/ci.yml
+++ b/.github/workflows/ci.yml
@@ -18,9 +18,13 @@ jobs:
     name: Build and test
     runs-on: ubuntu-latest
     timeout-minutes: 60
+    permissions:
+      contents: read
     steps:
       - name: Checkout
         uses: actions/checkout@v4
+        with:
+          persist-credentials: false
 
       - name: Set up Java 21
         uses: actions/setup-java@v4
@@ -34,12 +38,17 @@ jobs:
           python-version: '3.12'
 
       - name: Install build tools
+        shell: bash
         run: |
+          set -euo pipefail
           sudo apt-get update -qq
           sudo apt-get install -y --no-install-recommends curl patch
 
       - name: Build
-        run: python3 build.py
+        shell: bash
+        run: |
+          set -euo pipefail
+          python3 build.py
 
       - name: Upload patch diagnostics on failure
         if: failure()
@@ -50,19 +59,29 @@ jobs:
             work/**/*.rej
             work/generated/net/minecraft/server/MinecraftServer.java
           if-no-files-found: ignore
+          overwrite: true
           retention-days: 7
 
       - name: Test
-        run: python3 test.py
+        shell: bash
+        run: |
+          set -euo pipefail
+          python3 test.py
 
       - name: Package build info
         id: meta
         shell: bash
         run: |
-          version="$(cat VERSION)"
+          set -euo pipefail
+          version="$(tr -d '\r\n' < VERSION)"
+          if [ "$version" != "0.1.0" ]; then
+            echo "::error::VERSION must stay fixed at 0.1.0 (got '$version')"
+            exit 1
+          fi
           jar="UlyxSpigot-${version}.jar"
           test -s "$jar"
           sha256sum "$jar" > "${jar}.sha256"
+          sha256sum -c "${jar}.sha256"
           short_sha="$(git rev-parse --short=12 HEAD)"
           {
             echo "project=UlyxSpigot"
@@ -74,6 +93,12 @@ jobs:
             sha256sum "$jar" | awk '{print "jar_sha256="$1}'
             echo "built_utc=$(date -u +%Y-%m-%dT%H:%M:%SZ)"
           } > build-info.txt
+          for required_file in "$jar" "${jar}.sha256" build-info.txt; do
+            if [ ! -s "$required_file" ]; then
+              echo "::error::Required artifact file missing or empty: $required_file"
+              exit 1
+            fi
+          done
           echo "version=$version" >> "$GITHUB_OUTPUT"
           echo "jar=$jar" >> "$GITHUB_OUTPUT"
           echo "short_sha=$short_sha" >> "$GITHUB_OUTPUT"
@@ -88,4 +113,5 @@ jobs:
             ${{ steps.meta.outputs.jar }}.sha256
             build-info.txt
           if-no-files-found: error
+          overwrite: true
           retention-days: 30
diff --git a/.github/workflows/release.yml b/.github/workflows/release.yml
index 4fdcfa9..8fcac6c 100644
--- a/.github/workflows/release.yml
+++ b/.github/workflows/release.yml
@@ -9,26 +9,33 @@ permissions:
   contents: read
 
 concurrency:
-  group: release-main
+  group: release-${{ github.ref }}
   cancel-in-progress: false
 
 jobs:
-  release:
-    name: Build, test and release
+  build:
+    name: Build and test
     runs-on: ubuntu-latest
     timeout-minutes: 60
     permissions:
-      contents: write
+      contents: read
+    outputs:
+      version: ${{ steps.meta.outputs.version }}
+      jar: ${{ steps.meta.outputs.jar }}
+      short_sha: ${{ steps.meta.outputs.short_sha }}
     steps:
       - name: Require main branch
         if: ${{ github.ref != 'refs/heads/main' }}
         shell: bash
         run: |
+          set -euo pipefail
           echo "::error::Release workflow must run from main"
           exit 1
 
       - name: Checkout
         uses: actions/checkout@v4
+        with:
+          persist-credentials: false
 
       - name: Set up Java 21
         uses: actions/setup-java@v4
@@ -42,24 +49,43 @@ jobs:
           python-version: '3.12'
 
       - name: Install build tools
+        shell: bash
         run: |
+          set -euo pipefail
           sudo apt-get update -qq
           sudo apt-get install -y --no-install-recommends curl patch
 
       - name: Build
-        run: python3 build.py
+        shell: bash
+        run: |
+          set -euo pipefail
+          python3 build.py
 
       - name: Test
-        run: python3 test.py
+        shell: bash
+        run: |
+          set -euo pipefail
+          python3 test.py
 
       - name: Package build info
         id: meta
         shell: bash
         run: |
-          version="$(cat VERSION)"
+          set -euo pipefail
+          version="$(tr -d '\r\n' < VERSION)"
+          if [ "$version" != "0.1.0" ]; then
+            echo "::error::VERSION must stay fixed at 0.1.0 (got '$version')"
+            exit 1
+          fi
           jar="UlyxSpigot-${version}.jar"
           test -s "$jar"
           sha256sum "$jar" > "${jar}.sha256"
+          sha256sum -c "${jar}.sha256"
+          head_sha="$(git rev-parse HEAD)"
+          if [ "$head_sha" != "$GITHUB_SHA" ]; then
+            echo "::error::Checked-out HEAD ($head_sha) does not match GITHUB_SHA ($GITHUB_SHA)"
+            exit 1
+          fi
           short_sha="$(git rev-parse --short=12 HEAD)"
           {
             echo "project=UlyxSpigot"
@@ -71,39 +97,112 @@ jobs:
             sha256sum "$jar" | awk '{print "jar_sha256="$1}'
             echo "built_utc=$(date -u +%Y-%m-%dT%H:%M:%SZ)"
           } > build-info.txt
-          echo "version=$version" >> "$GITHUB_OUTPUT"
-          echo "jar=$jar" >> "$GITHUB_OUTPUT"
-          echo "short_sha=$short_sha" >> "$GITHUB_OUTPUT"
-          cat build-info.txt
-
-      - name: Create GitHub Release
-        env:
-          GH_TOKEN: ${{ secrets.GITHUB_TOKEN }}
-        shell: bash
-        run: |
-          version="${{ steps.meta.outputs.version }}"
-          jar="${{ steps.meta.outputs.jar }}"
-          short_sha="${{ steps.meta.outputs.short_sha }}"
-          tag="ulyxspigot-${version}-${short_sha}"
-          title="UlyxSpigot ${version} (${short_sha})"
           {
             echo "UlyxSpigot ${version} build ${short_sha}."
             echo
             echo "Commit: ${GITHUB_SHA}"
             echo "The version label stays fixed at ${version}; identify this build by the commit above."
             echo
             echo "SHA-256:"
             cat "${jar}.sha256"
             echo
             echo "Changes in this commit:"
             git log -1 --pretty=format:'%s%n%b'
             echo
           } > release-notes.md
-          if gh release view "$tag" --repo "$GITHUB_REPOSITORY" >/dev/null 2>&1; then
-            echo "Release $tag already exists; not overwriting it."
+          for required_file in "$jar" "${jar}.sha256" build-info.txt release-notes.md; do
+            if [ ! -s "$required_file" ]; then
+              echo "::error::Required release file missing or empty: $required_file"
+              exit 1
+            fi
+          done
+          echo "version=$version" >> "$GITHUB_OUTPUT"
+          echo "jar=$jar" >> "$GITHUB_OUTPUT"
+          echo "short_sha=$short_sha" >> "$GITHUB_OUTPUT"
+          cat build-info.txt
+
+      - name: Upload verified release bundle
+        uses: actions/upload-artifact@v4
+        with:
+          name: release-bundle-${{ github.run_id }}
+          path: |
+            ${{ steps.meta.outputs.jar }}
+            ${{ steps.meta.outputs.jar }}.sha256
+            build-info.txt
+            release-notes.md
+          if-no-files-found: error
+          overwrite: true
+          retention-days: 5
+
+  release:
+    name: Publish GitHub Release
+    needs: build
+    if: ${{ github.ref == 'refs/heads/main' }}
+    runs-on: ubuntu-latest
+    timeout-minutes: 15
+    permissions:
+      contents: write
+    steps:
+      - name: Download verified release bundle
+        uses: actions/download-artifact@v4
+        with:
+          name: release-bundle-${{ github.run_id }}
+
+      - name: Create GitHub Release
+        env:
+          GH_TOKEN: ${{ secrets.GITHUB_TOKEN }}
+          RELEASE_VERSION: ${{ needs.build.outputs.version }}
+          RELEASE_JAR: ${{ needs.build.outputs.jar }}
+          RELEASE_SHORT_SHA: ${{ needs.build.outputs.short_sha }}
+        shell: bash
+        run: |
+          set -euo pipefail
+          if [ "${GITHUB_REF:-}" != "refs/heads/main" ]; then
+            echo "::error::Release workflow must run from refs/heads/main (got '${GITHUB_REF:-}')"
+            exit 1
+          fi
+          if [ "$RELEASE_VERSION" != "0.1.0" ] || [ "$RELEASE_JAR" != "UlyxSpigot-0.1.0.jar" ]; then
+            echo "::error::Invalid release metadata: version='$RELEASE_VERSION', jar='$RELEASE_JAR'"
+            exit 1
+          fi
+          if [[ ! "${GITHUB_SHA:-}" =~ ^[0-9a-f]{40}$ ]] || [[ "${GITHUB_SHA}" != "${RELEASE_SHORT_SHA}"* ]]; then
+            echo "::error::Commit mismatch between GITHUB_SHA ('${GITHUB_SHA:-}') and short_sha ('$RELEASE_SHORT_SHA')"
+            exit 1
+          fi
+          tag="ulyxspigot-${RELEASE_VERSION}-${RELEASE_SHORT_SHA}"
+          if [ "$tag" = "universespigot-1.21.11-hmm" ] || [[ ! "$tag" =~ ^ulyxspigot-0\.1\.0-[0-9a-f]{12,40}$ ]]; then
+            echo "::error::Refusing invalid or protected release tag '$tag'"
+            exit 1
+          fi
+          for required_file in "$RELEASE_JAR" "${RELEASE_JAR}.sha256" build-info.txt release-notes.md; do
+            if [ ! -s "$required_file" ]; then
+              echo "::error::Missing or empty release file: $required_file"
+              exit 1
+            fi
+          done
+          sha256sum -c "${RELEASE_JAR}.sha256"
+
+          api_err="$(mktemp)"
+          trap 'rm -f "$api_err"' EXIT
+          if api_out="$(gh api -i "repos/${GITHUB_REPOSITORY}/releases/tags/${tag}" 2>"$api_err")"; then
+            api_rc=0
+          else
+            api_rc=$?
+          fi
+          http_code="$(printf '%s\n' "$api_out" | awk 'NR==1 && /^HTTP\/[0-9.]+ [0-9]{3}/ {gsub(/\r/, "", $2); print $2}')"
+          if [ "$api_rc" -eq 0 ] && [ "$http_code" = "200" ]; then
+            echo "Release $tag already exists (HTTP 200); not overwriting it."
             exit 0
           fi
-          gh release create "$tag" "$jar" "${jar}.sha256" build-info.txt \
+          if [ "$http_code" != "404" ]; then
+            cat "$api_err" >&2 || true
+            echo "::error::Failed to check release existence for '$tag' (exit=$api_rc, http=${http_code:-none})"
+            exit 1
+          fi
+
+          title="UlyxSpigot ${RELEASE_VERSION} (${RELEASE_SHORT_SHA})"
+          gh release create "$tag" "$RELEASE_JAR" "${RELEASE_JAR}.sha256" build-info.txt \
             --repo "$GITHUB_REPOSITORY" \
             --title "$title" \
             --notes-file release-notes.md \
```

---

## 4. Bằng chứng kiểm chứng thực nghiệm

### 4.1. Unit test kịch bản shell & cấu trúc YAML (11/11 kịch bản PASS)

Đã kiểm tra cú pháp/cấu trúc YAML bằng `PyYAML` và chạy thực tế đoạn script `Create GitHub Release` trên `Git Bash` với `gh` giả lập cho cả 11 trường hợp biên:
- `non-main-ref` (`refs/heads/agent/p2-ci-release`) → `rc=1`, `created=False`
- `wrong-version` (`0.1.1`) → `rc=1`, `created=False`
- `wrong-jar` (`UlyxSpigot-0.1.1.jar`) → `rc=1`, `created=False`
- `sha-mismatch` (`short_sha` lệch tiền tố `GITHUB_SHA`) → `rc=1`, `created=False`
- `missing-build-info` (thiếu 1 trong các file bắt buộc) → `rc=1`, `created=False`
- `corrupt-jar` (`sha256sum -c` không khớp) → `rc=1`, `created=False`
- `existing-200` (`HTTP/2.0 200 OK`) → `rc=0`, `created=False` (idempotent skip)
- `api-503` (`HTTP/2.0 503 Service Unavailable`) → `rc=1`, `created=False` (không rơi xuống `gh release create`)
- `api-429` (`HTTP/2.0 429 Too Many Requests`) → `rc=1`, `created=False`
- `network-error` (rỗng stdout, mất kết nối) → `rc=1`, `created=False`
- `new-release-404` (`HTTP/2.0 404 Not Found`) → `rc=0`, `created=True` (gọi đúng `gh release create ulyxspigot-0.1.0-b654e3cf0867 UlyxSpigot-0.1.0.jar UlyxSpigot-0.1.0.jar.sha256 build-info.txt`, không có `--clobber`)

### 4.2. Kiểm chứng `ci.yml` + Rerun Idempotency trên GitHub Actions (`agent/p2-ci-release`)

- **Workflow:** `CI` (`.github/workflows/ci.yml`), nhánh `agent/p2-ci-release`, commit `f4dad9949f5b87e017fe72c62eb6c5d2fb316266`
- **Run URL:** https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51850948433
- **Lượt chạy đầu (`run_attempt: 1`, job `160303412635`):** `conclusion: success` (`1m38s`).
  - Trích log bước `Package build info`:
    ```text
    UlyxSpigot-0.1.0.jar: OK
    project=UlyxSpigot
    version=0.1.0
    commit=f4dad9949f5b87e017fe72c62eb6c5d2fb316266
    short_commit=f4dad9949f5b
    jar_sha256=22dab4e5cbb81544bbe8d89c547c70405e54a47fee34451484486950844961b5
    built_utc=2026-12-25T21:33:05Z
    ```
  - Artifact tạo ra ở `run_attempt: 1`: `UlyxSpigot-0.1.0-f4dad9949f5b` (ID `17874170791`, `58,572,004` bytes).
- **Lượt chạy lại (`gh run rerun 51850948433` → `run_attempt: 2`, job `160304441631`):** `conclusion: success` (`2m06s`).
  - `Upload build artifact` thay thế sạch artifact cùng tên trong cùng `run_id` thành ID `17873971677` (`58,572,037` bytes, tạo lúc `2026-12-25T21:36:18Z`), chứng minh thực tế không còn lỗi `409 Conflict` khi rerun.

### 4.3. Kiểm chứng `release.yml` bị chặn trên nhánh khác `main` (`agent/p2-ci-release`)

- **Lệnh kích hoạt:** `gh workflow run release.yml --ref agent/p2-ci-release --repo HardestCockEver/UlyxSpigot`
- **Run URL:** https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51850952425
- **Kết quả:** `conclusion: failure` (**BỊ CHẶN ĐÚNG KỲ VỌNG** trong 5 giây):
  - Job 1 `Build and test` (`160303421079`, chỉ có quyền `contents: read`): **FAIL** ngay tại bước 2 `Require main branch`:
    ```text
    ##[error]Release workflow must run from main
    ##[error]Process completed with exit code 1.
    ```
    Toàn bộ các bước `Checkout`, `Build`, `Test`, `Package build info`, `Upload verified release bundle` đều `skipped`.
  - Job 2 `Publish GitHub Release` (`160303554855`, job duy nhất có `contents: write`): **`skipped`** (`steps: []`, `0s`, không khởi tạo runner và không cấp `GITHUB_TOKEN` quyền ghi).
- **Đối chiếu danh sách release & Git tags sau thử nghiệm (`gh release list` & `git ls-remote --tags origin`):**
  Giữ nguyên chính xác 6 release đã có trước thử nghiệm, **0 tag/release mới phát sinh**, và release tham chiếu lịch sử `universespigot-1.21.11-hmm` hoàn toàn nguyên vẹn:
  - `ulyxspigot-0.1.0-b654e3cf0867` (`Latest`, `2026-12-25T20:22:13Z`)
  - `ulyxspigot-0.1.0-8d4b2572de6d` (`2026-12-25T20:18:50Z`)
  - `ulyxspigot-0.1.0-ef6f11ed3779` (`2026-12-25T20:13:16Z`)
  - `ulyxspigot-0.1.0-1a94ec81117f` (`2026-12-25T20:09:21Z`)
  - `ulyxspigot-0.1.0-21e51886a8b5` (`2026-12-25T20:04:08Z`)
  - `universespigot-1.21.11-hmm` (`2026-12-25T18:59:47Z`)

---

## 5. Ghi chú & đề xuất bàn giao cho S14 (không chỉnh sửa ngoài phạm vi S2)

1. **`README.md:30` (bàn giao S14):** Đề xuất chỉnh câu mở đầu mục *GitHub Actions, releases and KingHost* từ *"Pushes and pull requests build and test..."* thành *"Pushes to `main`, pull requests, and manual dispatches build and test..."* để khớp chính xác với trigger `on.push.branches: [main]` trong `.github/workflows/ci.yml:4-5`.
2. **Lưu ý bảo trì runner trong tương lai (thông tin, không chặn hiện tại):** GitHub Actions hiện phát annotation cảnh báo sớm trên runner về lộ trình chuyển Node 20 → Node 24 của official actions và khuyến nghị nâng `actions/setup-java@v4` lên `actions/setup-java@v5`. Khi nâng cấp sau này nên thực hiện đồng bộ trên cả 3 tệp `ci.yml`, `release.yml`, và `kinghost-test.yml`.
