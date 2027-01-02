# Lịch sử thay đổi

Tóm tắt từ README gốc. Chi tiết và số đo: [README 0.7](luu-tru/README-0.7.md).

## Chưa phát hành
- Nền cho chế độ Mục tiêu: app lưu được mục tiêu, tiêu chí, hạn mức, lần thử và bằng chứng theo từng phiên. Chưa có giao diện và chưa nối vào lượt chat, nên app chạy như cũ.
- App chạy được một lượt Pi cho mục tiêu, phân biệt xong, hủy, lỗi, mất kết nối và không khởi chạy. Vẫn chưa có nút bấm. Tự chạy lượt kế đang tắt, và chưa có phần nghiệm thu nên mục tiêu không tự báo xong.
- Chat: Pi nhận câu hỏi mà không chạy thì báo ngay, trước đây đứng chờ tới 10 phút. Sự kiện còn sót của lượt trước, khi giữ Pi lại 60 giây, không lọt sang lượt sau.
- Sửa lỗi có từ trước: bấm Dừng đúng lúc app vừa lấy lại Pi đang giữ thì Pi có thể chạy ngầm mãi.
- Bộ chấm cho mục tiêu: kiểm từng tiêu chí trên tệp hiện tại hoặc quan sát đọc sau khi Pi dừng, chỗ không chắc hay không tự kiểm được thì chờ anh. Pi tự nói đã xong không được tính, bản anh đã chê thì không tự đạt lại. Cũng chưa nối vào lượt chat.
- Khảo sát trước khi làm cho mục tiêu: Pi chỉ được đọc, rồi đề xuất kết quả cần đạt, tiêu chí và cách đo để anh duyệt. App chặn lệnh ghi; lệnh không chắc thì hỏi, kể cả khi toàn quyền. Danh sách lệnh tự chạy cố ý nhỏ, nên vài lệnh đọc như `diff`, `git status`, `cat *.md` vẫn hỏi. Có hạn mức và dừng được. Chưa có nút bấm, chat thường không đổi.

## 0.11.8 (bản thử)
- Quả cầu nhỏ lại khoảng 16%.

## 0.11.7 (bản thử)
- **Tăng tốc Linux**, công tắc trong Hồ sơ và hệ thống, mặc định tắt: lệnh trong Debian nhanh khoảng gấp đôi, Pi sẵn sàng sớm hơn khoảng 0,2 giây. Số đo: [Hiệu năng](hieu-nang.md).
- Nút xóa bản Debian cũ còn lại sau khi phục hồi.

## 0.11.6 (bản thử)
- **Bảng nói mượt đều ở 60 và 120 Hz.** Chuyển động trước đây tính theo số khung hình, nên nhanh chậm gấp đôi khi máy tự đổi nhịp màn hình. Nay tính theo thời gian thật, rớt khung cũng không vọt.
- Quả cầu mới có chiều sâu, nở êm theo giọng. Vùng bắt khi vuốt rộng hơn, nút sáng lên khi ngón tay tới gần. Đứng yên thì vẽ khoảng 30 khung mỗi giây cho đỡ pin.
- Sửa lỗi báo "Chưa làm xong" dù Pi đã tự thử lại và làm xong, lúc mạng chập chờn.

## 0.11.5 (bản thử)
- Câu xác nhận tiếng Anh đọc bằng giọng Anh-Anh, máy không có thì dùng giọng Mỹ.
- Chữ "sir" đọc liền với câu, không ngắt và nhấn mạnh nữa.

## 0.11.4 (bản thử)
- Câu xác nhận tiếng Anh gọi anh là "sir".

## 0.11.3 (bản thử)
- **Câu xác nhận bằng giọng nói** cho việc giao từ bảng nói: một câu ngắn lúc nhận việc, lúc xong, lúc chưa làm xong và lúc cần anh duyệt. Không đọc câu trả lời. Theo ngôn ngữ trả lời; máy thiếu giọng tiếng Việt thì nói tiếng Anh. Im khi máy để im lặng, rung, Không làm phiền hoặc đang gọi. Tắt được trong Cài đặt.

