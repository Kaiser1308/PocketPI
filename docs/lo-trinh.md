# Lộ trình

**Mục tiêu:** trợ lý như agent trên máy tính, mở lên là sai việc được. Ví dụ gốc: đang ở ngoài, cần SSH vào một server để xem source.

Giới hạn phạm vi: [Quyết định đã chốt](quyet-dinh.md). Thứ tự dưới đây là đề xuất.

## Trước mắt
Thử nốt các mục trong [nghiệm thu trên điện thoại](nghiem-thu-android.md) với bản 0.11.8 preview.

## 0.8: mạng và độ tin cậy
Đã có trong code, xem [Lịch sử thay đổi](lich-su-thay-doi.md). Còn phải thử trên điện thoại: thông tin mạng khi đổi Wi-Fi, di động, VPN; `apt` thật trong PRoot; dừng không sót tiến trình.

## 0.9: quyền và SSH
Đã có trong code. Còn phải thử trên điện thoại với server thật.

## 0.10: kho ghi chú, gọi nhanh, giao diện, hiệu năng
Đã có trong code. Còn phải thử trên điện thoại, riêng kho ghi chú phải thử với token và GitHub thật.

## 0.11: bảng nói và nút nguồn
Đã có trong code. Còn phải thử trên điện thoại.

## Tiếp theo: đo trên máy thật
RAM cả các tiến trình con, CPU, pin, nhiệt, thời gian khởi động. Bảng nói và tăng tốc Linux đã đo ngày 02/01/2027, xem [Hiệu năng](hieu-nang.md#cần-đo-trên-điện-thoại).

## 1.0: bản ổn định
Đạt toàn bộ [nghiệm thu trên điện thoại](nghiem-thu-android.md).

## Chưa xếp bản
- **Tài khoản khác** (web, API, database) trong cùng màn hình với server. App đưa mật khẩu vào đúng lệnh anh duyệt, nên kém kín hơn SSH.
- **Nhận chia sẻ** tệp và chữ từ app khác.
- **Dọn cài đặt:** đưa Skills, AGENTS.md, cập nhật Pi, tùy chọn RAM và token vào "Nâng cao".
