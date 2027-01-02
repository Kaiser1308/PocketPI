# Hiệu năng

## Tăng tốc Linux, đo trên điện thoại
Ngày 02/01/2027, OPPO CPH2699 (SM6450), Android 17, trong một app đo riêng có Debian sạch. Trung vị 7 lượt, hai kiểu chạy xen kẽ. "Bật" là bỏ `PROOT_NO_SECCOMP=1`: PRoot chỉ chặn lệnh hệ thống cần đổi.

| Việc | Tắt | Bật |
|---|---|---|
| Pi sẵn sàng (`get_state`) | 1.031 ms | 813 ms |
| Chạy 50 lệnh nhỏ | 412 ms | 203 ms |
| `node -e 0` | 154 ms | 72 ms |
| `python3 -c 'import json,ssl,sqlite3'` | 242 ms | 138 ms |
| `find /usr` | 1.065 ms | 439 ms |
| `git add`, `commit`, `fsck` 300 tệp | 2.834 ms | 1.950 ms |

Chạy một lượt mỗi kiểu, kết quả in ra giống hệt: quyền tệp, hard link, symlink, FIFO, bộ nhớ chung, SQLite WAL, `apt install`, `dpkg`, `venv` và `pip`, `npm`, `git clone` qua HTTPS, `timeout`, tín hiệu. SIGABRT không để sót tiến trình. Chưa thử: lượt chat dài với Pi thật, máy khác, bản Android khác. Vì vậy công tắc **Tăng tốc Linux** mặc định tắt.

## Đo trên máy tính
Đo ngày 31/12/2026 trên máy tính x86-64, 16 luồng. Số tuyệt đối trên điện thoại sẽ khác; ở đây chỉ tin tỉ lệ trước/sau.

## Đã đổi
| Việc | Trước | Sau | Đo bằng |
|---|---|---|---|
| Quét `/work` 2.500 tệp (`scan`) | 63 ms | 8 ms | JVM, trung vị 25 lượt |
| Chờ thừa sau khi tiến trình đã thoát | 63 ms | 5 ms | JVM, cách chờ của Android chép từ libcore, 24 lượt |
| Mở lịch sử 3 MB, phần luồng giao diện | 2,6 ms | 0,8 ms | JVM, trung vị 25 lượt |
| Nén bản sao lưu, 447 MB | 14,0 s CPU, 148 MB | 7,7 s CPU, 153 MB | zlib, 1 lượt |
| `classes.dex` | 3,19 MB | 0,93 MB | kích thước tệp; trong APK 1,11 → 0,43 MB |

Bộ đo JVM khá nhiễu: cùng một đoạn phân tích JSON ra 2,7 ms ở lượt này và 6,0 ms ở lượt kia. Hai dòng đầu bảng vượt xa mức đó. Tổng thời gian mở lịch sử **không giảm** (9,0 → 9,8 ms), chỉ phần làm đứng giao diện giảm.

- **Chờ tiến trình.** `Process.waitFor(timeout)` của Android ngủ từng 100 ms rồi hỏi lại. Luồng canh giờ 10 phút vì vậy thức khoảng 10 lần mỗi giây suốt lượt chat, và cuối lượt phải chờ thừa. `exits()` chờ đúng lúc tiến trình thoát.
- **Cuối lượt.** Quét `/work` trong lúc chờ Pi thoát, không nối tiếp nữa.
- **Luồng giao diện.** Đóng gói JSON ở luồng gọi. `options()` đo PSS ở luồng riêng. Danh sách phiên chỉ hỏi ngày sửa của mỗi tệp một lần thay vì mỗi lần so sánh; 2,1 → 1,5 ms với 300 phiên, nằm trong mức nhiễu.
- **Sự kiện của Pi.** `tool_execution_update`, `turn_end` và `agent_end` không còn bị phân tích JSON, vì app không dùng. Mỗi `agent_end` 577 KB tốn 3–6 ms trên JVM.
- **R8** (`scripts/r8.pro`) chỉ bỏ mã không ai gọi, gần như toàn bộ là thư viện Kotlin. Không đổi tên, không viết lại mã, giữ nguyên code app, JSch và Bouncy Castle. APK 224 MB chỉ nhỏ đi khoảng 0,7 MB; phần lớn dung lượng là `base.gz` và model giọng nói.

## Đã thử rồi bỏ
Pi thật, Node 22.22.0, PRoot 5.4 trên máy tính, API giả, các bản chạy xen kẽ. Hai bản giống hệt nhau đã lệch nhau tới 9 ms, nên chênh lệch nhỏ hơn thế không tính.

| Thử | Sẵn sàng, gốc → thử | Kết luận |
|---|---|---|
| Thêm `package.json` cạnh mã Pi để Node khỏi tìm hụt 390 lần | 424–433 → 431 ms | Không lợi |
| `--v8-pool-size=1` | 424–433 → 466 ms | Chậm hơn |
| `PI_OFFLINE=1` | 395–396 → 397 ms | Không nhanh hơn. Bớt khoảng 9% CPU nhưng Pi ngừng cập nhật danh mục model |

Các cờ `--single-threaded`, `--max-lazy`, `--no-opt`, `--no-sparkplug` và đổi kích thước semi-space đều không nhanh hơn trong lượt thử nhanh không có PRoot. Giải mã model giọng nói trong `asr.js` tốn khoảng 0,25 giây cho cả 44 MB, chạy ở worker lúc đang ghi âm, nên để nguyên.

`NODE_COMPILE_CACHE` đang có ích: không PRoot, lần đầu khoảng 400 ms, các lần sau khoảng 285 ms.

## Chưa đo
Cài Debian, ngưỡng gộp chữ khi stream (60 ms hoặc 512 ký tự), giải mã Keystore trong `onCreate`, dựng giao diện trong `app.js`. Stream của Pi chỉ gửi phần chữ mới, không gửi lại cả câu trả lời.

## Cần đo trên điện thoại
1. **Tăng tốc Linux** với Pi thật: vài lượt chat dài, dùng hằng ngày. Ổn thì đổi mặc định thành bật.
2. **Khởi động Pi:** gửi 10 lượt ngắn, đọc dòng "Khởi động Pi · … ms" dưới câu trả lời, bỏ lượt đầu, lấy trung vị.
3. **Cuối lượt:** thời gian từ lúc trả lời xong tới lúc nút gửi hiện lại, với `/work` ít tệp và khoảng 2.000 tệp.
4. **Pin và CPU** của app trong một lượt dài: `adb shell top -H -p <pid>` trước và sau.
5. **RAM:** `adb shell dumpsys meminfo vn.pocketpi.lab`, cộng RSS của `proot` và `node`.
6. **Bản đã qua R8:** mở app, chat, SSH bằng mật khẩu và bằng khóa, ghi âm, sao lưu rồi phục hồi.

## Đo lại
```sh
tests/bench/app.sh                       # Kotlin, bản hiện tại
mkdir -p /tmp/cu && git archive COMMIT app/src | tar x -C /tmp/cu && tests/bench/app.sh /tmp/cu/app/src   # bản cũ
PATH=/đường/dẫn/node-22.22.0/bin:$PATH PROOT=/đường/dẫn/proot \
  python3 tests/bench/pi.py 20 goc=app/assets/ui/start goc2=app/assets/ui/start moi=/tmp/start-moi
```
Luôn chạy bản gốc hai lần để biết độ nhiễu. Thêm `--strace` (bỏ `PROOT`) để đếm syscall. Đừng đo khi bộ test đang chạy.
