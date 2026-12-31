# Kế hoạch tách Main.kt

**Trạng thái: đã tách xong ngày 31/12/2026, còn chờ thử trên điện thoại.** Test khóa là `tests/TestMain.kt`, mốc ở `tests/golden/`.

Cách tách: mỗi tệp là các hàm mở rộng của `Main` (`fun Main.xxx`), chép nguyên văn. Biến dùng chung vẫn ở `Main`. Cách này ít rủi ro nhất; tách thành lớp riêng để sau.

Trước khi tách, `Main.kt` dài 641 dòng, viết nén, và lớp `Main` đang ôm gần như mọi việc. Riêng `launch()` dài khoảng 140 dòng. Mục tiêu: mỗi tệp một việc, không đổi hành vi.

## Cấu trúc đích
| Tệp | Nhận từ Main.kt |
|---|---|
| `Main.kt` | Vòng đời màn hình, WebView, `Bridge` chia việc |
| `Runner.kt` | Service thông báo |
| `History.kt` | `history`, `sessions`, `thinking`, `newestLines` |
| `Settings.kt` | `settings`, `options`, `secure`, các tùy chọn |
| `Workspace.kt` | `local`, `files`, `scan`, nhập và xuất tệp |
| `Folders.kt` | `tree`, quyền thư mục Android |
| `Backup.kt` | `archive` |
| `PiProcess.kt` | `launch`, `retire`, `kill`, `Warm`, `approve` |

## Thứ tự
1. **Khóa hành vi:** viết test cho phần logic thuần (`newestLines`, `thinking`, kiểm tra đường dẫn) trên code hiện tại.
2. **Phần dễ:** `Runner`, `History`, `Workspace`.
3. **Phần vừa:** `Settings`, `Folders`, `Backup`.
4. **Phần khó, làm cuối:** `PiProcess`, vì có nhiều luồng và biến dùng chung.

Mỗi bước một commit, test xanh mới đi tiếp. Lỗi trong [Tồn đọng](ton-dong.md) giữ nguyên, sửa ở commit riêng.

## Rủi ro
Từ bước này bytecode sẽ khác bản gốc, nên không còn cách so mã băm. Phần chạm Android phải thử trên điện thoại thật: cài Debian, chat, xác nhận, dừng, nhập xuất tệp, sao lưu, giọng nói.
