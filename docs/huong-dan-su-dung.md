# Hướng dẫn sử dụng

## Cài lần đầu
1. Cài APK, mở app, chạm **PocketPi** ở thanh trên.
2. Chọn **Cài Debian**. Cần 900 MB trống, chưa cần API key. Bấm nút vuông để tạm dừng, mở lại chọn **Tiếp tục cài Debian**.
3. Chọn nhà cung cấp, nhập API key, bấm **Lưu cấu hình**. Dùng key riêng, đặt hạn mức thấp (xem T8 trong [Tồn đọng](ton-dong.md)).

Máy chủ tùy chỉnh phải là HTTPS và hỗ trợ OpenAI Chat Completions có stream và gọi tool. Base URL thường kết thúc bằng `/v1`, không thêm `/chat/completions`. Đổi máy chủ thì phải nhập lại key và app tạo phiên mới.

## Cập nhật
Xuất tệp quan trọng, rồi cài APK mới đè lên. **Không gỡ app**: gỡ là mất `/work`, hội thoại và mọi thứ đã cài trong Debian. Android chỉ cho cài đè khi APK cùng khóa ký.

## Hằng ngày
- **Chat:** gõ hoặc nói, bấm gửi. Nút vuông để dừng. Mỗi tác vụ tối đa 10 phút.
- **Xác nhận:** mặc định app hỏi trước mỗi lệnh Bash và mỗi lần ghi, sửa tệp. Quá 120 giây coi như từ chối. Đọc tệp thì không hỏi. Xem [Quyền của Pi](#quyền-của-pi).
- **Tệp:** dấu cộng để nhập bản sao vào `/work`. Chạm vào tệp để xem (chữ, ghi chú, Excel, Word, PowerPoint, PDF, ảnh, HTML); trong đó có nút đính kèm và lưu ra điện thoại. Chạm ảnh hoặc trang PDF để phóng to. HTML tải thư viện từ mạng thì phần đó không hiện: nhờ Pi gộp hết vào một tệp. Các phiên dùng chung `/work`.
- **Giọng nói:** nút VI/EN đổi ngôn ngữ, ghi tối đa 45 giây, nhận dạng ngay trên máy. Trong app, chữ vào ô nháp để đọc lại trước khi gửi.
- **Phiên:** nút góc trái mở lịch sử, nút bút tạo phiên mới.
- **Gọi nhanh:** thêm widget PocketPi ra màn hình chính. Chạm ô chữ để mở app và gõ, chạm mic để mở bảng nói. Nhấn giữ icon app có Nói tiếp, Việc mới (cả hai nghe luôn) và Tệp.
- **Bảng nói:** giữ quả cầu, vuốt vào **Nói tiếp** hoặc **Việc mới** rồi nói, thả tay là thành chữ. Vuốt nhầm thì vuốt sang nút kia, không phải nói lại. Vuốt vào rồi thả ngay thì nghe rảnh tay, chạm quả cầu để xong. Chữ hiện vài giây rồi tự gửi; chạm quả cầu để gửi ngay, nghe sai thì bấm Nói lại hoặc Hủy, rời bảng cũng là hủy. Pi xong việc hoặc cần anh duyệt thì báo qua thông báo. Đang bật Toàn quyền thì nhớ đọc lại chữ, vì gửi là Pi làm luôn. Còn ở mức Hỏi từng lệnh thì việc nào cần chạy lệnh vẫn phải chạm thông báo vào app để duyệt.
- **Câu xác nhận:** giao việc bằng bảng nói thì Pi nói một câu ngắn lúc nhận việc, lúc xong và lúc cần anh duyệt. Câu trả lời vẫn là chữ. Máy để im lặng thì không nói; tắt hẳn trong Cài đặt.
- **Bộ nghe:** TinyASR chạy trên máy, không gửi âm thanh đi đâu, nhưng yếu với câu ngắn tiếng Việt. Muốn chuẩn hơn thì chọn Google trong Cài đặt; khi đó âm thanh được gửi tới Google và thường cần mạng.
- **Giữ nút nguồn:** Cài đặt → Giữ nút nguồn để gọi Pi, rồi chọn PocketPi làm trợ lý mặc định. Nó thay trợ lý đang dùng, ví dụ Gemini.
- **Thêm công cụ:** nhắn Pi "cài giúp anh nmap bằng apt". Cài một lần, dùng cho mọi phiên.

## Quyền của Pi
Bấm nút khiên ở ô chat:
- **Hỏi từng lệnh:** mặc định. Trong hộp hỏi có nút **Hết lượt này**, chỉ áp dụng cho điện thoại hoặc cho đúng server đang hỏi.
- **Cho phép hết lượt tới:** lượt chat tới không hỏi gì, xong thì quay lại hỏi.
- **Toàn quyền:** không hỏi tới khi anh tắt, kể cả lệnh xóa trên server.

## Server SSH
1. **Cài đặt → Server SSH đã lưu → Thêm server.** Điền tên, địa chỉ, tài khoản, rồi mật khẩu hoặc khóa SSH riêng. Ghi chú như "source ở /var/www/abc" giúp Pi đỡ phải tìm.
2. Mở lại mẫu, bấm **Thử đăng nhập**. Lần đầu app hiện vân tay của server, chỉ đồng ý khi đúng server của anh.
3. Trong chat: "dùng mẫu 2 xem log lỗi hôm nay". Pi cũng tải tệp lên và về `/work` được.

Số mẫu không đổi khi xóa mẫu khác. Pi không thấy mật khẩu hay khóa, nhưng tên, địa chỉ, tài khoản, ghi chú, lệnh và **kết quả lệnh** được gửi tới nhà cung cấp AI. Lệnh cần gõ mật khẩu `sudo` thì không chạy được. Nên dùng tài khoản ít quyền. Bản sao `.pp4` không gồm các mẫu này.

## Kho ghi chú
1. Có một repo GitHub **riêng tư**, đã có ít nhất một tệp. Nên có `AGENTS.md` ghi cách sắp xếp ghi chú, Pi sẽ làm theo.
2. Trên GitHub: Settings → Developer settings → Personal access tokens → Fine-grained tokens → Generate. Chọn **Only select repositories** với đúng repo đó, mục **Contents** đặt **Read and write**.
3. Trong app: **Cài đặt → Kho ghi chú**, điền `tên/repo`, dán token, bấm **Lưu và đồng bộ**.

Sau đó nhắn Pi: "tìm hiểu giúp anh cái này rồi lưu vào kho", "trong kho có gì về nginx không". Xong lượt app tự đưa lên GitHub. Mất mạng thì ghi chú vẫn ở trên máy, lượt sau đưa lên tiếp. Token hết hạn thì tạo token mới rồi dán vào chỗ cũ.

Tệp có API key hoặc mật khẩu đã lưu, và tệp trên 5 MB, thì app không gửi lên và báo lại. Pi lỡ xóa một ghi chú thì tìm lại trong lịch sử commit trên GitHub.

## Thông tin mạng
**Cài đặt → Thông tin mạng Android** cho xem IP, DNS, gateway và loại mạng. Đây không phải danh sách thiết bị trong nhà. Bấm **Cho Pi đọc mạng** nếu muốn Pi dùng thông tin này; khi đó nó có thể được gửi tới máy chủ AI.

## Hồ sơ và hệ thống
| Tùy chọn | Mặc định | Tác dụng |
|---|---|---|
| Tiết kiệm token | Bật | Thay hướng dẫn hệ thống của Pi bằng bản ngắn |
| Ưu tiên ít RAM | Tắt | Có thể chậm hơn |
| Giữ Pi 60 giây | Tắt | Tin tiếp theo khởi động nhanh hơn |
| Đọc AGENTS.md, nạp Skills | Tắt | Chỉ bật với nội dung tin cậy |

Hồ sơ cá nhân được gửi kèm mỗi yêu cầu AI. Không ghi mật khẩu vào đó.

## Sao lưu
**Tạo bản sao .pp4** lưu Debian, tệp và hội thoại, **không mã hóa**. Bản sao không gồm API key và token GitHub đã lưu trong Keystore, hồ sơ, tùy chọn và tên phiên. Phục hồi sẽ thay toàn bộ môi trường, nên chỉ dùng bản sao do chính mình tạo.

## Riêng tư
Tin nhắn, kết quả lệnh và nội dung tệp Pi đọc đều được gửi tới máy chủ AI đang chọn. Giọng nói không rời điện thoại, trừ khi anh chọn bộ nghe Google.
