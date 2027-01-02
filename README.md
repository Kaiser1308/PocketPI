<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/hero-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset="docs/assets/hero-light.svg">
  <img alt="PocketPi — Trợ lý AI bỏ túi trên Android" src="docs/assets/hero-light.svg" width="100%">
</picture>

<br/>

[![Trợ lý bỏ túi](https://img.shields.io/badge/tr%E1%BB%A3%20l%C3%BD-b%E1%BB%8F%20t%C3%BAi%20%C2%B7%20Android%20ARM64-07594F?style=flat-square&logo=android&logoColor=dafadb)](docs/quyet-dinh.md)
[![Version](https://img.shields.io/badge/phi%C3%AAn%20b%E1%BA%A3n-0.11.8-191d20?style=flat-square)](docs/lich-su-thay-doi.md)
[![Runtime](https://img.shields.io/badge/m%C3%B4i%20tr%C6%B0%E1%BB%9Dng-Debian%2012%20%C2%B7%20Node%2022%20%C2%B7%20Python%203.12-00705c?style=flat-square)](docs/kien-truc.md)
[![Agent](https://img.shields.io/badge/agent-Pi%20RPC-191d20?style=flat-square)](https://www.npmjs.com/package/@earendil-works/pi-coding-agent)
[![Voice](https://img.shields.io/badge/gi%E1%BB%8Dng%20n%C3%B3i-TinyASR%20Offline%20VI%2FEN-07594F?style=flat-square)](docs/huong-dan-su-dung.md)
[![No Root](https://img.shields.io/badge/kh%C3%B4ng%20c%E1%BA%A7n%20root-PRoot-191d20?style=flat-square)](docs/quyet-dinh.md)

<p>
  <a href="#tr%E1%BB%A3-l%C3%BD-b%E1%BB%8F-t%C3%BAi-l%C3%A0m-%C4%91%C6%B0%E1%BB%A3c-g%C3%AC">Trợ lý bỏ túi</a> &nbsp;·&nbsp;
  <a href="#t%C3%ADnh-n%C4%83ng-c%E1%BB%91t-l%C3%B5i">Tính năng</a> &nbsp;·&nbsp;
  <a href="#ki%E1%BA%BFn-tr%C3%BAc-h%E1%BB%87-th%E1%BB%91ng">Kiến trúc</a> &nbsp;·&nbsp;
  <a href="#b%E1%BA%A3o-m%E1%BA%ADt--%C4%91%C6%B0%E1%BB%9Dng-%C4%91i-c%E1%BB%A7a-api-key">Bảo mật</a> &nbsp;·&nbsp;
  <a href="#b%E1%BA%AFt-%C4%91%E1%BA%A7u-nhanh">Build &amp; Chạy</a> &nbsp;·&nbsp;
  <a href="#b%E1%BA%A3n-%C4%91%E1%BB%93-t%C3%A0i-li%E1%BB%87u">Tài liệu</a>
</p>

</div>

---

> **Không chỉ là ô chat trả lời bằng chữ — PocketPi là một trợ lý AI bỏ túi biết làm việc thật ngay trên điện thoại.**
>
> Đang ở ngoài không mang laptop? Rút điện thoại ra, gõ hoặc nói một câu, kêu nó xử lý tệp, chạy Python, tạo báo cáo hay tra cứu bằng công cụ Linux. Làm xong thì cất máy vào túi — app tự đóng tiến trình, không chạy nền hao pin.

Bên dưới giao diện tối giản là lớp vỏ Android (Kotlin + WebView cục bộ) bọc quanh agent [Pi](https://www.npmjs.com/package/@earendil-works/pi-coding-agent), chạy trong môi trường Debian ARM64 có sẵn Python, Node và Git. Tất cả nằm gọn trong **một tệp APK độc lập** — không cần root, không cần Termux, không cần thuê VPS.

---

## Trợ lý bỏ túi làm được gì?

PocketPi mang trải nghiệm **agent trên máy tính** vào đúng nhịp dùng của điện thoại: nhanh, gọn, tự chủ và luôn trong tầm tay.

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>Rút máy ra là giao việc thật</h3>
      Không dừng ở việc gợi ý code để anh tự chạy. PocketPi chạy thẳng lệnh trong Debian ARM64 ngay trên máy: đọc tệp trong <code>/work</code>, viết và chạy script Python/Node, tổng hợp dữ liệu, tạo file Excel rồi trả thẻ kết quả để anh xuất ra gửi đi ngay.
    </td>
    <td width="50%" valign="top">
      <h3>Nói một câu khi không tiện gõ</h3>
      Đang di chuyển? Bấm mic nói tiếng Việt hoặc tiếng Anh (tối đa 45 giây). Giọng nói được nhận dạng <b>ngoại tuyến ngay trên điện thoại</b> qua TinyASR + Silero VAD, không gửi âm thanh ra ngoài (có thể tự chọn bộ nghe Google, chuẩn hơn nhưng gửi âm thanh tới Google); chữ vào ô nháp để anh liếc qua rồi gửi. Bảng nói gọi từ màn hình chính hoặc nút nguồn thì tự gửi sau vài giây, kịp để hủy.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>Không cần biết Linux vẫn sai việc được</h3>
      Thiếu công cụ để làm việc? Cứ nhắn tự nhiên kiểu <i>“cài giúp anh …”</i> — Pi tự nhận ra, đề xuất cài bằng <code>apt</code> hoặc Python <code>venv</code> và chỉ chạy sau khi anh bấm đồng ý. Cài một lần, dùng cho mọi phiên sau.
    </td>
    <td width="50%" valign="top">
      <h3>Biết điều: cần thì mở, xong thì cất</h3>
      Mở app xem lại hội thoại cũ <b>không</b> khởi động Linux. Mỗi lượt xong, Pi tự đóng ngay để tiết kiệm pin và RAM (chỉ giữ nóng 60 giây nếu anh bật). Mặc định hỏi xác nhận trước mỗi lệnh Bash hay thao tác ghi/sửa tệp.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>Vào server ngay từ điện thoại</h3>
      Lưu sẵn server SSH một lần, rồi nhắn <i>“dùng mẫu 2 xem log lỗi hôm nay”</i>. App tự đăng nhập và chạy lệnh giúp Pi, tải tệp lên và về <code>/work</code>. Pi <b>không được đưa</b> mật khẩu hay khóa.
    </td>
    <td width="50%" valign="top">
      <h3>Tự chọn mức tin tưởng</h3>
      Nút khiên ở ô chat có ba mức: <b>hỏi từng lệnh</b>, <b>cho phép hết lượt</b>, <b>toàn quyền</b>. Áp dụng cho cả lệnh trên điện thoại lẫn trên server. Server lạ thì luôn hỏi vân tay.
    </td>
  </tr>
</table>

---

## Triết lý thiết kế

**Một ô chat, một agent.** Dự án dùng cá nhân — ưu tiên một người trợ lý gọn gàng, đáng tin cậy trong túi hơn là nhồi nhét thành công cụ cồng kềnh.

| PocketPi **là** | PocketPi **không là** |
|---|---|
| Trợ lý bỏ túi: cần thì rút ra giao việc, xong thì cất | App chạy nền 24/7, cron job, hay đàn nhiều agent cùng lúc |
| Giao diện gọn kiểu ChatGPT + thẻ lệnh kiểu Codex | Trình soạn code, bộ IDE, trình duyệt hay terminal giao diện |
| Tự chạy độc lập trong một APK ARM64, không cần root | Công cụ bắt cài Termux, cấu hình Linux thủ công hay thuê VPS |
| Chỉ xin quyền từng thư mục Android anh chọn | App xin toàn bộ bộ nhớ hoặc tìm cách vượt rào Android |
| Nói chuyện với Pi trực tiếp qua `stdin`/`stdout` | Máy chủ `localhost`, chợ tiện ích, hay dịch vụ đám mây riêng |

---

## Tính năng cốt lõi

- **Môi trường Linux đóng gói sẵn:** Debian Bookworm ARM64 qua PRoot với Node 22.22, Python 3.12, XlsxWriter và Git. Cài đặt bền bỉ theo từng khối 64 KiB — tắt app giữa chừng mở lại cài tiếp, không làm hỏng bản đang dùng.
- **Agent Pi nguyên bản qua RPC:** dùng thẳng `pi --mode rpc` thay vì viết lại vòng lặp agent. Streaming mượt, hiện *Thinking*, gom nhóm thẻ bước lệnh, tự quét tệp mới trong `/work` và hiển thị thống kê thời gian / token cuối lượt.
- **Gọi nhanh bằng quả cầu:** từ widget, icon app hoặc nút nguồn, giữ quả cầu rồi vuốt vào *Nói tiếp* hay *Việc mới*, nói xong là gửi mà không mở app. Pi nói một câu ngắn lúc nhận việc và lúc xong.
- **Kho ghi chú riêng:** nối một repo GitHub của anh, Pi lưu tài liệu vào đó và app tự đồng bộ.
- **Xem tệp ngay trong app:** Markdown, Excel, Word, PowerPoint, PDF, ảnh, zip và trang HTML.
- **Giọng nói ngoại tuyến VI / EN:** tích hợp TinyASR INT4 (WASM) và Silero VAD, chuyển nhanh bằng nút `VI/EN`, xử lý hoàn toàn trong RAM của máy.
- **Quản lý tệp, thư mục & sao lưu:** dùng chung `/work` giữa các phiên; kết nối từng thư mục Android (chỉ đọc hoặc đọc-ghi, thu hồi quyền bất cứ lúc nào); sao lưu & phục hồi toàn bộ môi trường Debian qua tệp `.pp4`.
- **Server SSH đã lưu:** đăng nhập bằng mật khẩu hoặc khóa riêng, ghi nhớ khóa server và chặn khi khóa đổi, số mẫu cố định. Chỉ chạy lệnh qua chat, không có màn hình terminal.
- **Tối ưu tài nguyên di động:** mặc định bật *Tiết kiệm token* (rút gọn lời nhắc hệ thống của Pi), có tùy chọn *Ưu tiên ít RAM*, *Giữ Pi 60 giây*, hồ sơ cá nhân, `AGENTS.md` và Skills.
- **Linh hoạt nhà cung cấp & mạng Android:** hỗ trợ DeepSeek Flash, DeepSeek V4 Pro và mọi máy chủ HTTPS tương thích OpenAI Chat Completions (stream + tool calling). Cho xem snapshot mạng Android (IP, DNS, gateway) và chỉ chia sẻ với Pi khi anh bật.

---

## Kiến trúc hệ thống

Toàn bộ giao tiếp giữa giao diện, lớp Kotlin và agent Pi diễn ra cục bộ — không mở cổng `localhost`, không tải tài nguyên web bên ngoài (CSP khóa chặt trong WebView).

```mermaid
flowchart LR
    UI["WebView cục bộ\n(index.html · app.js · TinyASR)"]
    Main["Vỏ Android (Kotlin)\nMain · PiProcess · Settings\nServers · Ssh · Workspace · Runtime"]
    PRoot["PRoot → Debian ARM64\nstart → guard2.cjs → approve.mjs · ssh.mjs"]
    Pi["Node + Pi (--mode rpc)\nread · write · edit · bash · ssh"]
    API["Máy chủ AI (HTTPS)\nDeepSeek / OpenAI-compatible"]
    SSH["Server của anh (SSH)"]

    UI -- "Native.post({a})" --> Main
    Main -- "receive({type, v})" --> UI
    Main -- "stdin (API key + RPC)" --> PRoot
    PRoot -- "stdout (JSON lines)" --> Main
    PRoot --> Pi
    Pi -- "HTTPS stream + tools" --> API
    Main -- "JSch, app giữ mật khẩu" --> SSH
```

<details>
<summary><b>Vòng đời một lượt chat &amp; cơ chế dừng tiến trình</b></summary>

1. `app.js` gửi lệnh `send` qua cầu nối `Bridge` → `Main.launch(msg)`.
2. `launch()` đảm bảo Debian đã sẵn sàng, cập nhật script khởi động (`start`, `guard2.cjs`, `approve.mjs`, `ssh.mjs`, `pocket-install`), ghi `models.json` và DNS rồi khởi chạy PRoot.
3. API key được truyền qua dòng `stdin` đầu tiên (không export biến môi trường), rồi `start` `exec` sang Node.
4. App gửi `get_state`, xác minh đúng model và chờ tín hiệu `POCKET_GATE_READY` (chắc chắn cổng xác nhận đã nạp) mới gửi `prompt`.
5. Sự kiện RPC từ Pi được chuyển đổi thành `delta`, `tool`, `result`, `answer` lên giao diện.
6. Khi gặp `agent_settled` (kết thúc lượt chuẩn, không dùng `agent_end`), app lấy thống kê, quét `/work` tìm tệp mới và đóng tiến trình Pi sạch sẽ bằng chuỗi đóng `stdin` (tối đa 3 giây) → `SIGABRT` để không để sót Node chạy ngầm.

Chi tiết đầy đủ xem tại [Kiến trúc](docs/kien-truc.md).

</details>

---

## Bảo mật & Đường đi của API key

Trợ lý nằm trong túi nhưng quyền kiểm soát luôn nằm trong tay anh:

1. **Lưu trữ mã hóa:** API key được mã hóa AES-GCM bằng khóa trong Android Keystore (hoặc chỉ giữ trong RAM nếu bỏ chọn lưu).
2. **Không lộ qua môi trường:** App đưa key qua dòng `stdin` đầu tiên; `start` đọc vào biến shell nội bộ (không `export`) rồi chuyển sang `fd 3`.
3. **Cách ly khỏi tiến trình con:** `guard2.cjs` đọc `fd 3`, đóng ngay descriptor và xóa key khỏi môi trường của mọi tiến trình con mà Pi sinh ra.
4. **Hỏi trước khi làm & chặn đọc hệ thống:** Mặc định app hỏi xác nhận trước mỗi lệnh `bash`, `write`, `edit`, `ssh` (quá 120 giây tự từ chối). Công cụ `read` chạy không cần hỏi nhưng `approve.mjs` chặn truy cập `/proc`, `/dev`, `/sys` (kể cả qua symlink hay đường dẫn `~`), ở mọi mức quyền.
5. **Mật khẩu SSH ở lại trong app:** mã hóa bằng Android Keystore, không vào Debian, bị che nếu xuất hiện trong kết quả. Pi thấy tên mẫu, địa chỉ, tài khoản và ghi chú; những thứ đó cùng lệnh và kết quả được gửi tới nhà cung cấp AI.

> [!IMPORTANT]
> **Ranh giới bảo mật:** PRoot **không phải sandbox**. Mọi lệnh Pi chạy đều có cùng quyền với app Android. Nên để mức **Hỏi từng lệnh**, dùng API key riêng có hạn mức thấp, tài khoản SSH ít quyền và chỉ làm việc với dữ liệu tin cậy. Xem thêm các điểm tồn đọng đã biết tại [docs/ton-dong.md](docs/ton-dong.md).

---

## Bắt đầu nhanh

### Yêu cầu môi trường build
- **Hệ điều hành:** Linux
- **Công cụ:** JDK 17+, Node.js 22.19+, `uv`
- **Runtime gốc:** Tệp APK 0.7 đặt tại `releases/PocketPi-0.7.apk` (dùng để trích `base.gz`, `lib/` và model giọng nói vốn không lưu trong git)

### 1. Thiết lập một lần

```sh
scripts/setup-toolchain.sh   # Tải Kotlin 2.1.21, Android build-tools 36 & platform 35 (có kiểm tra hash)
scripts/setup-ssh.sh         # Tạo thư viện SSH (JSch + Bouncy Castle, có kiểm tra hash)
scripts/fetch-runtime.sh     # Trích Debian, thư viện native và model TinyASR từ APK 0.7
scripts/setup-robolectric.sh # Tải bộ công cụ kiểm thử Android (Robolectric)
```

### 2. Kiểm thử & Biên dịch

```sh
scripts/test.sh              # Chạy song song toàn bộ 12 bộ test (log tại out/log/)
scripts/build.sh --check     # Biên dịch thử không ký, in SHA-256 của classes*.dex
```

### 3. Build APK có ký (và bản Preview cài song song)

```sh
# Bản chính thức (vn.pocketpi.lab)
KS=keys/pocketpi.p12 KSPASS=keys/password scripts/build.sh

# Bản thử nghiệm cài song song (vn.pocketpi.lab.preview — tách riêng dữ liệu, an toàn cho dữ liệu thật)
KS=keys/pocketpi.p12 KSPASS=keys/password scripts/build.sh --preview
```

<details>
<summary><b>Tạo khóa ký cá nhân (chạy một lần nếu chưa có)</b></summary>

```sh
mkdir -p keys && chmod 700 keys
(umask 077; openssl rand -hex 24 > keys/password)
keytool -genkeypair -keystore keys/pocketpi.p12 -alias pocket \
  -keyalg RSA -keysize 3072 -validity 10000 \
  -storepass:file keys/password -dname 'CN=PocketPi personal'
```

> [!WARNING]
> Thư mục `keys/` nằm ngoài git. Hãy sao lưu khóa ký sang nơi an toàn — mất khóa đồng nghĩa không thể cập nhật đè APK lên bản cũ trên điện thoại.

</details>

---

## Kiểm thử

`scripts/test.sh` chạy song song 12 bộ kiểm thử trên máy tính:

| Bộ test | Phạm vi kiểm tra |
|---|---|
| `ui` | Giao diện WebView trong Chromium headless với cầu nối Android giả lập |
| `voice` | Engine TinyASR thật trên hai mẫu âm thanh tổng hợp tiếng Việt &amp; tiếng Anh |
| `talk` | Bảng nói: giữ, vuốt, chạm, hủy, đếm ngược, máy bận, màn hình nhỏ |
| `rpc` | Pi thật chạy cùng API giả lập: hội thoại, gọi tool, mở lại phiên |
| `warm` | Cơ chế giữ ấm và tái sử dụng tiến trình Pi |
| `deny` | Từ chối hộp xác nhận thì lệnh tuyệt đối không được thực thi |
| `key` | API key tới được máy chủ AI nhưng không lọt vào tool, hội thoại hay `/proc` |
| `ssh` | `Ssh.kt` với server SSH thật trên máy: mật khẩu, khóa, vân tay, tải tệp, Dừng |
| `ssh_tool` | Pi thật gọi công cụ `ssh`, app giả trả lời |
| `install` | Luồng tự cài công cụ `pocket-install` với `apt-get` giả lập |
| `main` | Toàn bộ lớp Android Kotlin qua Robolectric &amp; PRoot giả, đối chiếu golden trace tại `tests/golden/` |
| `runtime` | Cài Debian: thiếu dung lượng, ngắt giữa chừng, sửa khối 64 KiB hỏng, cài tiếp |

Các hạng mục phụ thuộc phần cứng (PRoot thật, Android Keystore, micro, cài Debian qua UI, vòng đời nền Android) được kiểm tra trực tiếp trên điện thoại theo danh sách tại [Nghiệm thu trên điện thoại](docs/nghiem-thu-android.md).

---

## Cấu trúc dự án

```text
PocketPI/
├── app/
│   ├── AndroidManifest.xml       # Quyền Android, thông tin phiên bản (minSdk/targetSdk 28)
│   ├── res/                      # Icon, widget & lối tắt
│   ├── src/                      # Lớp vỏ Android Kotlin (tách theo chức năng)
│   │   ├── Main.kt               # Cầu nối WebView (Bridge) & vòng đời Activity
│   │   ├── Quick.kt              # Widget & lối tắt gọi nhanh từ màn hình chính
│   │   ├── Talk.kt               # Bảng nói nổi, gửi việc mà không mở app
│   │   ├── Core.kt               # Trạng thái và lượt chạy Pi, không gắn với màn hình nào
│   │   ├── Notify.kt             # Thông báo khi Pi xong hoặc cần duyệt
│   │   ├── PiProcess.kt          # Khởi chạy, dừng (SIGABRT), giữ ấm Pi & hộp xác nhận
│   │   ├── Runtime.kt            # Giải nén & cài tiếp Debian theo khối 64 KiB
│   │   ├── Servers.kt            # Mẫu server SSH, lưu mật khẩu (Keystore), chạy lệnh cho Pi
│   │   ├── Ssh.kt                # Kết nối SSH bằng JSch
│   │   ├── Notes.kt              # Kho ghi chú: đồng bộ /work/kho với repo GitHub riêng tư
│   │   ├── Settings.kt           # Cấu hình, API key (Keystore), hồ sơ, AGENTS.md & Skills
│   │   ├── History.kt            # Quản lý phiên & đọc lịch sử JSONL
│   │   ├── Workspace.kt          # Quản lý tệp trong /work, nhập & xuất
│   │   ├── Viewer.kt             # Xem ảnh, PDF, chữ; màn hình riêng cho HTML
│   │   ├── Office.kt             # Đọc nhanh Excel, Word, PowerPoint, zip
│   │   ├── Folders.kt            # Kết nối & thu hồi quyền thư mục Android
│   │   ├── Network.kt            # Đọc thông tin mạng Android & chia sẻ có kiểm soát
│   │   ├── Voice.kt              # Ghi âm cho nhận dạng giọng nói cục bộ
│   │   ├── Ears.kt               # Bộ nghe Google, chỉ dùng khi bật
│   │   ├── Backup.kt             # Sao lưu & phục hồi môi trường .pp4
│   │   └── Runner.kt             # Foreground service hiển thị thông báo khi đang chạy
│   └── assets/
│       ├── ui/                   # Giao diện (HTML/CSS/JS), start, guard2.cjs, approve.mjs, ssh.mjs, pocket-install
│       └── voice/                # Giấy phép & model TinyASR / Silero VAD (trích khi build)
├── scripts/                      # Bộ script setup toolchain, fetch runtime, test & build APK
├── tests/                        # 12 bộ test (Python/Playwright, Kotlin/Robolectric) & tests/golden/
├── docs/                         # Tài liệu thiết kế, vận hành, kiến trúc & nghiệm thu
└── releases/                     # APK gốc & bản phát hành (không đưa vào git)
```

---

## Trạng thái & Lộ trình

| Giai đoạn | Trọng tâm | Trạng thái |
|---|---|---|
| **0.8.0** | Vá rò rỉ API key (`/proc`), sửa key máy chủ riêng, thông tin mạng Android, tự cài gói qua `pocket-install`, dừng bằng `SIGABRT`, tách `Main.kt`, thêm test Android &amp; build `--preview` | Đã chạy được trên điện thoại |
| **0.9.0** | Lưu server SSH trong app, công cụ `ssh` cho Pi, ba mức quyền | Bản preview đã thử ổn trên điện thoại; đang thử nốt checklist nghiệm thu |
| **0.10.0** | Kho ghi chú đồng bộ GitHub, gọi nhanh từ màn hình chính (widget, lối tắt), làm lại giao diện và chuyển động, app chạy nhẹ hơn | Bản preview, chưa thử trên điện thoại |
| **0.11.0** | Bảng nói nổi trên màn hình, giữ nút nguồn để gọi Pi, báo khi xong hoặc cần duyệt | Bản preview, chưa thử trên điện thoại |
| **Tiếp theo** | Đo đạc thực tế trên máy thật: RAM (gồm cả tiến trình con), CPU, pin, nhiệt, thời gian khởi động rồi mới tối ưu | Kế tiếp |
| **1.0** | Đạt toàn bộ danh sách [nghiệm thu trên điện thoại](docs/nghiem-thu-android.md) | Mục tiêu ổn định |
| **Tương lai** | Lưu tài khoản web, API, database cùng chỗ với server, nhận chia sẻ từ app khác | Đang lên kế hoạch |

Chi tiết xem tại [Lộ trình](docs/lo-trinh.md) và [Lịch sử thay đổi](docs/lich-su-thay-doi.md).

---

## Bản đồ tài liệu

| Chủ đề | Tài liệu | Nội dung chính |
|---|---|---|
| **Sản phẩm** | [Quyết định đã chốt](docs/quyet-dinh.md) | App là gì, không là gì và các lựa chọn kỹ thuật cốt lõi |
| **Sử dụng** | [Hướng dẫn sử dụng](docs/huong-dan-su-dung.md) | Cài Debian, sử dụng hằng ngày, mức quyền, server SSH, giọng nói, mạng, sao lưu `.pp4` |
| **Kiến trúc** | [Kiến trúc](docs/kien-truc.md) | Sửa gì ở đâu, luồng chat, dừng tiến trình, đường đi API key, SSH |
| **Phát triển** | [Phát triển](docs/phat-trien.md) | Build, khóa ký, chạy từng bộ test, golden trace, quy trình ra bản mới |
| **Kiểm thử thật** | [Nghiệm thu trên điện thoại](docs/nghiem-thu-android.md) | Checklist kiểm tra đầy đủ trên thiết bị Android thật |
| **Hiệu năng** | [Hiệu năng](docs/hieu-nang.md) | Số đo trước và sau, thứ đã thử rồi bỏ, thứ cần đo trên điện thoại |
| **Theo dõi** | [Tồn đọng](docs/ton-dong.md) | Lỗi và giới hạn đã biết tính tới 0.10.0 |
| **Kế hoạch** | [Lộ trình](docs/lo-trinh.md) · [Kế hoạch tách Main.kt](docs/ke-hoach-tach-main.md) | Hướng đi các phiên bản tiếp theo và ghi chú tái cấu trúc |
| **Lịch sử** | [Lịch sử thay đổi](docs/lich-su-thay-doi.md) · [README 0.7](docs/luu-tru/README-0.7.md) | Ghi nhận thay đổi qua các bản từ 0.1 tới 0.10.0 |

---

## Ghi nhận thư viện nguồn mở

PocketPi được xây dựng trên nền tảng các dự án mã nguồn mở (giấy phép chi tiết đi kèm trong `app/assets/ui/` và `app/assets/voice/`):

- **[Pi Coding Agent](https://www.npmjs.com/package/@earendil-works/pi-coding-agent)** — Vòng lặp agent cốt lõi chạy qua RPC
- **[Debian](https://www.debian.org/) &amp; [PRoot](https://proot-me.github.io/) (Termux)** — Môi trường Linux ARM64 không cần root
- **[TinyASR](https://github.com/dkaraush/tinyasr)** (Apache 2.0) &amp; **[Silero VAD](https://github.com/snakers4/silero-vad)** (MIT) — Nhận dạng giọng nói ngoại tuyến trên thiết bị
- **[JSch](https://github.com/mwiede/jsch)** (BSD) &amp; **[Bouncy Castle](https://www.bouncycastle.org/)** (MIT) — Kết nối SSH
- **[Marked](https://marked.js.org/)**, **[DOMPurify](https://github.com/cure53/DOMPurify)** &amp; **[Lucide](https://lucide.dev/)** — Hiển thị Markdown an toàn và bộ biểu tượng giao diện
