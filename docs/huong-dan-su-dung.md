# Hướng dẫn sử dụng

## Cài lần đầu
1. Cài APK, mở app, chạm **PocketPi** ở thanh trên.
2. Chọn **Cài Debian**. Cần 900 MB trống, chưa cần API key. Bấm nút vuông để tạm dừng, mở lại chọn **Tiếp tục cài Debian**.
3. Chọn nhà cung cấp, nhập API key, bấm **Lưu cấu hình**. Dùng key riêng, đặt hạn mức thấp (xem T1 trong [Tồn đọng](ton-dong.md)).

Máy chủ tùy chỉnh phải là HTTPS và hỗ trợ OpenAI Chat Completions có stream và gọi tool. Base URL thường kết thúc bằng `/v1`, không thêm `/chat/completions`. Đổi máy chủ thì phải nhập lại key và app tạo phiên mới.

## Cập nhật
Xuất tệp quan trọng, rồi cài APK mới đè lên. **Không gỡ app**: gỡ là mất `/work`, hội thoại và mọi thứ đã cài trong Debian. Android chỉ cho cài đè khi APK cùng khóa ký.

## Hằng ngày
- **Chat:** gõ hoặc nói, bấm gửi. Nút vuông để dừng. Mỗi tác vụ tối đa 10 phút.
- **Xác nhận:** app hỏi trước mỗi lệnh Bash và mỗi lần ghi, sửa tệp. Quá 120 giây coi như từ chối. Đọc tệp thì không hỏi.
- **Tệp:** dấu cộng để nhập bản sao vào `/work`. Mở `/work` để đính kèm hoặc xuất ra điện thoại. Các phiên dùng chung `/work`.
- **Giọng nói:** nút VI/EN đổi ngôn ngữ, ghi tối đa 45 giây, nhận dạng ngay trên máy. Luôn đọc lại trước khi gửi.
- **Phiên:** nút góc trái mở lịch sử, nút bút tạo phiên mới.
- **Thêm công cụ:** nhắn Pi "cài giúp anh nmap bằng apt". Cài một lần, dùng cho mọi phiên.

## Thông tin mạng
**Cài đặt → Thông tin mạng Android** cho xem IP, DNS, gateway và loại mạng. Đây không phải danh sách thiết bị trong nhà. Bấm **Cho Pi đọc mạng** nếu muốn Pi dùng thông tin này; khi đó nó có thể được gửi tới máy chủ AI.

## Hồ sơ và hệ thống
| Tùy chọn | Mặc định | Tác dụng |
|---|---|---|
| Hỏi trước mỗi lệnh | Bật | Nên để bật |
| Tiết kiệm token | Bật | Thay hướng dẫn hệ thống của Pi bằng bản ngắn |
| Ưu tiên ít RAM | Tắt | Có thể chậm hơn |
| Giữ Pi 60 giây | Tắt | Tin tiếp theo khởi động nhanh hơn |
| Đọc AGENTS.md, nạp Skills | Tắt | Chỉ bật với nội dung tin cậy |

Hồ sơ cá nhân được gửi kèm mỗi yêu cầu AI. Không ghi mật khẩu vào đó.

## Sao lưu
**Tạo bản sao .pp4** lưu Debian, tệp và hội thoại, **không mã hóa**. Bản sao không gồm API key đã lưu trong Keystore, hồ sơ, tùy chọn và tên phiên. Phục hồi sẽ thay toàn bộ môi trường, nên chỉ dùng bản sao do chính mình tạo.

## Riêng tư
Tin nhắn, kết quả lệnh và nội dung tệp Pi đọc đều được gửi tới máy chủ AI đang chọn. Giọng nói không rời điện thoại.
