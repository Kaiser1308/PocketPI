# Chỉ bỏ mã không ai gọi, gần như toàn bộ là thư viện Kotlin. Không đổi tên, không viết lại mã.
-dontobfuscate
-dontoptimize
-dontwarn **
-keepattributes *
# Android tạo Activity và Service theo tên, WebView gọi @JavascriptInterface theo tên.
-keep class vn.pocketpi.lab.** { *; }
# JSch nạp thuật toán theo tên lớp. ssh.jar đã được cắt gọn trong setup-ssh.sh.
-keep class com.jcraft.jsch.** { *; }
-keep class org.bouncycastle.** { *; }