## 0.11.2 (bản thử)
- Sửa lỗi báo "Chưa nghe rõ" dù đã nói: TinyASR hay bỏ trắng câu ngắn dưới 2 giây, nay thử giải mã thêm một lượt. Câu rất ngắn vẫn có thể nghe sót hoặc sai.
- **Bộ nghe Google**, tự chọn trong Cài đặt hoặc ngay lúc nghe hỏng: chuẩn hơn, ra chữ ngay lúc đang nói. Mặc định tắt vì âm thanh được gửi tới Google.
- Vẽ lại quả cầu: khối sáng mềm, nở theo giọng, xoáy khi đang xử lý, thành nút gửi có vòng đếm ngược. Thêm nút Nói lại. Làm mờ app phía sau nếu máy hỗ trợ.

## 0.11.1 (bản thử)
- Bảng nói thành một quả cầu. Giữ quả cầu thì Nói tiếp và Việc mới bung ra, nối bằng dây; vuốt vào nút nào là nghe cho nút đó, thả tay là xong. Quầng sáng nở theo độ to của giọng.

## 0.11.0 (bản thử)
- **Bảng nói.** Chạm mic trên widget, hoặc nhấn giữ icon app chọn Nói tiếp / Việc mới: một bảng nhỏ hiện trên màn hình, giữ nút rồi nói, thả tay thành chữ, tự gửi sau 3 đến 8 giây tùy câu dài ngắn, hủy được. App không mở ra. Trước đây mic của widget mở app và chỉ đưa chữ vào ô nháp.
- **Giữ nút nguồn** để gọi bảng nói, sau khi chọn PocketPi làm trợ lý mặc định. Hướng dẫn trong Cài đặt. Không có gì chạy nền để chờ nút này.
- Pi làm xong việc gửi từ bảng nói, hoặc cần anh duyệt lúc app không mở, thì có thông báo. Màn hình khóa chỉ hiện tiêu đề.
- Tắt màn hình lúc Pi đang làm thì Pi vẫn chạy tới xong, kể cả việc gửi trong app.
- Việc gửi từ bảng nói chạy tiếp khi đóng app. Mở app giữa chừng thấy đủ phần đã làm.
- Lối tắt Việc mới trước đây mở app với bàn phím, nay mở bảng nói. Muốn gõ việc mới thì mở app, bấm nút bút.

## 0.10.3 (chưa phát hành)
- Xem trong app thêm: Excel, Word, PowerPoint, PDF, ảnh, danh sách tệp trong zip, trang HTML. Word và PowerPoint chỉ hiện chữ và bảng. Ô Excel chưa có kết quả thì hiện công thức.
- Trang HTML chạy ở màn hình riêng, không tải được gì từ mạng và không gọi được app.

## 0.10.2 (bản thử)
- Gọi nhanh: gõ và nói từ màn hình chính tiếp tục phiên đang dùng. Chỉ **Việc mới** tạo phiên mới.

## 0.10.1 (bản thử)
- Xem tệp chữ và ghi chú ngay trong app: chạm vào thẻ tệp hoặc tên tệp trong `/work`. Đường dẫn giữa các ghi chú chạm được, đường dẫn web thì sao chép.
- Kho ghi chú báo khi bỏ qua tệp trên 5 MB. Mất mạng lúc gộp ghi chú sửa hai nơi không còn để lại bản thừa.

## 0.10.0 (bản thử)
- **Kho ghi chú.** Pi lưu tài liệu và kết quả tìm hiểu vào `/work/kho`, app tự đồng bộ với một repo GitHub riêng tư. Pi không thấy token. Sửa ở hai nơi thì giữ cả hai bản.
- **Gọi nhanh từ màn hình chính.** Widget một hàng: chạm ô chữ để gõ việc mới, chạm mic để nói. Nhấn giữ icon app có Việc mới, Nói, Tệp. Không khởi động Linux, không tự gửi. Đang có tác vụ thì chỉ mở app và báo.
- **Giao diện và chuyển động.** Bảng cài đặt trượt lên, kéo phần đầu xuống để đóng. Nút bấm rộng ít nhất 44 px, chừa tai thỏ và thanh điều hướng. Cuộn lên đọc lại thì màn hình đứng yên, cuộn về cuối thì bám tiếp. Theo cài đặt giảm chuyển động của Android.
- **Nhẹ hơn.** Hiện chữ và mở lịch sử nhanh hơn, quét `/work` nhanh hơn, app không còn thức 10 lần mỗi giây trong lượt chat, cuối lượt bớt chờ, sao lưu tốn ít CPU hơn. Mã Kotlin trong APK còn khoảng một phần ba. Số đo: [Hiệu năng](hieu-nang.md).
- `build.sh --preview` tự đổi tên mọi thành phần trong manifest và gói đích của lối tắt.

