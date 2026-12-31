# PocketPi

Trợ lý AI trong điện thoại Android: cần thì mở lên, kêu nó làm, xong thì cất. Giống agent trên máy tính, nhưng nằm trong túi.

App là lớp vỏ Android bọc quanh agent [Pi](https://www.npmjs.com/package/@earendil-works/pi-coding-agent), chạy trong Debian có sẵn Python, Node và Git. Không cần root. Dự án dùng cá nhân.

**Nguyên tắc:** một ô chat, một agent. Không chạy nền 24/7, không biến thành bộ IDE.

## Bắt đầu

Cần Linux, JDK 17 trở lên, Node 22.19 trở lên, `uv`, và APK 0.7 đặt tại `releases/PocketPi-0.7.apk`.

```sh
scripts/setup-toolchain.sh   # tải Kotlin và Android build-tools, một lần
scripts/fetch-runtime.sh     # lấy Debian và model giọng nói từ APK, một lần
scripts/setup-robolectric.sh # tải công cụ test Android, một lần
scripts/test.sh              # chạy mọi test
scripts/build.sh --check     # biên dịch thử, không ký
```

## Thư mục

| Đường dẫn | Nội dung |
|---|---|
| `app/src/` | Code Android (Kotlin) |
| `app/assets/ui/` | Giao diện, script khởi động Pi, bước xác nhận lệnh |
| `app/assets/voice/` | Giấy phép và model nhận giọng nói |
| `tests/` | Test và âm thanh mẫu |
| `scripts/` | Build, test, lấy runtime |
| `docs/` | Tài liệu |
| `releases/` | APK và source gốc, không đưa vào git |

## Tài liệu

- [Quyết định đã chốt](docs/quyet-dinh.md): app là gì, không là gì
- [Hướng dẫn sử dụng](docs/huong-dan-su-dung.md)
- [Kiến trúc](docs/kien-truc.md): app hoạt động thế nào, sửa gì ở đâu
- [Phát triển](docs/phat-trien.md): build, test, khóa ký
- [Nghiệm thu trên điện thoại](docs/nghiem-thu-android.md)
- [Tồn đọng](docs/ton-dong.md): lỗi và giới hạn đã biết
- [Lộ trình](docs/lo-trinh.md): việc sẽ làm
- [Kế hoạch tách Main.kt](docs/ke-hoach-tach-main.md): đã xong, chờ thử trên điện thoại
- [Lịch sử thay đổi](docs/lich-su-thay-doi.md)
- [README gốc của bản 0.7](docs/luu-tru/README-0.7.md)
