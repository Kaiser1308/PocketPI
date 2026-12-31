# Tồn đọng

Lỗi và giới hạn còn lại tính tới 0.10.0.

| Mã | Mức | Vấn đề | Vị trí | Cách kiểm tra |
|---|---|---|---|---|
| T2 | Vừa | Android hủy màn hình chính thì tác vụ dừng | `onDestroy` trong `Main.kt` | Đọc code |
| T3 | Vừa | Hộp xác nhận cắt lệnh dài | `approve` trong `PiProcess.kt` | Đọc code |
| T4 | Vừa | `Voice.kt`, Keystore và PRoot thật chưa có test tự động | | |
| T5 | Vừa | Không có khóa ký gốc, không cài đè lên 0.7 được | | Không thấy trên máy |
| T6 | Thấp | Bản cũ sau khi phục hồi không được dọn | `archive` trong `Backup.kt` | Đọc code |
| T7 | Thấp | `targetSdk` 28 | `AndroidManifest.xml` | |
| T9 | Thấp | Lệnh SSH bị dừng hoặc quá giờ có thể vẫn chạy trên server | `Ssh.kt` | Giới hạn của SSH không có TTY |
| T8 | Vừa | Lệnh `bash` có thể đọc key trong RAM của Node | `guard2.cjs` | Suy luận, chưa thử |

**T1 (đã vá ở 0.8.0).** Pi đọc được API key qua `/proc/self/environ`. Cách vá: [Đường đi của API key](kien-truc.md#đường-đi-của-api-key). Key từng dùng với 0.7 trở xuống có thể đã nằm trong hội thoại và bản sao `.pp4` cũ, nên đổi key mới.

**T8.** Node vẫn giữ key trong RAM để gọi API. Lệnh `bash` chạy cùng quyền với Node, nên về lý thuyết đọc được `/proc/<pid>/mem`. Bật hỏi trước thì thấy lệnh trước khi chạy; toàn quyền thì không có gì chặn. Mật khẩu SSH nằm trong RAM của app khi đang dùng, cùng rủi ro này.

**T2.** `onDestroy` gọi `stopRun()`. Service `Runner` chỉ giữ thông báo, không giữ tiến trình Pi.

**T3.** Hộp thoại chỉ hiện 12.000 ký tự đầu kèm chữ "Đã rút gọn", nhưng bấm đồng ý là chạy cả lệnh.

**T6.** Mỗi lần phục hồi để lại một thư mục `previous-*` cỡ cả hệ thống Debian. Giao diện không có nút xóa.

**T7.** Từ `targetSdk` 29, Android chặn chạy trực tiếp tệp trong vùng dữ liệu của app, nên phải xem lại cách chạy PRoot nếu nâng. Chỉ đáng lo nếu muốn lên Google Play.
