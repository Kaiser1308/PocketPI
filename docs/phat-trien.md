# Phát triển

## Build
```sh
scripts/build.sh --check                              # chỉ biên dịch
KS=khoa.p12 KSPASS=tep-mat-khau scripts/build.sh      # APK có ký, nằm trong out/
```
Thêm `--preview` để tạo bản thử `vn.pocketpi.lab.preview`: cài song song với app đang dùng, dữ liệu tách riêng, cần thêm 900 MB. Nó đổi tên gói trong manifest và `targetPackage` trong `res/xml/shortcuts.xml`; thành phần mới chỉ cần khai báo dạng `.Tên`. Không có lớp `R`: lấy id tài nguyên bằng `getIdentifier`.

Lần đầu chạy `scripts/setup-toolchain.sh` rồi `scripts/setup-ssh.sh`. Bộ công cụ nằm ở `~/.local/share/pocketpi-toolchain`. Đổi bằng biến `TOOLCHAIN`, hoặc riêng từng biến `TOOLS`, `ANDROID_JAR`, `KOTLIN`.

`app/lib`, `base.gz` và model giọng nói quá lớn nên không đưa vào git. `scripts/fetch-runtime.sh [đường-dẫn-apk]` lấy lại chúng từ APK.

## Khóa ký
Khóa của bản phát hành 0.7 **không có** trong source. APK ký bằng khóa khác không cài đè lên bản đó được. Nếu xin lại được `dev.p12` và mật khẩu của bản cũ thì dùng chúng. Nếu không, tạo khóa riêng một lần, rồi dùng mãi:

```sh
mkdir -p keys && chmod 700 keys
(umask 077; openssl rand -hex 24 > keys/password)
keytool -genkeypair -keystore keys/pocketpi.p12 -alias pocket -keyalg RSA -keysize 3072 \
  -validity 10000 -storepass:file keys/password -dname 'CN=PocketPi personal'
```
`keys/` không vào git. **Sao lưu nó ra nơi khác**: mất khóa là không cập nhật đè được nữa.

## Test
`scripts/test.sh` chạy song song, log ở `out/log/`.

| Bộ | Kiểm tra |
|---|---|
| `ui` | Giao diện trong Chromium, cầu nối Android giả lập |
| `voice` | TinyASR thật với hai mẫu âm thanh |
| `talk` | Bảng nói: giữ, vuốt, chạm, hủy, đếm ngược, máy bận, màn hình nhỏ |
| `rpc` | Pi thật với API giả lập: chat, gọi tool, mở lại phiên |
| `warm` | Dùng lại tiến trình Pi |
| `deny` | Từ chối lệnh thì lệnh không chạy |
| `key` | API key tới được API nhưng không lọt vào tool, hội thoại hay `/proc` |
| `ssh` | `Ssh.kt` với server SSH thật, trên mã đã qua R8: mật khẩu, khóa, vân tay, tệp, Dừng |
| `ssh_tool` | Pi thật gọi công cụ `ssh`, app giả trả lời |
| `install` | `pocket-install` với `apt-get` giả |
| `main` | Code Android qua Robolectric, với PRoot giả |
| `goal` | Luật, bộ chấm của mục tiêu và phân loại lệnh chỉ đọc, biên dịch không có Android |
| `runtime` | Cài Debian: thiếu chỗ, ngắt, sửa khối hỏng, cài tiếp |

Trong bộ `main`, `tests/TestGoals.kt` thử lưu và chấm mục tiêu trên SQLite thật và so trực tiếp, không dùng mốc. `tests/TestGoalRun.kt` thử điều phối lượt của mục tiêu với Pi giả: `tests/fake_proot.py` chọn tình huống theo lời giao việc (`retry`, `twice`, `late`, `stats none`, `lost`…). `tests/TestSurvey.kt` thử lượt khảo sát: Pi giả làm theo kịch bản trong `survey.json`, server SSH giả chạy lệnh thật bằng shell của máy này, nên kịch bản chỉ được dùng lệnh vô hại.

Bộ `main` cần chạy `scripts/setup-robolectric.sh` một lần. Nó bấm từng chức năng qua `Bridge`, ghi lại mọi thứ app phát ra rồi so với `tests/golden/`. Chạy riêng một test: `scripts/test-main.sh chat`. Khi cố ý đổi hành vi, ghi lại mốc bằng `GOLDEN=write scripts/test-main.sh` và **đọc kỹ `git diff tests/golden`** trước khi commit.

Đo hiệu năng: `tests/bench/app.sh` và `tests/bench/pi.py`, xem [Hiệu năng](hieu-nang.md). Thêm thư viện nạp lớp theo tên thì khai báo trong `scripts/r8.pro`.

**Chưa kiểm được trên máy tính** (xem [nghiệm thu trên điện thoại](nghiem-thu-android.md))**:** PRoot thật, Keystore, ghi âm, cài Debian qua giao diện, Android tự đóng app. Phần này phải thử trên điện thoại.

## Kiểm tra dọn code không đổi hành vi
Nếu sửa code Kotlin, bộ `main` phải xanh mà không ghi lại mốc. Nếu chỉ di chuyển tệp, `classes.dex` phải giữ nguyên mã băm. Mã băm của bản 0.7 phát hành, trước khi tách `Main.kt`:

```
8e84d125383e9d81df1e46e98ea3cf3ac1f65906c01a29f0c27f8f3e78df7a91
```

Từ khi `build.sh` dùng R8 (0.10), mã băm này không tạo lại được. So mã băm trước và sau bằng cùng một `build.sh`.

## Ra bản mới
1. Tăng `versionCode` và `versionName` trong `app/AndroidManifest.xml`, sửa số phiên bản trong `app.js`.
2. Ghi vào [Lịch sử thay đổi](lich-su-thay-doi.md).
3. Chạy test, build, cài thử lên điện thoại.
