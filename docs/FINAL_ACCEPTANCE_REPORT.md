# Báo cáo nghiệm thu 0.1.2

## Phạm vi sản phẩm

| Module | Trạng thái | Phần còn thiếu hoặc chưa nghiệm thu |
|---|---|---|
| M01 Hồ sơ và mục tiêu | IMPLEMENTED | Kiểm tra trên thiết bị Owner |
| M02 Tổng quan | IMPLEMENTED một phần | Dữ liệu đau cơ trên dashboard, kiểm tra lịch sử dài |
| M03 Thư viện | IMPLEMENTED một phần | 182 bài và link tìm kiếm có nhãn. Còn rà soát kỹ thuật từng bài, video cụ thể và ảnh có giấy phép |
| M04 Giáo án | IMPLEMENTED một phần | Bố trí nhiều loại set trong cùng một bài cần kiểm thử thêm |
| M05 Lịch | IMPLEMENTED một phần | Lặp lịch nhiều chu kỳ và nhắc lịch cần kiểm thử thiết bị thật |
| M06 Buổi tập | IMPLEMENTED một phần | Ma trận nhập liệu, PR trong từng bài đang tập, đồng hồ nền và process death trên thiết bị thật |
| M07 Nhật ký | IMPLEMENTED một phần | Nghiệm thu hiệu năng nhiều năm |
| M08 Chỉ số cơ thể | IMPLEMENTED một phần | Nghiệm thu nhiều lịch sử đo và dữ liệu thưa |
| M09 Ảnh hình thể | IMPLEMENTED một phần | Camera, xác thực, chất lượng ảnh và tệp ảnh lớn trên thiết bị thật |
| M10 Phân tích | IMPLEMENTED một phần | Kiểm thử biểu đồ với nhiều kích thước màn hình |
| M11 Gợi ý | IMPLEMENTED một phần | Quy tắc chững mở rộng theo nhiều chỉ số và lưu ngưỡng theo từng bài |
| M12 Phục hồi | IMPLEMENTED một phần | Kiểm tra thao tác với sơ đồ mặt trước và sau |
| M13 Dinh dưỡng | IMPLEMENTED một phần | Thực phẩm, khẩu phần và nhật ký nhiều năm trên máy thật |
| M14 Health Connect | IMPLEMENTED một phần | Kiểm thử trên thiết bị có nguồn dữ liệu thực, đối soát nhiều nguồn |
| M15 Báo cáo | IMPLEMENTED một phần | Nhận xét nâng cao và nghiệm thu trên dữ liệu nhiều nguồn |
| M16 Backup | IMPLEMENTED một phần | Kiểm thử đổi thiết bị và tệp ảnh dung lượng lớn |
| M17 Nhắc nhở và widget | IMPLEMENTED một phần | Giờ nhắc cá nhân hóa, nghiệm thu widget và thông báo trên máy thật |

## Kiểm thử

- PASS build cục bộ và GitHub Actions của mã nguồn `f8ba34f`. Gradle tạo APK debug, APK kiểm thử Android và APK release chưa ký. [GitHub Actions](https://github.com/trungtn87/tntgym/actions/runs/46423694812)
- PASS 9 kiểm thử JVM cho volume, quy ước tạ, e1RM, PR, trung bình cân nặng, gợi ý, phạm vi xuất, nguồn Health Connect, ZIP, checksum và AES-GCM.
- PASS lint với 0 lỗi và 23 cảnh báo cục bộ. Các cảnh báo chủ yếu liên quan phiên bản dependency và một số quy ước Compose.
- PASS xác minh chữ ký APK debug cục bộ bằng `apksigner`, applicationId `vn.tnt.gym` và versionCode 3.
- PASS 5 kiểm thử trên emulator Android 13 ở chế độ máy bay. Bộ thử xác nhận mở app và điều hướng, tạo và lưu buổi tập, lưu set khi mở lại Room, snapshot giáo án, tránh buổi trùng, dời lịch, timer, rollback restore, migration 1 → 2 và thống kê từ 1.095 buổi thử qua ba năm. [Kết quả Android 13](https://github.com/trungtn87/tntgym/actions/runs/46423694812/job/141867095287)

Nghiệm thu trên điện thoại thật còn mở, gồm Health Connect có nguồn thật, camera và khóa album, widget, thông báo, force-stop, thời lượng pin và tốc độ trên dữ liệu thực. Bản release chính thức cần khóa ký của Owner để giữ danh tính giữa các lần cập nhật. [Build và cài đặt](BUILD_RELEASE.md)
