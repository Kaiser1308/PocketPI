# PocketPi 0.7.0 · Android ARM64

## Cài tiếp Debian và kiểm tra hệ thống

Chạm PocketPi ở thanh trên. Với máy mới, chọn Cài Debian, không cần API key. Khi cài có thể bấm nút vuông để dừng. Nếu app bị đóng, mở lại và chọn Tiếp tục cài Debian. Chỉ quá trình cài được tiếp tục. Hãy chủ động gửi lại tác vụ bị ngắt nếu cần. Để thử trên máy đã có Debian, dùng Kiểm tra tệp hệ thống. Không gỡ app để thử cài lại.

Gói base.gz đóng gói tuần tự nên khi cài tiếp phần trăm kiểm tra chạy lại từ đầu. Trình cài so sánh từng khối 64 KiB, giữ phần trùng khớp và ghi lại khối thiếu hoặc sai vào stage. Tiến độ ghi tính riêng cho lượt này. Cần 900 MB trống khi cài mới. Kiểm tra dung lượng định kỳ khi cài. Sau khi đọc hết gói và kiểm tra thành phần chính mới đổi tên stage thành debian. Nếu Debian đã cài, ứng dụng không giải nén đè. Kiểm tra tệp chỉ phát hiện một số tệp, thư mục hoặc quyền chạy bị thiếu, không xác nhận toàn bộ nội dung và không tự sửa môi trường đang dùng.

Kiểm tra ngoại tuyến thực sự chạy thử Pi và tạo lại /work/PocketPi-demo.xlsx. Nếu đã sửa tệp này, hãy lưu riêng trước. Nếu hệ thống báo thiếu thành phần, xuất dữ liệu quan trọng trước khi cân nhắc phục hồi.

## Kiểm thử 0.7

Sau khi trích assets/base.gz theo hướng dẫn build, chạy trên JDK 21 với Kotlin 2.1.21

```sh
kotlinc Runtime.kt TestRuntime.kt -include-runtime -d test.jar
java -jar test.jar
```

Đã thử thiếu dung lượng giả lập, dừng hai lần trong tệp Node, sửa khối sai, cài tiếp từ gói thật, giữ tệp ở lần gọi sau, phát hiện thiếu Node trên JVM. Đã chạy test_ui.py, test_voice.py với Chromium và test_rpc.py, test_warm.py, test_deny.py với API giả lập. Chưa thử cập nhật tại chỗ hoặc bị Android buộc dừng trên thiết bị thật.


## Cập nhật từ 0.1 đến 0.6

Xuất tệp quan trọng trước. Cài APK mới trực tiếp lên app cũ, chọn Cập nhật. Giữ nguyên package vn.pocketpi.lab, khóa ký, Debian, /work và /root/pocket.jsonl. Nếu máy từ chối cập nhật, giữ nguyên bản cũ và ghi lại thông báo lỗi. Không gỡ app hoặc xóa dữ liệu.

## Giọng nói 0.6

Chạm PocketPi để mở Cài đặt. Chọn Tiếng Việt hoặc English cho mic. Nút VI/EN cạnh mic đổi nhanh. Ngôn ngữ trả lời có thể cố định hoặc theo mic. Mặc định cả hai là tiếng Việt. Giao diện vẫn dùng tiếng Việt.

Chạm mic, cấp quyền, nói tối đa 45 giây và chạm dừng. Âm thanh được xử lý cục bộ trong RAM. Chỉ nạp model đã chọn khi dùng mic. Kiểm tra bản nháp trước khi gửi cho AI, đặc biệt tên, số và lệnh. Có thể dùng mic ngoại tuyến, còn trò chuyện DeepSeek cần mạng.

Hai model INT4 từ https://huggingface.co/TelegramMessenger/TinyASR cùng runtime WASM từ https://github.com/dkaraush/tinyasr (Apache 2.0) và Silero VAD (MIT) tăng khoảng 70 MiB cho APK. Giấy phép trong assets/voice. Lấy các tệp nhị phân từ APK theo hướng dẫn build và chạy sha256sum -c VOICE-SHA256SUMS. Chạy CHROME=/path/to/chromium python3 test_voice.py với Playwright để thử hai mẫu PCM tổng hợp kèm theo. Thử nghiệm dùng cầu nối Android giả lập và engine thật, có nhận sai từ ở cả hai ngôn ngữ.

## Thay đổi 0.5

