# Phát triển

## Build
```sh
scripts/build.sh --check                              # chỉ biên dịch
KS=khoa.p12 KSPASS=tep-mat-khau scripts/build.sh      # APK có ký, nằm trong out/
```
Bộ công cụ nằm ở `~/.local/share/pocketpi-toolchain`. Đổi bằng biến `TOOLCHAIN`, hoặc riêng từng biến `TOOLS`, `ANDROID_JAR`, `KOTLIN`.

`app/lib`, `base.gz` và model giọng nói quá lớn nên không đưa vào git. `scripts/fetch-runtime.sh [đường-dẫn-apk]` lấy lại chúng từ APK.

## Khóa ký
Khóa của bản phát hành 0.7 **không có** trong source. APK ký bằng khóa khác không cài đè lên bản đó được. Tạo khóa riêng một lần, rồi dùng mãi:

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
| `rpc` | Pi thật với API giả lập: chat, gọi tool, mở lại phiên |
| `warm` | Dùng lại tiến trình Pi |
| `deny` | Từ chối lệnh thì lệnh không chạy |
| `runtime` | Cài Debian: thiếu chỗ, ngắt, sửa khối hỏng, cài tiếp |

**Chưa có test tự động cho `Main.kt` và `Voice.kt`.** Test chạy trên máy tính, không qua PRoot. Thay đổi ở hai tệp này phải thử trên điện thoại.

## Kiểm tra dọn code không đổi hành vi
Nếu chỉ di chuyển tệp, `classes.dex` phải giữ nguyên mã băm. Mốc bản 0.7:

```
8e84d125383e9d81df1e46e98ea3cf3ac1f65906c01a29f0c27f8f3e78df7a91
```

## Ra bản mới
1. Tăng `versionCode` và `versionName` trong `app/AndroidManifest.xml`, sửa số phiên bản trong `app.js`.
2. Ghi vào [Lịch sử thay đổi](lich-su-thay-doi.md).
3. Chạy test, build, cài thử lên điện thoại.
