# Cơ sở dữ liệu

Room schema 1–4 được xuất vào `app/schemas/`. ID là UUID hoặc mã ổn định của danh mục và nguồn nhập. Thời điểm lưu bằng epoch mili giây. Ngày lịch lưu epoch day và giờ là số phút kể từ 00:00 giờ địa phương. Session lưu múi giờ lúc bắt đầu.

| Bảng | Dữ liệu |
|---|---|
| `user_profile`, `user_goals` | Hồ sơ và lịch sử mục tiêu |
| `exercises` | Danh mục seed và dữ liệu cá nhân |
| `training_programs` | Giáo án và các mẫu buổi |
| `workout_schedule` | Lịch, ngày nghỉ, trạng thái và liên kết với lịch gốc đã dời |
| `workout_sessions` | Buổi thực tế, thời gian, RPE và trạng thái đồng hồ |
| `session_exercises`, `workout_sets` | Bản chụp bài và từng set thực tế |
| `journal` | Số đo, dinh dưỡng, phục hồi, dữ liệu đọc từ thiết bị và đề xuất |
| `progress_photos` | Ngày giờ, góc, ID số đo và JPEG đã thu nhỏ |

Các danh sách mẫu buổi, chỉ định set và trường nhật ký thay đổi theo loại được mã hóa JSON bằng Room converter. Các phần tử buổi tập thực tế là hàng riêng để có thể lưu và truy vấn từng set. Chỉ mục duy nhất `activeSlot` ngăn buổi đồng thời, chỉ mục duy nhất `scheduleId` ngăn ghi nhận cùng lịch hai lần. Tạo buổi, hoàn tất, dời lịch và khôi phục dùng giao dịch.

Giữ bài tập đã ẩn để tham chiếu seed và giáo án cũ. Xóa session cascade xuống bản chụp bài và set. Thống kê và kỷ lục tính từ dữ liệu gốc. Các chỉ số số thực dùng Double theo kg, cm, km, kcal và đơn vị hiển thị. Trường thiếu giữ null hoặc vắng trong map.

Migration 1 → 2 thêm trường `restDay` với giá trị mặc định false cho mọi lịch cũ. Bài kiểm thử Room mở schema 1, thêm một lịch, chạy migration và đối chiếu nội dung trên schema 2.

AutoMigration 2 → 3 thêm dữ liệu chuyến xe. AutoMigration 3 → 4 bổ sung `notes`, `sourceId`, `sourceRevision`, `cycle` cho giáo án; `notes`/`estimatedMinutes` cho lịch; `planNotes` cho buổi thực tế; mục tiêu thời gian/quãng đường, quy ước mỗi bên và hướng dẫn chụp tại lúc bắt đầu cho bài trong buổi. Trường chuỗi mặc định rỗng, `cycle` mặc định `[]`, `perSide` mặc định false và các mục tiêu mới có thể null, giữ nguyên ý nghĩa dữ liệu cũ.

`Template` và `Prescription` tiếp tục mã hóa trong cột JSON với trường mới có giá trị mặc định, nên giáo án/sao lưu cũ vẫn giải mã được. Lịch chu kỳ có ID ổn định theo giáo án, ngày bắt đầu và tuần/ngày; tạo lại không nhân bản buổi đã dời hoặc hoàn tất. Kiểm thử thiết bị mở schema 3 có dữ liệu và xác nhận sau khi nâng schema 4.