- Giữ tên gói, môi trường Debian, Pi, lịch sử và cấu hình của phiên bản trước. Chỉ nạp những biểu tượng cần cho giao diện. Khi mở lại phiên, đọc ngược theo khối 32 KiB, dừng ở tối đa 160 tin hoặc 700.000 ký tự dữ liệu giao diện. Các dòng JSON quá 4 MB bị bỏ qua khi hiển thị. Không cắt tệp JSONL của Pi. Giao diện giữ tối đa khoảng 240 khối nội dung khi dùng liên tục.
- Trong Hồ sơ và hệ thống, “Tiết kiệm token” mặc định bật. Phần hướng dẫn hệ thống của Pi được thay bằng chỉ dẫn ngắn trên điện thoại. Hồ sơ, khai báo công cụ, xác nhận, Skills và AGENTS.md vẫn hoạt động theo cấu hình. Có thể tắt khi làm việc phức tạp cần phần hướng dẫn Pi đầy đủ. Không tự cắt lượt hội thoại gửi tới API.
- “Ưu tiên ít RAM” mặc định tắt. Tùy chọn này truyền --optimize-for-size cho Node. Có thể làm chậm một số tác vụ. Nếu Pi không khởi động với tùy chọn này, tắt lại trong Hồ sơ và hệ thống.
- “Giữ Pi 60 giây” vẫn là tùy chọn. Phiên chờ được đóng khi Android báo app đã ẩn hoặc có áp lực bộ nhớ. Tác vụ đang chạy được giữ như trước. Đã xử lý việc bộ hẹn giờ giữ tham chiếu tới phiên cũ. Hạn chế làm mới lúc ứng dụng ở nền, gom các mảnh văn bản khi truyền sang giao diện, dừng quét tệp dư thừa và bỏ ghi lại các tệp khởi động nếu nội dung không đổi.
- Khi chế độ xác nhận bật, chỉ lập danh sách tệp trước khi cho phép thao tác có thể ghi. Khi tắt xác nhận, vẫn cần quét trước để phát hiện tệp thay đổi. Vẫn giới hạn 3.000 mục ở độ sâu 6 và hiển thị 12 tệp mới nhất.
- Chạm dòng thống kê dưới phản hồi mới để xem thời gian Pi sẵn sàng (ms). Bao gồm chuẩn bị môi trường sau khi cài và chờ RPC, chưa bao gồm phản hồi mạng. Đây là số đo từ app. Chi phí khi có là ước lượng của Pi.
- Sửa thao tác Dừng khi nhập hoặc xuất tệp lớn, tránh giữ tên tệp xuất cũ và tránh trùng tên khi nhập nhiều tệp. Thao tác Dừng trong lúc ghi ra ngoài có thể để lại bản sao chưa đầy đủ. Tệp gốc vẫn ở /work.

### Phạm vi thử nghiệm

Chromium headless 375 px, tải cục bộ và mô phỏng cầu nối Android. Trung vị 7 lượt sau một lượt làm nóng. Trang sẵn sàng 33 → 23 ms. Dựng 160 tin giả lập 63 → 24 ms. So sánh không bao gồm khởi tạo WebView Android và phản hồi từ model.

Node 22.22.0 Linux x86-64, không PRoot. Đo khi get_state trả về, trung vị 5 lượt sau một lượt làm nóng. Chế độ ít RAM so với mặc định trên cùng bản mới cho RSS tiến trình Node 95,5 so với 104,4 MiB, thời gian khởi động 279 so với 239 ms. Đây là thử nghiệm tùy chọn. Trong lần thử khác, thời gian khởi động Node mặc định giữa 0.4 và 0.5 gần ngang nhau (226 và 224 ms).

Một yêu cầu mở phiên mới gửi “Test”, cùng hồ sơ Kaiser Drak và mô tả công cụ, qua máy chủ mô phỏng cục bộ. Dùng gpt-tokenizer o200k_base để so sánh JSON gồm messages và tools, được 1.332 → 794 token tham chiếu. Không tính token phản hồi, không phải mức giảm hóa đơn hoặc số token thực của DeepSeek. Không đo được pin hoặc RAM toàn bộ điện thoại trong máy build.

## Tính năng kế thừa từ 0.4

