# Kiến trúc

```
WebView (app.js)
   │ Native.post({a: ...})        ▲ receive({type, v})
   ▼                              │
Main.kt ─ nhận lệnh từ giao diện, chia cho các tệp bên dưới
   │ stdin                        ▲ stdout, JSON từng dòng
   ▼                              │
PRoot → Debian → start → node Pi --mode rpc ──HTTPS──► API AI
                            └─ read, write, edit, bash
```

## Sửa gì ở đâu
| Muốn sửa | Tệp |
|---|---|
| Giao diện | `app/assets/ui/index.html`, `app.css`, `app.js` |
| Lệnh từ giao diện (`Bridge`), vòng đời màn hình | `app/src/Main.kt` |
| Chuẩn bị, chạy, dừng, giữ tiến trình Pi, hộp xác nhận | `app/src/PiProcess.kt` |
| Tùy chọn, API key, hồ sơ, AGENTS.md và skills | `app/src/Settings.kt` |
| Danh sách phiên, đọc lịch sử chat | `app/src/History.kt` |
| Tệp trong `/work`, nhập và xuất | `app/src/Workspace.kt` |
| Thư mục Android đã cấp quyền | `app/src/Folders.kt` |
| Thông tin mạng Android, chia sẻ cho Pi | `app/src/Network.kt` |
| Cài gói Debian giúp Pi | `app/assets/ui/pocket-install` |
| Sao lưu, phục hồi | `app/src/Backup.kt` |
| Xem tệp trong app | `app/src/Viewer.kt`, `app/src/Office.kt`, `fileView()` trong `app.js` |
| Kho ghi chú, đồng bộ GitHub | `app/src/Notes.kt`, `notesView()` trong `app.js` |
| Trạng thái dùng chung, gửi việc cho Pi | `app/src/Core.kt` |
| Bảng nói, nút nguồn | `app/src/Talk.kt`, `app/assets/ui/talk.*` |
| Widget, lối tắt của icon | `app/src/Quick.kt`, `app/res/`, hàm `quick()` trong `app.js` |
| Câu xác nhận bằng giọng nói; giữ Runner tới khi đọc xong vì Android 17 tắt tiếng app ở nền | `app/src/Say.kt` |
| Thông báo khi đang chạy; khi xong, khi cần duyệt | `app/src/Runner.kt`; `app/src/Notify.kt` |
| Cài Debian, kiểm tra thành phần | `app/src/Runtime.kt` |
| Ghi âm | `app/src/Voice.kt` |
| Nhận dạng giọng nói | `app/assets/ui/asr.js` (TinyASR), `app/src/Ears.kt` (Google, khi bật) |
| Khối sáng của bảng nói | `app/assets/ui/orb.js` |
| Lời nhắc hệ thống, tham số chạy Pi | `app/assets/ui/start` |
| Mức quyền, hỏi trước khi chạy lệnh | `approve()` và `question()` trong `PiProcess.kt`, `app/assets/ui/approve.mjs` |
| Mẫu server, lưu và dùng mật khẩu, danh sách bí mật cần che (`secrets()`) | `app/src/Servers.kt` |
| Luật của mục tiêu: trạng thái, phiên bản, điều kiện xong | `app/src/GoalRules.kt` |
| Lưu mục tiêu, lần thử, bằng chứng, đề xuất | `app/src/GoalStore.kt` |
| Chạy lượt Pi cho mục tiêu, điểm nối nghiệm thu | `app/src/GoalController.kt` |
| Khảo sát trước khi làm: hạn mức, cửa chỉ đọc, đọc và duyệt đề xuất | `app/src/GoalSurvey.kt` |
| Lệnh nào chắc chắn chỉ đọc | `app/src/ReadOnly.kt` |
| Chấm tiêu chí của mục tiêu; chấm rồi ghi vào store | `app/src/GoalCheck.kt`; `app/src/GoalReview.kt` |
| Kết nối SSH (JSch) | `app/src/Ssh.kt` |
| Công cụ `ssh` cho Pi | `app/assets/ui/ssh.mjs` |
| Nhận API key, giữ nó khỏi tiến trình con | `app/assets/ui/guard2.cjs` |
| Quyền Android, phiên bản | `app/AndroidManifest.xml` |

