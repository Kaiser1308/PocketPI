# Kiến trúc

```
WebView (app.js)
   │ Native.post({a: ...})        ▲ receive({type, v})
   ▼                              │
Main.kt ─ nhận lệnh từ giao diện, chia cho các tệp bên dưới
   │ stdin                        ▲ stdout, JSON từng dòng
   ▼                              │
PRoot → Debian → start → node Pi --mode rpc ──HTTPS──► API AI
                            └─ read, write, edit, bash
```

## Sửa gì ở đâu
| Muốn sửa | Tệp |
|---|---|
| Giao diện | `app/assets/ui/index.html`, `app.css`, `app.js` |
| Lệnh từ giao diện (`Bridge`), vòng đời màn hình | `app/src/Main.kt` |
| Chuẩn bị, chạy, dừng, giữ tiến trình Pi, hộp xác nhận | `app/src/PiProcess.kt` |
| Tùy chọn, API key, hồ sơ, AGENTS.md và skills | `app/src/Settings.kt` |
| Danh sách phiên, đọc lịch sử chat | `app/src/History.kt` |
| Tệp trong `/work`, nhập và xuất | `app/src/Workspace.kt` |
| Thư mục Android đã cấp quyền | `app/src/Folders.kt` |
| Thông tin mạng Android, chia sẻ cho Pi | `app/src/Network.kt` |
| Cài gói Debian giúp Pi | `app/assets/ui/pocket-install` |
| Sao lưu, phục hồi | `app/src/Backup.kt` |
| Thông báo khi đang chạy | `app/src/Runner.kt` |
| Cài Debian, kiểm tra thành phần | `app/src/Runtime.kt` |
| Ghi âm | `app/src/Voice.kt` |
| Nhận dạng giọng nói | `app/assets/ui/asr.js` |
| Lời nhắc hệ thống, tham số chạy Pi | `app/assets/ui/start` |
| Hỏi trước khi chạy lệnh | `app/assets/ui/approve.mjs` và `approve()` trong `PiProcess.kt` |
| Nhận API key, giữ nó khỏi tiến trình con | `app/assets/ui/guard2.cjs` |
| Quyền Android, phiên bản | `app/AndroidManifest.xml` |

Các tệp Kotlin này là hàm mở rộng của `Main` (`fun Main.xxx`). Biến dùng chung như `busy`, `proc`, `idle` khai báo trong `Main.kt`. `retire()` và `launch()` phải cùng khóa trên `Main` khi đụng tới `idle`.

`marked`, `purify` và `lucide` trong `app/assets/ui/` là thư viện đóng gói sẵn, không sửa tay.

## Một lượt chat
1. `app.js` gửi `send`, `Bridge.post` gọi `launch(msg)`.
2. `launch` cài Debian nếu thiếu, chép `start`, `guard2.cjs`, `approve.mjs`, `pocket-install` vào `/opt/pocket`, ghi `models.json` và DNS, rồi chạy PRoot.
3. Key đi qua dòng stdin đầu tiên, xem [Đường đi của API key](#đường-đi-của-api-key). `start` rồi `exec` Node.
4. App gửi `get_state`, kiểm tra đúng model và chờ `POCKET_GATE_READY` để chắc bước xác nhận đã nạp, rồi mới gửi `prompt`.
5. Pi gọi API và công cụ. App đổi sự kiện của Pi thành `delta`, `tool`, `result`, `answer` cho giao diện.
6. Gặp `agent_settled`, app lấy thống kê, quét `/work` tìm tệp mới rồi gửi `run`.

`start` được chép vào Debian với tên `start2`.

## Dừng tiến trình
Đóng stdin trước, chờ tối đa 3 giây, rồi gửi **SIGABRT**. Kết quả thử với PRoot 5.4 trên máy tính, khi SIGQUIT bị chặn như lúc chạy từ Java:

| Tín hiệu | PRoot | Tiến trình con |
|---|---|---|
| SIGABRT | thoát | dọn sạch |
| SIGQUIT (0.7) | không nhận | còn chạy |
| SIGTERM rồi SIGKILL (0.8 gốc) | thoát | còn chạy |

Chưa thử trên điện thoại. Việc mới phải chờ tiến trình cũ thoát (`awaitRetired`).

## Thông tin mạng
`PocketNetwork.snapshot` đọc từ Android, không quét mạng. Mặc định chỉ hiện trong app. Khi được phép, app ghi `/tmp/pocket-network.json` trước mỗi lượt chat và báo cho Pi qua `NETWORK_BRIDGE=1`. Tắt quyền thì tệp bị xóa, nhưng thông tin đã gửi trong hội thoại cũ vẫn còn.

## Cài Debian
`base.gz` là định dạng riêng, đọc tuần tự: loại, tên, kích thước, nội dung. `Debian.install` ghi vào `stage`, bỏ qua khối 64 KiB đã đúng, kiểm tra thành phần rồi mới đổi tên thành `debian`. Bị ngắt giữa chừng thì bản đang dùng không bị ảnh hưởng.

## Dữ liệu
Tính từ `filesDir` của app:

| Đường dẫn | Nội dung |
|---|---|
| `debian/` | Hệ thống Debian |
| `debian/work/` | `/work`, dùng chung mọi phiên |
| `debian/root/<phiên>.jsonl` | Hội thoại, do Pi ghi |
| `debian/root/.pocket-v2/` | Cấu hình và skills của Pi |
| `run-<phiên>-<thời điểm>.json` | Thống kê từng lượt |
| `stage/`, `restore-*/`, `previous-*/` | Bản cài dở, bản đang phục hồi, bản cũ |

API key nằm trong SharedPreferences, mã hóa AES-GCM bằng khóa của Android Keystore. Không chọn lưu thì key chỉ ở trong RAM của app.

## Đường đi của API key
1. App ghi key vào dòng stdin đầu tiên. `start` đọc bằng biến shell, **không export**, rồi chuyển qua fd 3.
2. `guard2.cjs` đọc fd 3 rồi đóng ngay, gán vào `process.env` lúc chạy. Nhờ vậy key không có trong `/proc/<pid>/environ`. Nó cũng bỏ key khỏi mọi tiến trình con.
3. `models.json` của máy chủ riêng chỉ ghi `$POCKET_KEY`. Phải có dấu `$`, nếu không Pi gửi nguyên chữ `POCKET_KEY` làm key.
4. `read` chạy không cần hỏi, nên `approve.mjs` chặn nó đọc `/proc`, `/dev`, `/sys`, kể cả qua symlink. Tắt hỏi trước thì `approve.mjs` không được nạp, chỉ còn bước 1 và 2.

## Ranh giới bảo mật
PRoot **không phải sandbox**. Mọi lệnh Pi chạy có cùng quyền với app. Lớp bảo vệ chính là hộp xác nhận, và nó chỉ hỏi ở mức công cụ, không thấy từng thao tác bên trong script.
