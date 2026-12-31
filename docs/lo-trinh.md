# Lộ trình

**Mục tiêu:** trợ lý như agent trên máy tính, mở lên là sai việc được. Ví dụ gốc: đang ở ngoài, cần SSH vào một server để xem source.

Giới hạn phạm vi: [Quyết định đã chốt](quyet-dinh.md). Thứ tự dưới đây là đề xuất.

## Trước mắt
1. Vá T1, lộ API key.
2. Tạo khóa ký riêng, build bản đầu tiên.
3. Thử bản đã tách `Main.kt` theo [nghiệm thu trên điện thoại](nghiem-thu-android.md).

## 0.8: mạng và độ tin cậy
Đã có trong code, xem [Lịch sử thay đổi](lich-su-thay-doi.md). Còn phải thử trên điện thoại: thông tin mạng khi đổi Wi-Fi, di động, VPN; `apt` thật trong PRoot; dừng không sót tiến trình.

## 0.9: đo trên máy thật
RAM cả các tiến trình con, CPU, pin, nhiệt, thời gian khởi động. Sau đó mới tối ưu.

## 1.0: bản ổn định
Đạt toàn bộ [nghiệm thu trên điện thoại](nghiem-thu-android.md).

## Chưa xếp bản
- **SSH vào server** (đang tạm gác). Yêu cầu đã rõ: ra lệnh bằng chat, thông tin server và khóa do app giữ, AI không cầm khóa. Hướng đề xuất: khóa nằm trong Android Keystore, app đóng vai ssh-agent và ký hộ, nên `ssh`, `git`, `rsync` dùng chung được. Chưa thử trên điện thoại. Debian hiện chưa có `ssh`. Còn phải hỏi: đăng nhập bằng mật khẩu hay tệp khóa.
- **Cho phép cả lượt** trong hộp xác nhận, để khỏi hỏi từng lệnh khi xem source.
- **Gọi nhanh** từ màn hình chính.
- **Nhận chia sẻ** tệp và chữ từ app khác.
- **Dọn cài đặt:** đưa Skills, AGENTS.md, cập nhật Pi, tùy chọn RAM và token vào "Nâng cao".