Các tệp Kotlin này là hàm mở rộng của `Core` (`fun Core.xxx`). Biến dùng chung như `busy`, `proc`, `idle` khai báo trong `Core.kt`. `Core` sống theo tiến trình của app; `Main` chỉ là giao diện gắn vào qua `core.ui` và có thể không tồn tại. `retire()` và `launch()` phải cùng khóa trên `Core` khi đụng tới `idle`. Lấy tiến trình khỏi `idle` thì gán `proc` ngay trong khóa, để lúc nào Dừng cũng thấy nó.

`marked`, `purify` và `lucide` trong `app/assets/ui/` là thư viện đóng gói sẵn, không sửa tay.

## Một lượt chat
1. `app.js` gửi `send`, `Bridge.post` gọi `launch(msg)`. `launch` mở một `job` giữ Core rồi chạy `runPi`.
2. `runPi` cài Debian nếu thiếu, chép `start`, `guard2.cjs`, `approve.mjs`, `pocket-install` vào `/opt/pocket`, ghi `models.json` và DNS, rồi chạy PRoot.
3. Key đi qua dòng stdin đầu tiên, xem [Đường đi của API key](#đường-đi-của-api-key). `start` rồi `exec` Node.
4. App gửi `get_state`, kiểm tra đúng model và chờ `POCKET_GATE_READY` để chắc bước xác nhận đã nạp, rồi mới gửi `prompt`. Trước khi Pi nhận `prompt`, mọi sự kiện đều là của lượt cũ: bỏ qua, câu xin duyệt thì từ chối.
5. Pi gọi API và công cụ. App đổi sự kiện của Pi thành `delta`, `tool`, `result`, `answer` cho giao diện.
6. Gặp `agent_settled` (không phải `agent_end`, vì Pi còn có thể thử lại), app lấy thống kê, quét `/work` tìm tệp mới rồi gửi `run`.

`start` được chép vào Debian với tên `start2`.

## Dừng tiến trình
Đóng stdin trước, chờ tối đa 3 giây, rồi gửi **SIGABRT**. Kết quả thử với PRoot 5.4 trên máy tính, khi SIGQUIT bị chặn như lúc chạy từ Java:

| Tín hiệu | PRoot | Tiến trình con |
|---|---|---|
| SIGABRT | thoát | dọn sạch |
| SIGQUIT (0.7) | không nhận | còn chạy |
| SIGTERM rồi SIGKILL (0.8 gốc) | thoát | còn chạy |

Chưa thử trên điện thoại. Việc mới phải chờ tiến trình cũ thoát (`awaitRetired`).

Chờ tiến trình bằng `exits()`, đừng dùng `waitFor(timeout)`: bản của Android thăm dò mỗi 100 ms.

## Gọi nhanh
Widget và lối tắt chỉ mở `Quick`, Activity không exported. `Quick` giữ lệnh trong RAM rồi mở `Main` (`CHAT`, `FILES`) hoặc bảng nói `Talk` (`TALK`, `MIC`, `NEW`). Cả hai phải exported nên không bao giờ đọc lệnh từ intent. Đừng trỏ lối tắt thẳng vào Main: Android gắn `CLEAR_TASK` cho lối tắt tĩnh, Main sẽ bị hủy và tác vụ đang chạy dừng.

`Talk` nhận `ACTION_ASSIST`, đủ để Android cho chọn làm trợ lý mặc định. Không dùng `VoiceInteractionService` vì hệ thống giữ nó chạy thường trực. Bảng chỉ tự nghe khi lệnh tới từ `Quick`. Phiên mới chỉ tạo lúc gửi, nên hủy giữa chừng không đổi phiên. Rời bảng là hủy.

Lượt gửi từ bảng nói có `turn.quiet`: hủy Main không dừng lượt đó, xong thì báo bằng thông báo. `turn` giữ sự kiện của lượt đang chạy; Main mở giữa chừng đọc tệp phiên tới `turn.from` rồi phát lại phần này, nên không hiện hai lần. Câu chờ duyệt nằm ở `core.ask`, không thuộc màn hình nào; đóng Main không tính là trả lời.

Màu widget trong `app/res/values*/colors.xml` chép từ `app.css`; đổi một nơi thì đổi nơi kia.

## Thông tin mạng
`PocketNetwork.snapshot` đọc từ Android, không quét mạng. Mặc định chỉ hiện trong app. Khi được phép, app ghi `/tmp/pocket-network.json` trước mỗi lượt chat và báo cho Pi qua `NETWORK_BRIDGE=1`. Tắt quyền thì tệp bị xóa, nhưng thông tin đã gửi trong hội thoại cũ vẫn còn.

## Cài Debian
`base.gz` là định dạng riêng, đọc tuần tự: loại, tên, kích thước, nội dung. `Debian.install` ghi vào `stage`, bỏ qua khối 64 KiB đã đúng, kiểm tra thành phần rồi mới đổi tên thành `debian`. Bị ngắt giữa chừng thì bản đang dùng không bị ảnh hưởng.

## Dữ liệu
Tính từ `filesDir` của app:

| Đường dẫn | Nội dung |
|---|---|
| `debian/` | Hệ thống Debian |
| `debian/work/` | `/work`, dùng chung mọi phiên |
| `debian/root/<phiên>.jsonl` | Hội thoại, do Pi ghi |
| `debian/root/.pocket-v2/` | Cấu hình và skills của Pi |
| `run-<phiên>-<thời điểm>.json` | Thống kê từng lượt |
| `stage/`, `restore-*/`, `previous-*/` | Bản cài dở, bản đang phục hồi, bản cũ |
| `../databases/goals.db` | Mục tiêu, không nằm trong `.pp4` và không lên kho ghi chú |

API key nằm trong SharedPreferences, mã hóa AES-GCM bằng khóa của Android Keystore. Không chọn lưu thì key chỉ ở trong RAM của app.

## Đường đi của API key
1. App ghi key vào dòng stdin đầu tiên. `start` đọc bằng biến shell, **không export**, rồi chuyển qua fd 3.
2. `guard2.cjs` đọc fd 3 rồi đóng ngay, gán vào `process.env` lúc chạy. Nhờ vậy key không có trong `/proc/<pid>/environ`. Nó cũng bỏ key khỏi mọi tiến trình con.
3. `models.json` của máy chủ riêng chỉ ghi `$POCKET_KEY`. Phải có dấu `$`, nếu không Pi gửi nguyên chữ `POCKET_KEY` làm key.
4. `read` chạy không cần hỏi, nên `approve.mjs` chặn nó đọc `/proc`, `/dev`, `/sys`, kể cả qua symlink. `approve.mjs` luôn được nạp, kể cả khi toàn quyền.

## Quyền
`approve.mjs` luôn gửi yêu cầu, app quyết định hỏi hay tự đồng ý, nên đổi mức quyền không phải khởi động lại Pi. `perm=full` lưu trong tùy chọn. "Hết lượt" chỉ nằm trong `grants` (`all`, `local`, `ssh<số>`) và bị xóa khi lượt chat kết thúc hoặc bấm Dừng.

## SSH
1. `start` nhận `SERVERS`: số, tên, địa chỉ, tài khoản, ghi chú. Có mẫu thì mới nạp `ssh.mjs`.
2. Pi gọi công cụ `ssh`, `ssh.mjs` gửi yêu cầu qua `ctx.ui.input` với tiêu đề `pocket-ssh`. Không có cổng localhost.
3. `sshCall` kiểm tra tham số, hỏi theo mức quyền, giải mã mật khẩu, chạy lệnh, che mật khẩu trong kết quả rồi trả lời. Kết nối được dùng lại trong một lượt.
4. Server lạ thì hỏi vân tay **trước khi** gửi mật khẩu, ở mọi mức quyền. Khóa server đổi thì chặn.

Mật khẩu và khóa mã hóa bằng Android Keystore như API key, không gửi về WebView và không vào Debian. `ssh.jar` do `scripts/setup-ssh.sh` tạo: JSch cộng phần Bouncy Castle nó dùng, đã bỏ `META-INF/versions` để test trên máy tính chạy đúng những lớp Android chạy.

## Xem tệp
`view` trả về đúng một loại: `text`, `image`, `pages`, `sheets`, `blocks`, `entries` hoặc `error`. Ảnh và trang PDF gửi dưới dạng `data:`, CSP của giao diện không cho ảnh từ mạng. PDF chỉ vẽ trang sắp cuộn tới. `Office.kt` đọc XML trong zip và giới hạn 80 MB mỗi mục để tránh bom nén.

HTML mở bằng `Page`, Activity không exported với WebView riêng **không có** `Native`: gắn cầu nối vào đó là trang lạ ra lệnh được cho app. Nó tự trả lời mọi yêu cầu tải nên trang không tải được gì từ mạng, chỉ đưa ra tệp cùng thư mục; `connect-src 'none'` chặn `fetch` và WebSocket. Còn hở: CSP không chặn WebRTC, và script xem được ảnh cùng thư mục. Tệp HTML nằm ngay ở `/work` thì cùng thư mục là cả `/work`.

## Kho ghi chú
`/work/kho` khớp với nhánh chính của một repo riêng tư. App gọi API GitHub, Pi chỉ đọc ghi tệp; `start` nhận `NOTES=1` để biết có kho.

- **Khi nào:** đầu lượt lấy bản mới trong lúc Pi khởi động, nhiều nhất mỗi giờ một lần và không giữ Pi quá 6 giây. Cuối lượt chỉ gọi mạng khi ghi chú có thay đổi. Lỗi thì lượt sau tự làm lại.
- **So ba bản:** lần đồng bộ trước, trên máy, trên GitHub, bằng mã blob của git. Một bên đổi thì lấy bên đó. Cả hai đổi thì bản trên máy lưu thành `ten.phone-<giờ>.md`.
- **Mốc** nằm ở `/root/.pocket-v2/kho.json`, trong Debian, để `.pp4` phục hồi nó cùng ghi chú. Đưa ra ngoài thì ghi chú cũ vừa phục hồi sẽ đè lên bản mới.
- **Ghi** bằng `createCommitOnBranch` kèm `expectedHeadOid`: repo vừa có ai sửa thì GitHub từ chối, app lấy lại rồi thử thêm một lần.
- **Xóa:** mất hơn 5 tệp cùng lúc hoặc mất cả kho thì lấy lại từ GitHub, không xóa trên đó.
- **Không gửi:** liên kết, tệp trên 5 MB, tệp chứa API key, token, mật khẩu SSH đã lưu hoặc khóa riêng. App chạy ngoài PRoot nên đi theo liên kết là đọc được dữ liệu riêng của app.

## Mục tiêu
Lưu trữ gọi qua `core.goals`, chạy qua `core.goalRuns`, cùng một bộ chấm chưa nối vào `reviewer`. Chưa có lệnh `Bridge` hay giao diện nào dùng tới.

- **Theo phiên:** mọi hàm nhận `GoalRef(phiên, id)`. Sai phiên thì như không có.
- **Ai được sửa:** `create`, `edit`, `accept`, `reject` chỉ gọi từ thao tác của anh. Thứ model viết ra chỉ đi qua `propose`, nằm chờ anh nhận và không mang hạn mức. Đây là quy ước khi gọi trong Kotlin. Lệnh của Pi có cùng quyền với app, nên `goals.db` không được bảo vệ khỏi một lệnh cố ý ra ngoài PRoot.
- **Phiên bản:** mỗi lần sửa thêm một bản, bản cũ và yêu cầu gốc còn nguyên. Sửa một tiêu chí thì bằng chứng của nó hết hiệu lực, sửa yêu cầu thì tất cả, sửa hạn mức thì không. Mục tiêu đã xong mà bị sửa thì về `READY`.
- **Một lượt:** `start(runId)` ghi trước khi gọi Pi; `finish` ghi kết quả, bằng chứng và checkpoint (trạng thái, bước kế tiếp, lý do) trong một giao dịch. Mở lại app không tự đổi gì: lượt dở vẫn `RUNNING` với `outcome` trống, phải `finish` nó (ví dụ `INTERRUPTED`) rồi mới sửa hay chạy tiếp.
- **Xong:** chỉ khi mọi tiêu chí bắt buộc có kết quả chấm mới nhất là đạt và còn hiệu lực. Chấm lại mà không còn đạt thì mục tiêu về `READY`.
- **Bí mật:** chữ anh nhập có key hoặc mật khẩu app đang giữ (từ 6 ký tự) thì bị từ chối; chữ của model và ghi chú lượt thì che rồi cắt còn 500 ký tự. Bộ lọc không nhận ra mật khẩu lạ hay kết quả SSH, nên nơi gọi không được đưa lệnh, log hay kết quả SSH vào.
- **Chạy:** `goalRuns.start(ref)` mở một `job` duy nhất cho cả mục tiêu, lượt kế là một vòng lặp trong đó. Đừng chạy lượt kế bằng `launch` hay từ callback lúc xong: `job()` xóa `cancel`, nên lệnh Dừng bấm giữa hai lượt sẽ mất. Mỗi lượt: ghi `start(runId)`, chạy `runPi`, dọn tiến trình, SSH và `grants`, nghiệm thu, rồi `finish`. Tiến trình ấm vẫn được dùng lại.
- **runId** gắn vào id của mọi RPC. Chỉ tính là `SETTLED` khi có `agent_settled` và phản hồi `final-stats` của đúng lượt. Thống kê báo lỗi, hoặc có câu trả lời mà API không cho usage (Pi ghi 0), thì token là chưa biết; quá 30 giây không trả lời thì ngắt Pi và ghi `LOST`. Token của lượt là hiệu trước và sau, vì Pi cộng dồn cả phiên.
- **Nghiệm thu:** gắn `GoalReviewer` vào `goalRuns.reviewer`. Nó chỉ được gọi sau lượt `SETTLED`, ở luồng nền, và trả về trạng thái kế, bằng chứng, lời giao cho lượt kế. Chưa gắn thì mục tiêu về `WAITING`. `goalRuns.auto` mặc định tắt và phần điều phối không giới hạn số lượt, nên chỉ bật khi đã có hạn mức.
- **Kho không ghi được** lúc đóng lượt: app báo lỗi, không chạy lượt kế, giữ kết quả trong RAM và tự ghi lại sau 5 giây, rồi thưa dần tới 5 phút một lần. `start` cũng ghi lại trước khi chạy và từ chối nếu còn nợ. `goalRuns.unsaved` cho biết mục tiêu nào đang nợ. App bị đóng lúc đó thì coi như lượt bị ngắt.
- **Dừng** đưa mục tiêu về `PAUSED`, bỏ kết quả nghiệm thu dở, và chỉ thao tác của anh mới đưa về `READY`. Dừng trước khi lượt đầu kịp mở thì mục tiêu vẫn `READY`, chưa có lượt nào. Lỗi, mất kết nối, không khởi chạy thì về `WAITING`.
- **Phục hồi `.pp4`** không đổi mục tiêu, nên có thể còn mục tiêu của phiên không có trong bản sao.
- Chỉ viết SQL có từ SQLite 3.22 (Android 9). Bản dùng khi test mới hơn nên không bắt được lỗi này.

### Chấm tiêu chí
`GoalCheck(core.work).judge(...)` chấm **mọi** tiêu chí, mỗi lần gọi: đạt, chưa đạt hoặc chưa đủ bằng chứng, kèm nguồn và dấu của đúng bản đã kiểm. Nó chỉ đọc, không chạy lệnh và không nhận câu trả lời của Pi hay mã thoát.

- **Ba nguồn:** tệp (`Opens`, `Total`), quan sát bên ngoài (`Observed`), xác nhận của anh (`Look`, hoặc chỗ app không tự biết). Tiêu chí không có phép kiểm thì chờ anh.
- **Ai chọn phép kiểm:** anh hoặc app, không lấy thẳng từ chữ của Pi. `Plan` gắn với bản mục tiêu lúc chọn; sửa tiêu chí hay yêu cầu thì phép kiểm cũ bị bỏ qua.
- **Tệp:** trong `/work`, không `..`, không liên kết, chỉ tệp thường. Nội dung và dấu SHA-256 lấy từ cùng những byte đã đọc. Trên 16 MB thì không tự mở, trên 200 MB thì không lấy dấu. Tệp sửa lần cuối trước lượt đầu của mục tiêu là tệp cũ, chưa đủ bằng chứng; giờ sửa giả được nên đây chỉ là lớp phụ. Mỗi lần chấm có hạn 30 giây, quá thì chưa đủ bằng chứng.
- **Mở được:** xlsx, docx, pptx, csv, tsv, md, txt. Loại khác (PDF, ảnh), tệp đặt mật khẩu và tệp không thấy chữ hay hình thì chờ anh.
- **Tổng:** đọc số gốc trong ô, không dùng `Office.kt` vì nó làm tròn và cắt bớt. Dữ liệu mẫu cũng nằm trong `/work` nên phải ghim bằng `pin`. Các trường hợp sau báo chưa đủ bằng chứng, không đoán:
  - công thức chưa có kết quả (openpyxl hay để vậy), số như `1.200` không rõ phần nghìn hay phần lẻ;
  - dòng tổng phụ, hoặc dòng không rõ nhãn mà bằng tổng mọi dòng còn lại, hay bằng tổng khối dòng liền từ đầu hoặc cuối bảng. Dữ liệu thật trùng hợp như 10, 20, 30 cũng phải hỏi anh;
  - dòng CSV nhiều ô hơn tiêu đề; cột chỉ có ở trang ẩn mà phép kiểm không chỉ rõ trang.
- **Tổng, chỗ app không thấy:** app không tính lại công thức, nên kết quả lưu sẵn trong ô mà sai (`SUM(B2:B2)` ghi 120) vẫn được tin. Hàng và cột ẩn vẫn được cộng. Tổng phụ nhãn lạ của nhóm chỉ có một dòng, hoặc của nhóm ở giữa bảng, có thể không bị phát hiện.
- **Quan sát:** đi qua `Watch(stopped, readings)`. `stopped` là lúc Pi dừng hẳn trong lượt (sau `agent_settled`, hoặc lúc tiến trình thoát); chỉ tính lần đọc bắt đầu **sau** lúc đó, vì đọc giữa lượt thì Pi còn đổi được trạng thái. Chỉ tính `Reading` do app tự đọc (`byApp`). Pi kể lại, hay kết quả của lệnh do Pi chọn (kể cả SSH chạy qua app), thì không phải `byApp` và phải chờ anh. Giá trị đọc được chỉ để so, không lưu. Chưa có nguồn đọc nào được viết.
- **Anh đánh giá:** gắn với đúng bản tệp anh xem. Duyệt thì tệp đổi là hỏi lại; chê thì bản đó bị từ chối mãi, kể cả khi quay lại sau một bản khác, tới khi anh đổi ý. Thứ không nằm trong tệp thì chỉ có giá trị trong lượt đó, với đúng nguồn và giá trị cần; anh đã chê mà app đọc lại ra đúng thì hỏi anh lần nữa. Anh không duyệt đè được thứ app thấy sai.
- **Đưa tới `DONE`:** chỉ qua `conclude` (kết thúc lượt) hoặc `confirm` (sau khi anh đánh giá). Cả hai chấm lại hết rồi mới ghi, vì `GoalRules` chỉ nhìn kết quả ghi sau cùng: c1 đạt trên tệp cũ cộng c2 đạt trên tệp mới vẫn lọt nếu gọi thẳng `finish` hay `move`. Không ghi cho lượt cũ. Anh đánh giá đúng lúc `confirm` đang chấm thì nó chấm lại. Còn khe nhỏ: tệp đổi sau lần băm cuối và trước khi ghi, khi đó `DONE` là của bản vừa chấm.
- **Chưa có:** nơi lưu `Plan` và quan sát. Tắt app là mất, khi đó mọi tiêu chí chờ anh chứ không tự đạt; gọi `confirm` thiếu chúng thì mục tiêu đã xong cũng mở lại.
- `/work` dùng chung mọi phiên, nên giới hạn đường dẫn là `/work`, không phải riêng từng phiên.

### Khảo sát và đề xuất
Yêu cầu mơ hồ thì tạo mục tiêu không có tiêu chí rồi gọi `goalRuns.survey(ref)`. Pi chỉ đọc, sau đó đề xuất. Mục tiêu về `WAITING`, không qua `reviewer`, không tự chạy tiếp. Chưa có tiêu chí thì `goalRuns.start` từ chối, nên phải duyệt mới làm được. Việc đã rõ thì tạo tiêu chí ngay và bỏ qua khảo sát; khảo sát một việc đơn giản thì Pi đề xuất luôn, không gọi công cụ.

| Giao diện gọi | Để làm gì |
|---|---|
| `goalRuns.survey(ref, say, limits)` | Khảo sát, hoặc khảo sát lại kèm câu trả lời `say` của anh. Gọi ở luồng giao diện |
| `goalRuns.surveyed` | Kết quả gần nhất: điều đã biết kèm nguồn, giả định, chưa biết, câu hỏi, chỗ bị hụt, đề xuất, lỗi |
| `goals.approve(survey, check, edited)` | Duyệt, hoặc duyệt bản anh đã sửa. Trả về mục tiêu ở `READY` và `Plan`. Đọc tệp nên gọi ở luồng nền |
| `goals.reject(ref, id)` | Từ chối, mục tiêu giữ nguyên |
| `stopRun()` | Dừng như mọi lượt khác |

- **Chỉ đọc do app chặn.** Mọi công cụ trừ `read` đi qua `Core.survey()`. Ghi, sửa, gửi tệp lên, tải tệp về: từ chối. Lệnh shell, trên máy lẫn SSH, qua `readOnly()`:
  - `READ`: bảng trong `ReadOnly.kt` có tên lệnh, có từng tùy chọn, và mọi chữ còn lại đúng loại đã khai. Theo ba mức quyền như thường. Không lệnh nào được nhận tham số bất kỳ: thêm lệnh thì phải khai từng tham số, loại của nó (`FILE` mở nội dung, `LOOK` chỉ nhìn tên, `TEXT`, `NUM`…), và chỉ khai thứ có cùng nghĩa, đều vô hại trên GNU, BusyBox lẫn macOS. Bảng cố ý nhỏ: ít dùng, mỗi nơi một nghĩa, hay khó phân tích thì để app hỏi. Tùy chọn có giá trị tùy ý (`date -I`, `diff --color`) không được khai dạng tách rời, vì chữ đứng sau là tham số khác. `tests/TestReadOnly.kt` có bảng khai riêng và tự ghép mỗi lệnh với tùy chọn lạ, tham số dư, `~+`, `--`, tệp mật; thêm lệnh thì phải sửa cả hai. Nó cũng ghép từng tên tệp mật với mọi lệnh đọc tệp và các cách viết cùng đường dẫn.
  - Đường dẫn chỉ được đọc ở `reach()`: gộp `//`, bỏ `/./` và `/` cuối, ghép với thư mục sau `cd`, có `..` thì hỏi. Phép kiểm tệp mật và thiết bị chỉ nhận kết quả đó, đừng so chữ thô. Trong các tên có `passw`, chỉ `/etc/passwd` được miễn.
  - `DENY`: thấy rõ là ghi, ví dụ `rm`, `systemctl restart`, `> tệp`. Từ chối, không hỏi.
  - `ASK`: còn lại, gồm `git`, `curl`, `sudo`, biến shell, script, đọc tệp qua `..`, tệp trong `/dev`, tệp có vẻ chứa mật khẩu, `diff`, `lsof`, `go`, đường dẫn kiểu `~+`, `~-`, `~tên`. `grep -r` chỉ tự chạy trong `/var/log/…`, chỗ khác hỏi kể cả khi có `--include`. Đọc nội dung mà dùng `*` hay `?` thì hỏi, vì `*.csv` khớp cả `passwords.csv`; `ls`, `stat`, `du`, `find` thì không. Luôn hỏi từng lệnh, kể cả khi toàn quyền hay đã cho hết lượt.
- **Giới hạn của cách phân loại:** app chỉ nhìn chữ của lệnh. Nó không biết alias, hàm hay chương trình trùng tên trên máy kia, liên kết trỏ tới thiết bị, hay shell không theo kiểu POSIX (Windows, thiết bị mạng). Lệnh `ASK` mà anh đồng ý thì chạy thật, app không kiểm được nó có ghi gì không. Đọc vẫn để lại giờ truy cập và nhật ký đăng nhập. Tệp mật được nhận ra theo tên quen thuộc, nên mật khẩu trong tệp tên lạ, tệp cấu hình hay `systemctl cat` vẫn đọc được. Pipe có tên thì không phân biệt được với tệp thường. `read` không hỏi, vẫn chỉ bị chặn ở `/proc`, `/dev`, `/sys` như chat thường. Muốn chắc hơn thì dùng tài khoản SSH chỉ có quyền đọc.
- **Vân tay server lạ** vẫn hỏi như cũ.
- **Hạn mức:** mặc định 30 lần gọi công cụ và 5 phút, tính cả lúc chờ anh duyệt lệnh, không vượt phần còn lại của mục tiêu. Khảo sát tính là một lượt của mục tiêu, ghi chú của lượt bắt đầu bằng `Khảo sát`. Lời gọi sai tham số cũng tính. Hết số lần thì app từ chối tiếp để Pi kịp viết đề xuất; gọi thêm quá 10 lần nữa thì ngắt. Hết giờ hoặc hết token thì ngắt, không có đề xuất.
- **Ba loại kết quả:** Pi khai nguồn cho từng điều đã biết. Nguồn là điện thoại hay server mà lượt này chưa có lệnh đọc nào ở đó chạy thành công thì điều ấy bị chuyển thành giả định; nguồn là lời anh thì phải trích đúng nguyên văn lời anh. Mã thoát khác 0 vẫn tính là đã đọc khi lệnh dùng nó để trả lời, như `grep` không khớp hay `systemctl status` của dịch vụ hỏng. App chỉ kiểm được nơi đọc, không kiểm được nội dung Pi kể có đúng không. Mất kết nối, thiếu quyền đọc, lệnh bị chặn do app tự đếm trong `gaps`.
- **Đề xuất** là đúng một khối JSON `khao-sat` trong câu trả lời cuối, đọc ở chế độ chặt. Thiếu mục, thừa mục (như hạn mức hay tự duyệt), sai kiểu thì báo lỗi và không ghi gì. Lời anh giao luôn còn nguyên văn ở đầu yêu cầu, Pi chỉ thêm kết quả cần đạt và hướng làm. Khảo sát lại thì phần thêm cũ được thay: `goals.asked` tìm lời gốc theo các bản đã lưu, không dò chữ. Anh tự sửa yêu cầu thì cả bản sửa là lời anh. Đề xuất mới thay đề xuất đang chờ; khảo sát lại mà hỏng thì đề xuất cũ còn nguyên.
- **Nội dung đọc được là dữ liệu:** dù Pi nghe theo chỉ dẫn trong tài liệu thì vẫn không ghi được, không đổi được mục tiêu, quyền hay hạn mức. Nó vẫn có thể làm lệch nội dung đề xuất, nên anh cần đọc trước khi duyệt.
- **Phép kiểm gợi ý** dùng các loại của `Check`. Tệp gốc do app ghim lúc đề xuất và kiểm lại lúc duyệt. Chưa có nguồn đọc nào cho `Observed`, nên loại này vẫn chờ anh xác nhận.
- **Kho chỉ nhận** yêu cầu, tiêu chí kèm cách đo, và một câu do app viết. Đề xuất chép nguyên lệnh đã chạy, dòng kết quả dài, hoặc giá trị giống mật khẩu của lượt đó thì bị từ chối. Chép lại bằng lời khác thì app không nhận ra.
- **Chưa có:** `surveyed` và `Plan` chỉ ở RAM, tắt app là mất; đề xuất thì còn và vẫn `accept` được, khi đó mọi tiêu chí chờ anh. Lời dặn khảo sát được gửi như một tin nhắn nên hiện trong lịch sử chat. Khảo sát là lượt đầu nên bộ chấm coi tệp có sau khảo sát là tệp mới.

## Ranh giới bảo mật
PRoot **không phải sandbox**. Mọi lệnh Pi chạy có cùng quyền với app. Lớp bảo vệ chính là hộp xác nhận, và nó chỉ hỏi ở mức công cụ, không thấy từng thao tác bên trong script.
