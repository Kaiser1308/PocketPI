# Nghiệm thu trên điện thoại

Dùng dữ liệu giả. Máy thử: Android 17. Ghi kết quả kèm ngày và phiên bản. Chưa có log thật thì không ghi "đã thử".

**Trước khi thử:** xuất tệp quan trọng. Không gỡ app đang dùng. Bản thử dùng tên gói riêng, nên không kiểm được việc nâng cấp dữ liệu.

- [ ] **Cài đè** (chỉ khi cùng chữ ký): phiên và tệp cũ còn nguyên.
- [ ] **Cài Debian:** cài mới, tắt app giữa chừng, mở lại cài tiếp. Kiểm tra ngoại tuyến đạt.
- [ ] **Chat:** tạo tệp Excel bằng Python, tệp hiện trong `/work` và xuất ra được.
- [ ] **Xác nhận:** từ chối thì lệnh không chạy.
- [ ] **Cài thêm công cụ:** `apt update`, cài một gói nhỏ; cài một thư viện Python trong venv. Mở lại app vẫn dùng được.
- [ ] **API key:** lưu key, đóng hẳn app, mở lại vẫn dùng được. Bảo Pi đọc `/proc/self/environ`: phải bị chặn.
- [ ] **Máy chủ riêng** (nếu dùng): chat được bằng key thật.
- [ ] **Quyền:** Hết lượt này, Cho phép hết lượt tới, Toàn quyền. Lượt sau hỏi lại đúng như đã chọn.
- [ ] **SSH:** thử đăng nhập bằng mật khẩu và bằng khóa, vân tay khớp với `ssh-keygen -lf` trên server. Nhờ Pi xem một thư mục, tải một tệp về, bấm Dừng khi lệnh đang chạy. Đóng mở lại app vẫn dùng được mẫu.
- [x] **Kho ghi chú, nối và lưu:** 31/12/2026, bản 0.10.0: nối bằng fine-grained token, tải 7 tệp về, Pi lưu một ghi chú, commit lên GitHub đúng nội dung.
- [ ] **Xem tệp:** chạm thẻ `.md`, chạm đường dẫn trong `INDEX.md`, lưu ra điện thoại. Mở Excel, Word, ảnh.
- [ ] **PDF và HTML** (không thử được trên máy tính): PDF nhiều trang, cuộn nhanh, chạm phóng to, PDF có mật khẩu. HTML có JavaScript chạy được, nút Back về lại app, trang dùng CDN báo đã chặn.
- [ ] **Kho ghi chú, hai chiều:** sửa một ghi chú trên máy tính, bấm Đồng bộ ngay, điện thoại có bản mới. Tắt mạng, nhờ Pi lưu tiếp, bật mạng, lượt sau tự đẩy lên.
- [ ] **Gọi nhanh khi đang bận:** đang chạy việc dài, rồi lần nữa khi đang chờ xác nhận, về màn hình chính và thử ba lối tắt, hai vùng widget. Tác vụ và hộp xác nhận phải còn.
- [ ] **Gọi nhanh khi rảnh:** Việc mới hiện bàn phím, cả khi app chưa chạy lẫn ở nền. Bấm mic lần đầu hỏi quyền, cho phép xong thì nghe luôn. Nói hai lần liên tiếp từ widget vẫn chung một phiên; chỉ Việc mới đổi phiên.
- [ ] **Widget:** kéo ngang, đổi sáng tối, còn chạy sau khi khởi động lại máy. Lối tắt của bản preview mở đúng bản preview.
- [ ] **Tự cuộn và bảng trượt:** Pi trả lời dài thì màn hình bám cuối; vuốt lên thì đứng yên, vuốt về cuối thì bám lại. Cuộn trong Cài đặt không đóng bảng, kéo phần đầu xuống thì đóng. Nút Back đóng bảng trước.
- [ ] **Mạng:** Wi-Fi, di động, VPN, mất mạng.
- [ ] **Giọng nói khi tắt mạng:** một câu tiếng Việt, một câu tiếng Anh. Chữ vào ô nháp, không tự gửi.
- [ ] **Vòng đời:** đang chạy thì chuyển app rồi quay lại. Bấm dừng lúc khởi động và lúc đang chạy. Sau đó PRoot và Node phải thoát hết.
- [ ] **Thư mục Android:** chỉ đọc, đọc ghi, thu hồi quyền.
- [ ] **Sao lưu và phục hồi:** tạo `.pp4`, phục hồi, dữ liệu đúng.
- [ ] **Đổi nhà cung cấp:** tạo phiên mới, key cũ không bị chuyển sang.
