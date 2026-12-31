# Lộ trình

**Mục tiêu:** trợ lý như agent trên máy tính, mở lên là sai việc được. Ví dụ gốc: đang ở ngoài, cần SSH vào một server để xem source.

Giới hạn phạm vi: [Quyết định đã chốt](quyet-dinh.md). Thứ tự dưới đây là đề xuất.

## Trước mắt
1. Vá T1, lộ API key.
2. Tạo khóa ký riêng, build bản đầu tiên.
3. Thử bản đã tách `Main.kt` theo [nghiệm thu trên điện thoại](nghiem-thu-android.md).

## 0.8: mạng và độ tin cậy
Bản bàn giao ghi 0.8 "đang làm" ở nơi khác, nhưng không có code kèm theo.

**Thông tin mạng cho Pi.** Hiện app chỉ ghi DNS vào Debian, nên Pi không biết IP hay gateway.
- Lấy từ Android: loại mạng (Wi-Fi, di động, VPN), IP và prefix, gateway, DNS, thời điểm lấy. Quyền hiện có là đủ.
- Chỉ đọc. Chỉ đưa cho Pi khi được chọn, không gắn vào mọi tin nhắn. Không lấy SSID, MAC, vị trí.
- Có nút xem trong app. Không biết thì ghi "không biết".
- Không hứa tìm được mọi thiết bị trong mạng.

**Dừng cho chắc.** Bấm dừng được cả lúc chuẩn bị. Đóng stdin trước, quá giờ mới kết thúc cứng. Tiến trình cũ không chồng lên phiên mới, không sót lại khi app ở nền.

**Tự cài công cụ thiếu.** Thử `apt`, `pip`, `npm` trên máy thật; gói nào không chạy được trong PRoot thì báo rõ.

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
