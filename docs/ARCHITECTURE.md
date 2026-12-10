# Kiến trúc

Một Gradle module Android. Kotlin và Jetpack Compose cho giao diện. Navigation Compose quản lý màn hình và Hilt cấp Room, repository, DataStore và trình nhập Health Connect. Tổ chức package theo `core/model`, `core/database`, `core/analytics`, `core/backup`, `core/health`, `core/designsystem` và `feature`.

`GymRepository` quản lý giao dịch nhiều bảng. UI quan sát Flow theo vòng đời và gửi thao tác qua ViewModel. Màn đang tập lấy trạng thái từ dữ liệu đã lưu. Các phép tính volume, e1RM, kỷ lục và đề xuất tập luyện có hàm độc lập với Compose.

`core/program` tách định dạng giáo án khỏi bản sao lưu: `ProgramFormat` đọc/kiểm tra JSON và tạo lịch tương đối bằng hàm thuần; `ProgramFiles` đọc/ghi qua Storage Access Framework; repository nhập danh mục, giáo án và lịch trong một giao dịch. `cycle` và chỉ định từng mẫu buổi là dữ liệu, không gắn với một lịch tập cá nhân trong mã. `feature/ProgramFiles.kt` quản lý xem trước, nhập/xuất, chỉnh mẫu và lập lịch. Buổi thực tế giữ bản chụp hướng dẫn, đơn vị đo và mục tiêu.

SQLite lưu dữ liệu dài hạn. DataStore lưu thiết lập ứng dụng. WorkManager xử lý thông báo và sao lưu định kỳ. Glance đọc dữ liệu Room để dựng widget, cập nhật khi lịch hoặc số đo thay đổi và theo ngày.

Không khai báo quyền Internet. Video mở bằng ứng dụng ngoài khi người dùng chọn. Android Storage Access Framework quản lý tệp xuất và quyền thư mục. Các quy tắc cloud backup và device transfer của Android loại trừ vùng dữ liệu ứng dụng.
