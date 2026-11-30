# Build và cài đặt

Dùng JDK 17, Gradle Wrapper và Android SDK Platform 36. Cài Build Tools 35.0.0. Android Studio có thể đồng bộ project trực tiếp.

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
./gradlew connectedDebugAndroidTest
./gradlew assembleRelease
```

Để ký bản release, đặt `TNT_SIGNING_FILE`, `TNT_SIGNING_PASSWORD`, `TNT_SIGNING_ALIAS` và `TNT_KEY_PASSWORD` trong môi trường build riêng. `TNT_SIGNING_FILE` là đường dẫn tuyệt đối tới keystore do Owner sở hữu. Giữ các giá trị này ngoài Git. Với file APK đã ký, chạy `apksigner verify --print-certs <apk>` rồi cài bằng Android hoặc `adb install -r <apk>`.

Để giữ dữ liệu khi cập nhật, giữ nguyên `vn.tnt.gym`, dùng cùng khóa ký và tăng versionCode. Bản debug dùng khóa debug của môi trường build. Để chuyển từ debug sang khóa khác, xuất bản sao lưu trước khi gỡ cài đặt rồi khôi phục sau khi cài bản mới.