Mở menu góc trái → Hồ sơ và hệ thống. Nhấn Dùng Kaiser và Drak hoặc viết hồ sơ riêng, sau đó Lưu hồ sơ và tùy chọn. Mỗi lần chạy, Pi đưa hồ sơ vào lời nhắc hệ thống. Nội dung này lưu cục bộ trong tùy chọn app và được gửi tới API, kể cả khi đổi nhà cung cấp. Không ghi mật khẩu hoặc key vào hồ sơ. Xóa hồ sơ và lưu để ngừng gửi. Các phiên vẫn riêng biệt và chia sẻ thư mục /work.

- Mặc định hỏi trước mỗi lệnh Bash và mỗi lần ghi, sửa file qua các công cụ Pi. Hộp xác nhận hết hạn sau 120 giây. Kiểm tra nội dung trước khi đồng ý. Đây là xác nhận ở lớp công cụ, không thể chặn từng thao tác bên trong script. PRoot không cách ly hoàn toàn.
- Có thể giữ tiến trình Pi tối đa khoảng 60 giây sau mỗi lượt trong cùng phiên. Mặc định tắt. Vào Hồ sơ và hệ thống để kiểm tra trạng thái, RAM của tiến trình Android (không tính các tiến trình con) và bộ nhớ khả dụng. Dừng ngay khi muốn. Hệ điều hành có thể kết thúc tiến trình sớm.
- Có thể soạn tệp /work/AGENTS.md và tạo hoặc sửa SKILL.md trong thư mục kỹ năng của Pi. Bật đọc AGENTS.md và nạp Skills riêng rồi lưu. Chỉ dùng nội dung đáng tin cậy. Tùy chọn chưa lưu sẽ mất khi điều hướng sang trang khác.
- Kết nối từng thư mục Android, chọn chỉ đọc hoặc đọc ghi. Chạm thư mục để nhập bản sao từng tệp ở cấp đầu (tối đa 500 tệp hiển thị). Để xuất bản sao sang thư mục đã cấp quyền ghi, mở /work và nhấn biểu tượng thư mục có mũi tên cạnh tệp. Không tự đồng bộ. Thu hồi quyền bằng nút ngắt kết nối.
- Cập nhật Pi tải bản latest từ npm, bỏ qua install scripts, kiểm tra CLI và RPC rồi dùng thư mục riêng. Có nút quay lại Pi 1.12.0 gốc. Phiên bản mới có thể không tương thích với Node đi kèm, định dạng session hoặc RPC. Cần mạng và dung lượng trống. Bản cũ có thể còn trên máy.
- Sao lưu .pp4 lưu hệ thống Debian, thư viện, tệp cá nhân và hội thoại. Không lưu key trong Keystore, quyền thư mục, tùy chọn Android, hồ sơ, tên phiên trong ứng dụng hoặc thống kê bổ sung. Tệp không mã hóa. Chỉ dùng bản sao tin cậy do chính anh tạo vì có chứa chương trình thực thi. Phục hồi thay toàn bộ môi trường, chọn lại Pi gốc và giữ bản cũ trong vùng dữ liệu riêng, có thể tốn thêm dung lượng. Đừng xóa dữ liệu app. Lưu tệp quan trọng riêng trước khi thử.
- Đã thử trên máy build với API mô phỏng, Chromium, JVM và đối chiếu dữ liệu. Cần thử trên Android thật cho quyền thư mục, quản lý RAM, khôi phục, cập nhật npm và hộp xác nhận. Hãy sao lưu trước khi cập nhật.

## Tính năng từ 0.3

- Tên bước tóm tắt thao tác theo công cụ và lệnh. Bấm thẻ để xem lệnh và kết quả. Các bước liên tiếp được gom cùng nhau.
- Tệp mới hoặc đã sửa hiện sau câu trả lời. Chạm thẻ để lưu bản sao qua trình chọn tệp Android. Thẻ luôn trỏ tới bản hiện tại trong /work. Bản thử so sánh kích thước và thời gian sửa, duyệt tối đa 3.000 mục, sâu 6 cấp, bỏ qua tệp ẩn và một số thư mục thư viện. Hiện tối đa 12 tệp mỗi lượt. Nếu thiếu tệp, mở /work.
- Đồng hồ hiển thị khi thực thi. Dòng thống kê cuối lượt có thời gian, số token model báo và tỷ lệ ngữ cảnh theo Pi khi có dữ liệu. Bấm để xem chi phí ước tính và số token ngữ cảnh. Với model tùy chỉnh, giới hạn mặc định của Pi có thể khác nhà cung cấp. Lượt cũ trước khi nâng cấp không có đầy đủ thống kê.
- Thinking chỉ hiện khi model gửi nội dung Pi cho phép hiển thị. Không khôi phục nội dung đã ẩn. Giới hạn hiển thị 12.000 ký tự mỗi phản hồi.
- Kiểm tra giao diện với CHROME=/path/to/chromium python3 test_ui.py. Máy chủ trong test_rpc.py chạy cục bộ với dữ liệu giả.

