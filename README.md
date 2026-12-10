# TNT Gym Personal

Ứng dụng Android cá nhân bằng tiếng Việt để lập kế hoạch tập, ghi từng set và theo dõi tiến độ. Dữ liệu tập luyện, số đo và ảnh được lưu trên thiết bị. Luồng tập luyện sử dụng được khi ngoại tuyến.

## Build

Cài JDK 17, Android SDK Platform 36 và Build Tools 35.0.0. Từ thư mục dự án, chạy:

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
```

APK debug ở `app/build/outputs/apk/debug/`. APK release được ký khi cấu hình keystore của Owner. Ứng dụng hỗ trợ Android 8.0 trở lên với `applicationId` là `vn.tnt.gym`. Xem [Build và cài đặt](docs/BUILD_RELEASE.md) để cập nhật mà giữ dữ liệu.

## Tài liệu

- [Đặc tả gốc](MASTER_PLAN.md)
- [Hướng dẫn sử dụng](docs/USER_GUIDE.md), [sao lưu và khôi phục](docs/BACKUP_RESTORE.md), [Health Connect](docs/HEALTH_CONNECT.md)
- [Nhập/xuất giáo án theo chu kỳ](docs/PROGRAM_FILES.md), [JSON Schema](docs/program-file.schema.json), [tệp mẫu](docs/examples/program-cycle-v1.tntgym.json)
- [Kiến trúc](docs/ARCHITECTURE.md), [cơ sở dữ liệu](docs/DATABASE_SCHEMA.md), [giao diện](docs/UI_DESIGN_SYSTEM.md)
- [Nghiệp vụ](docs/BUSINESS_RULES.md), [công thức](docs/ANALYTICS_FORMULAS.md), [gợi ý tập](docs/TRAINING_RULES.md), [thư viện bài tập](docs/EXERCISE_DATA_SOURCES.md)
- [Theo dõi triển khai](docs/IMPLEMENTATION_TRACKER.md), [kế hoạch kiểm thử](docs/TEST_PLAN.md), [nghiệm thu](docs/FINAL_ACCEPTANCE_REPORT.md), [thay đổi](CHANGELOG.md)
