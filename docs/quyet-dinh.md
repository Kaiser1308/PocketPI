# Quyết định đã chốt

Nguồn: bản bàn giao 0.7 và trao đổi ngày 31/12/2026. Ý mới của anh Kaiser thay ý cũ.

## Sản phẩm
- Cần thì mở, giao việc, xong thì ngừng. Không chạy 24/7.
- Một APK ARM64, chạy độc lập: không cần root, Termux, VPS hay máy tính.
- Giao diện tối giản kiểu ChatGPT, kèm thẻ theo dõi lệnh kiểu Codex.
- Ưu tiên độ tin cậy hơn thêm tính năng. Tiết kiệm RAM, pin, token.
- Dùng cá nhân, không bán. Vẫn giữ giấy phép và nguồn của thư viện.

## Hành vi
- Mở app hoặc xem lịch sử thì **không** khởi động Linux. Chỉ chạy khi gửi việc hoặc kiểm tra.
- Thiếu công cụ thì agent tự nhận ra, đề xuất và cài sau khi anh đồng ý. Anh không cần biết Linux. Không cài hàng loạt lúc mở app. Python ưu tiên venv, npm ưu tiên cài trong dự án.
- Chỉ xin quyền thư mục anh chọn, không xin toàn bộ bộ nhớ.
- Android chặn việc gì thì nói thẳng, không tìm cách vượt quyền.

## Quyền
Ba mức, áp dụng cho cả lệnh trên điện thoại lẫn SSH: hỏi từng lệnh (mặc định), cho phép hết lượt, toàn quyền. Vân tay server lạ thì luôn hỏi.

## Không làm
Trình soạn code, terminal và trình duyệt có giao diện, nhiều agent, cron, chạy nền, điều khiển màn hình, chợ tiện ích, thú cưng, máy chủ đám mây.

**SSH:** bản bàn giao xếp vào "không làm". Sau đó anh nêu nhu cầu nhờ agent SSH vào server để xem source, nên có SSH **qua chat** từ 0.9: anh lưu mẫu server trong app, bảo Pi dùng mẫu nào. Màn hình terminal SSH vẫn không làm.

## Kỹ thuật
| Chọn | Lý do |
|---|---|
| Pi nguyên bản qua RPC | Không tự viết lại vòng lặp agent |
| PRoot + Debian | Có `apt` và công cụ Linux mà không cần root |
| WebView cục bộ | Bản đầu định dùng Jetpack Compose, thực tế làm WebView |
| Không có máy chủ localhost | App nói chuyện với Pi qua stdin/stdout |
| App tự kết nối SSH bằng JSch | Mật khẩu và khóa không vào Debian, Pi không đọc được |
| Kho ghi chú là repo GitHub riêng tư, app đồng bộ qua API | Xem được trên mọi máy, có lịch sử sửa. Token không vào Debian, không cần `git` |
| Bảng nói tự gửi sau vài giây, không mở app | Anh muốn nói là xong. Đổi lại có lúc đếm ngược để hủy; trong app thì vẫn vào ô nháp |
| Nút nguồn qua `ACTION_ASSIST` | Không cần dịch vụ chạy nền chờ sẵn. Không làm nút tròn nổi vì che màn hình và phải chạy thường trực |
| Giữ CPU thức trong lúc Pi chạy | Tắt màn hình vẫn làm xong và báo được. Tối đa 11 phút, xong việc là nhả |
| TinyASR trên máy là mặc định | Giọng nói không rời điện thoại |
| Chỉ nói câu xác nhận, không đọc câu trả lời | Anh chỉ cần biết Pi đã nhận và đã xong. Câu cố định nên nội dung chat không tới bộ đọc của máy |
| Bộ nghe Google là tùy chọn, mặc định tắt | TinyASR nghe câu ngắn tiếng Việt kém. Đổi lại âm thanh gửi tới Google, nên phải do anh tự bật và luôn ghi rõ |
| Đóng Pi sau mỗi lượt | Tiết kiệm pin; giữ 60 giây là tùy chọn, mặc định tắt |

DSH Go và AntiGem chỉ là nguồn tham khảo, PocketPi không fork từ chúng.
