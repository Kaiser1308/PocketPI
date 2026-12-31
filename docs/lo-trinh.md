# Lộ trình

**Mục tiêu:** trợ lý như agent trên máy tính, mở lên là sai việc được. Ví dụ gốc: đang ở ngoài, cần SSH vào một server để xem source.

**Không làm:** chạy nền 24/7, nhiều agent, trình soạn code, chợ plugin.

Các mục dưới đây là đề xuất, chưa chốt.

## Trước mắt
1. Vá T1, lộ API key.
2. Tạo khóa ký riêng, build bản đầu tiên.
3. Thử bản đã tách `Main.kt` trên điện thoại ([kế hoạch](ke-hoach-tach-main.md)).

## Lộ trình từ bản bàn giao trước
- **0.8:** cho Pi biết thông tin mạng của Android (IP, gateway, DNS, Wi-Fi hay di động, VPN), chỉ đọc và chỉ khi được yêu cầu. Siết việc dừng tiến trình. Để agent tự đề xuất cài công cụ còn thiếu.
- **0.9:** đo RAM, pin, nhiệt, thời gian khởi động trên máy thật rồi tối ưu.
- **1.0:** kiểm thử toàn diện, bản ổn định.

## Sau đó
- **SSH vào server** (đang tạm gác). Yêu cầu đã rõ: ra lệnh bằng chat, thông tin server và khóa do app giữ, AI không cầm khóa. Hướng đề xuất: khóa nằm trong Android Keystore, app đóng vai ssh-agent và ký hộ, nên `ssh`, `git`, `rsync` dùng chung được. Chưa thử trên điện thoại. Debian hiện chưa có `ssh`. Còn phải hỏi: đăng nhập bằng mật khẩu hay tệp khóa.
- **Cho phép cả lượt** trong hộp xác nhận, để khỏi hỏi từng lệnh khi xem source.
- **Gọi nhanh** từ màn hình chính.
- **Nhận chia sẻ** tệp và chữ từ app khác.
- **Dọn cài đặt:** đưa Skills, AGENTS.md, cập nhật Pi, tùy chọn RAM và token vào "Nâng cao".
