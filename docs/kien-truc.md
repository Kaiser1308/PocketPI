# Kiến trúc

```
WebView (app.js)
   │ Native.post({a: ...})        ▲ receive({type, v})
   ▼                              │
Main.kt ─ phiên, key, tệp, xác nhận, vòng đời tiến trình
   │ stdin                        ▲ stdout, JSON từng dòng
   ▼                              │
PRoot → Debian → start → node Pi --mode rpc ──HTTPS──► API AI
                            └─ read, write, edit, bash
```

## Sửa gì ở đâu
| Muốn sửa | Tệp |
|---|---|
| Giao diện | `app/assets/ui/index.html`, `app.css`, `app.js` |
| Phiên, cài đặt, tệp, sao lưu, chạy Pi | `app/src/Main.kt` |
| Cài Debian, kiểm tra thành phần | `app/src/Runtime.kt` |
| Ghi âm | `app/src/Voice.kt` |
| Nhận dạng giọng nói | `app/assets/ui/asr.js` |
| Lời nhắc hệ thống, tham số chạy Pi | `app/assets/ui/start` |
| Hỏi trước khi chạy lệnh | `app/assets/ui/approve.mjs` và `approve()` trong `Main.kt` |
| Bỏ API key khỏi tiến trình con | `app/assets/ui/guard2.cjs` |
| Quyền Android, phiên bản | `app/AndroidManifest.xml` |

`marked`, `purify` và `lucide` trong `app/assets/ui/` là thư viện đóng gói sẵn, không sửa tay.

## Một lượt chat
1. `app.js` gửi `send`, `Bridge.post` gọi `launch(msg)`.
2. `launch` cài Debian nếu thiếu, chép `start`, `guard2.cjs`, `approve.mjs` vào `/opt/pocket`, ghi `models.json` và DNS, rồi chạy PRoot.
3. Key đi qua dòng stdin đầu tiên. `start` đọc key, đặt vào biến môi trường rồi `exec` Node.
4. App gửi `get_state`, kiểm tra đúng model và chờ `POCKET_GATE_READY` để chắc bước xác nhận đã nạp, rồi mới gửi `prompt`.
5. Pi gọi API và công cụ. App đổi sự kiện của Pi thành `delta`, `tool`, `result`, `answer` cho giao diện.
6. Gặp `agent_settled`, app lấy thống kê, quét `/work` tìm tệp mới rồi gửi `run`.

`start` được chép vào Debian với tên `start2`.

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

## Ranh giới bảo mật
PRoot **không phải sandbox**. Mọi lệnh Pi chạy có cùng quyền với app. Lớp bảo vệ chính là hộp xác nhận, và nó chỉ hỏi ở mức công cụ, không thấy từng thao tác bên trong script.