## Sử dụng

- Chạm PocketPi ở thanh trên để chọn DeepSeek Flash, DeepSeek V4 Pro hoặc máy chủ HTTPS hỗ trợ OpenAI Chat Completions dạng stream và gọi tool. Nhập base URL (thường kết thúc bằng /v1), không thêm /chat/completions. Khi đổi máy chủ phải nhập lại key và app sẽ tạo phiên mới. Khi mở lại phiên cũ trên máy chủ khác, lịch sử của phiên có thể được gửi tới máy chủ mới.
- Tùy chọn lưu key sử dụng AES-GCM trong Android Keystore. Nếu bỏ chọn, key chỉ được app giữ trong RAM khi chạy. Key sẽ được truyền cho Pi. Lưu key không bảo vệ khỏi mã độc chạy cùng quyền. Chỉ dùng key giới hạn và dữ liệu đáng tin cậy.
- Nút góc trái mở danh sách hội thoại. Nút bút góc phải tạo phiên mới. Pi lưu lịch sử từng phiên. Giao diện đọc tối đa 160 tin gần nhất trong giới hạn bộ nhớ. Nội dung trò chuyện và tệp trên máy không mã hóa riêng. Các phiên dùng chung /work.
- Dấu cộng nhập bản sao của một hoặc nhiều file. Mở /work để duyệt thư mục, chạm tên file để đưa đường dẫn vào yêu cầu, chạm mũi tên tải xuống để lưu bản sao. Mỗi thư mục hiện tối đa 500 mục.
- Chạm thẻ lệnh để xem tham số và kết quả rút gọn. Chạm nút vuông để dừng. Tác vụ khởi chạy dịch vụ thông báo tạm thời, có thể bị Android dừng khi đổi ứng dụng. Tác vụ AI tối đa 10 phút. Số token và chi phí ước tính lấy từ Pi khi có, có thể khác hóa đơn thực.
- Trong Cài đặt có giao diện sáng/tối và Kiểm tra ngoại tuyến. Bài thử tạo lại /work/PocketPi-demo.xlsx. Chưa có terminal tương tác. Với thiết bị mới cần 900 MB trống sau cài đặt.

## Build từ source

Ứng dụng Kotlin dùng WebView cục bộ để hiển thị giao diện, không mở trang web bên ngoài. Nội dung Markdown được lọc với DOMPurify. Nguồn UI và thư viện đã có sẵn trong assets/ui. Chạy lệnh sau trên Linux có JDK 21, zip, unzip, Android build-tools 36, android.jar 35 và Kotlin 2.1.21. Dùng runtime từ APK đã phát hành. Khóa ký riêng không kèm mã nguồn. Khi tự build dùng khóa khác thì không thể cài đè bản phát hành.

```sh
unzip -o PocketPi-0.7.apk 'assets/base.gz' 'assets/voice/*' 'lib/*'
export TOOLS="$ANDROID_HOME/build-tools/36.0.0"
export ANDROID_JAR="$ANDROID_HOME/platforms/android-35/android.jar"
export KOTLIN=/path/to/kotlinc
export KS="$PWD/private.p12" KSPASS="$PWD/password"
umask 077
openssl rand -hex 24 > "$KSPASS"
keytool -genkeypair -keystore "$KS" -alias pocket -keyalg RSA -keysize 3072 -validity 3650 -storepass:file "$KSPASS" -dname 'CN=Personal build'
bash build.sh
```

Test giao diện dùng Python Playwright và Chromium. Test RPC cần Node >=22.19 và Pi từ runtime. Chỉ dùng máy chủ giả lập cục bộ. Chưa có kiểm thử Android vật lý cho v0.7. Runtime gồm Debian bookworm ARM64, PRoot từ Termux, Pi 1.12.0, Node 22.22, Python 3.12.15 và XlsxWriter. File nguồn và thông tin đóng gói runtime tham khảo bản 0.1. Lưu ý PRoot không phải sandbox bảo mật. Không chạy script hoặc mở repo không tin cậy.
Để thử RPC, sau khi lấy assets/base.gz, chạy python3 unpack.py một lần trong thư mục chưa có root, rồi python3 test_rpc.py.
