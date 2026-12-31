# PocketPi

Máy tính bỏ túi có AI trên Android: vỏ Kotlin + WebView bọc agent Pi chạy trong Debian/PRoot. Dùng cá nhân. Trả lời chủ dự án bằng tiếng Việt, gọi "anh", xưng "em".

## Đọc trước khi
- **đề xuất hoặc thêm tính năng:** `docs/quyet-dinh.md` (điều đã chốt, đừng hỏi lại) và `docs/lo-trinh.md`
- **sửa code app:** `docs/kien-truc.md`
- **build, ký, sửa test:** `docs/phat-trien.md`
- **sửa lỗi:** `docs/ton-dong.md`
- **thử trên điện thoại:** `docs/nghiem-thu-android.md`

## Quy tắc
- Dữ liệu trên điện thoại của anh là thật. Bản thử cài song song bằng tên gói riêng; chỉ cài đè lên `vn.pocketpi.lab` khi APK cùng chữ ký và anh đồng ý.
- Xong một thay đổi khi `scripts/test.sh` xanh. Nếu mốc trong `tests/golden/` đổi, giải thích từng dòng đổi.
- Báo rõ đã thử ở đâu: máy tính, API giả, hay điện thoại thật.
- API key, khóa ký và link chat riêng nằm ngoài git.
- `retire()` và `launch()` dùng chung khóa trên `Main`; giữ nguyên khi đụng tới `idle`.
- Lượt chat kết thúc ở `agent_settled`, không phải `agent_end`.
- Đổi hành vi thì cập nhật `docs/lich-su-thay-doi.md` và tài liệu liên quan trong cùng commit.