## 0.9.0 (chưa phát hành)
- Lưu sẵn server SSH trong app, bảo Pi dùng mẫu nào. App tự đăng nhập, Pi không thấy mật khẩu hay khóa.
- Ba mức quyền: hỏi từng lệnh, cho phép hết lượt, toàn quyền. Thay cho công tắc "Hỏi trước mỗi lệnh". Ai đang tắt công tắc cũ sẽ được hỏi lại, muốn thì bật Toàn quyền.
- `read` vẫn bị chặn với `/proc` khi toàn quyền; trước đây tắt hỏi trước là mất lớp chặn này.

## 0.8.0 (chưa phát hành)
- Vá lỗi Pi đọc được API key qua `/proc/self/environ`. Pi không còn đọc được `/proc`, `/dev`, `/sys` bằng `read`.
- Sửa lỗi máy chủ riêng nhận chữ `POCKET_KEY` thay vì key thật.
- Xem thông tin mạng Android, cho Pi đọc khi được phép.
- Pi biết tự cài công cụ thiếu qua `pocket-install`, vẫn hỏi trước.
- Việc mới chờ tiến trình Pi cũ thoát hẳn. Bấm Dừng đóng luôn phiên đang chờ.
- Khác với source 0.8 gốc: dừng bằng SIGABRT, vì cách của 0.7 và 0.8 gốc đều có thể để lại Node chạy ngầm; bỏ `hasGateway()`, chỉ có chính thức từ Android 10.
- Có thể build bản thử cài song song.
- Sắp xếp lại source, script và tài liệu.
- Tách `Main.kt` thành 8 tệp, không đổi hành vi. Thêm test cho phần Android.

## 0.7.0
- Cài tiếp Debian khi bị ngắt, kiểm tra tệp hệ thống.

## 0.6
- Nhập giọng nói tiếng Việt và tiếng Anh, chạy trên máy. Chọn ngôn ngữ trả lời.

## 0.5
- Tiết kiệm token, ưu tiên ít RAM, mở lại phiên nhanh hơn. Sửa lỗi dừng khi nhập, xuất tệp lớn.

## 0.4
- Hồ sơ cá nhân, hỏi trước khi chạy lệnh, giữ Pi 60 giây, AGENTS.md và Skills, thư mục Android, cập nhật Pi, sao lưu.

## 0.3
- Gom các bước lệnh, thẻ tệp kết quả, thống kê mỗi lượt, hiện Thinking.

## 0.2
- Giao diện kiểu ChatGPT và Codex, streaming, nhiều phiên, chọn nhà cung cấp.

## 0.1
- Bản đầu tiên: Debian, Node, Python, Pi, DeepSeek, tạo tệp Excel.

## Đã thử trên điện thoại thật
Bản 0.9.0 preview: ngày 31/12/2026 anh Kaiser báo thử ổn. Chưa có kết quả từng mục nghiệm thu.

Bản 0.8.0 preview: ngày 31/12/2026 anh Kaiser báo cài và chạy được. Chưa có kết quả từng mục nghiệm thu.

Theo bản bàn giao: 0.1 (Debian, chat, công cụ, tạo Excel), 0.2 (giao diện), 0.4 (hồ sơ giữa các phiên). Ảnh chụp ngày 31/12/2026 cho thấy bản có nút giọng nói chat được với DeepSeek. Các phần khác từ 0.5 đến 0.7 mới thử trên máy tính.
