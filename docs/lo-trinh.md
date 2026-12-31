# Lộ trình

**Mục tiêu:** trợ lý như agent trên máy tính, mở lên là sai việc được. Ví dụ gốc: đang ở ngoài, cần SSH vào một server để xem source.

**Không làm:** chạy nền 24/7, nhiều agent, trình soạn code, chợ plugin.

Các mục dưới đây là đề xuất, chưa chốt.

## Trước mắt
1. Vá T1, lộ API key.
2. Tạo khóa ký riêng, build bản đầu tiên.
3. Tách `Main.kt` theo [kế hoạch](ke-hoach-tach-main.md).

## Sau đó
- **SSH vào server** (đang tạm gác). Yêu cầu đã rõ: ra lệnh bằng chat, thông tin server và khóa do app giữ, AI không cầm khóa. Hướng đề xuất: khóa nằm trong Android Keystore, app đóng vai ssh-agent và ký hộ, nên `ssh`, `git`, `rsync` dùng chung được. Chưa thử trên điện thoại. Debian hiện chưa có `ssh`. Còn phải hỏi: đăng nhập bằng mật khẩu hay tệp khóa.
- **Cho phép cả lượt** trong hộp xác nhận, để khỏi hỏi từng lệnh khi xem source.
- **Gọi nhanh** từ màn hình chính.
- **Nhận chia sẻ** tệp và chữ từ app khác.
- **Dọn cài đặt:** đưa Skills, AGENTS.md, cập nhật Pi, tùy chọn RAM và token vào "Nâng cao".
