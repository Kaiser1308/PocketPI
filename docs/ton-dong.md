# Tồn đọng

Lỗi và giới hạn của bản 0.7. Chưa mục nào được sửa.

| Mã | Mức | Vấn đề | Vị trí | Cách kiểm tra |
|---|---|---|---|---|
| T1 | Cao | Pi đọc được API key | `start`, `approve.mjs:3` | Đã tái hiện bằng key giả |
| T2 | Vừa | Android hủy màn hình chính thì tác vụ dừng | `onDestroy` trong `Main.kt` | Đọc code |
| T3 | Vừa | Hộp xác nhận cắt lệnh dài | `approve` trong `PiProcess.kt` | Đọc code |
| T4 | Vừa | `Voice.kt`, Keystore và PRoot thật chưa có test tự động | | |
| T5 | Vừa | Không có khóa ký gốc | | Không thấy trên máy |
| T6 | Thấp | Bản cũ sau khi phục hồi không được dọn | `archive` trong `Backup.kt` | Đọc code |
| T7 | Thấp | `targetSdk` 28 | `AndroidManifest.xml` | |

**T1.** `start` đặt key vào biến môi trường của Node. Công cụ `read` không cần xác nhận, nên Pi đọc được `/proc/self/environ`. Key khi đó đi vào nội dung gửi API, tệp hội thoại và bản sao lưu `.pp4`. `guard2.cjs` chỉ bỏ key khỏi tiến trình con. Hướng sửa: không để key trong môi trường của Node, và chặn `read` vào `/proc`.

**T2.** `onDestroy` gọi `stopRun()`. Service `Runner` chỉ giữ thông báo, không giữ tiến trình Pi.

**T3.** Hộp thoại chỉ hiện 12.000 ký tự đầu kèm chữ "Đã rút gọn", nhưng bấm đồng ý là chạy cả lệnh.

**T6.** Mỗi lần phục hồi để lại một thư mục `previous-*` cỡ cả hệ thống Debian. Giao diện không có nút xóa.

**T7.** Từ `targetSdk` 29, Android chặn chạy trực tiếp tệp trong vùng dữ liệu của app, nên phải xem lại cách chạy PRoot nếu nâng. Chỉ đáng lo nếu muốn lên Google Play.
