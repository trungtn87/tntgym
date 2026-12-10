# Changelog

## Chưa phát hành — Giáo án theo tệp

- Nhập/xuất giáo án JSON có phiên bản, xem trước từng tuần, chọn ngày bắt đầu và báo ngày trùng lịch.
- Lịch và chỉ định được khai báo trong tệp, hỗ trợ tuần tăng dần, ngày nghỉ, giây/phút, quãng đường và số lần mỗi bên.
- Thay danh sách mẫu cố định bằng luồng nhập hoặc tự tạo; giáo án đang lưu vẫn dùng được.
- Nhập bổ sung trong giao dịch, giữ lịch sử/hồ sơ và bản chụp hướng dẫn của buổi đã tập; chặn nhập trùng cùng phiên bản/ngày bắt đầu.
- AutoMigration Room 3 → 4; mục tiêu thời gian không bị kết quả lần trước ghi đè; thêm schema và ví dụ để tạo chu kỳ mới không phải sửa app.

## 0.1.2

- Thêm biểu đồ ngày tập và cột theo tuần, sơ đồ đau cơ trước/sau và khẩu phần cho món đã lưu.
- Chụp ảnh bằng camera hệ thống với ảnh gốc được thu nhỏ trước khi lưu.
- Báo cáo theo buổi, nhận xét dựa trên dữ liệu và tùy chọn chọn một nguồn Health Connect.

## 0.1.1

- Lịch có ngày nghỉ và dời nhiều buổi trong cùng một giao dịch.
- Giáo án bổ sung kéo để đổi thứ tự và RPE mục tiêu.
- Nhật ký lọc theo giáo án. Màn kết thúc so sánh buổi tương đương và kỷ lục.
- Migration Room 1 → 2 giữ lịch hiện có.
- Bản sao lưu ZIP giữ thiết lập có thể chuyển máy và đọc được định dạng JSON cũ.

## 0.1.0

- Project Android native, tiếng Việt, Room và Compose Material 3.
- Luồng offline từ giáo án và lịch tập tới ghi set, nghỉ giữa set và xem lại buổi.
- 182 bài tập cài sẵn, nhật ký cá nhân, theo dõi hình thể, dữ liệu Health Connect và báo cáo.
- Sao lưu qua trình chọn tệp, mã hóa tùy chọn, thông báo cục bộ và widget.
