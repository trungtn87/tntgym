# MASTER PLAN – TNT GYM PERSONAL

## 1. Vai trò và nhiệm vụ

Bạn đóng vai trò Senior Android Developer, Software Architect, UI/UX Designer và QA Engineer, chịu trách nhiệm thiết kế, xây dựng, kiểm thử và hoàn thiện ứng dụng TNT Gym.

Đây là ứng dụng quản lý tập luyện Gym và theo dõi sức khỏe phục vụ nhu cầu cá nhân của Owner, không phải sản phẩm thương mại.

Mục tiêu là xây dựng một ứng dụng thực tế, ổn định, dễ sử dụng hằng ngày, có khả năng lưu trữ và phân tích dữ liệu tập luyện trong nhiều năm.

Không chỉ xây dựng giao diện mẫu. Tất cả chức năng được triển khai phải có nghiệp vụ thực tế, lưu trữ dữ liệu thật và được kiểm thử.

---

# 2. Nguyên tắc thiết kế dự án

- Ứng dụng Android Native.
- Sử dụng cho một người duy nhất.
- Ngôn ngữ giao diện tiếng Việt.
- Tự động chuyển giao diện sáng/tối theo hệ thống, đồng thời cho phép chọn thủ công.
- Đơn vị mặc định: kg, cm, kcal.
- Múi giờ mặc định lấy theo thiết bị.
- Offline First.
- Không bắt buộc Internet.
- Không đăng nhập.
- Không phân quyền.
- Không backend.
- Không yêu cầu VPS.
- Không quảng cáo.
- Không thanh toán.
- Không tích hợp dịch vụ trả phí bắt buộc.
- Không phụ thuộc API AI.
- Dữ liệu cá nhân thuộc quyền kiểm soát của Owner.
- Có khả năng sao lưu, khôi phục và chuyển dữ liệu sang điện thoại khác.
- Không tự động gửi dữ liệu sức khỏe ra bên ngoài.
- Ưu tiên tính chính xác, ổn định và thuận tiện thay vì phức tạp hóa kiến trúc.

Các chức năng sử dụng Internet như video YouTube, đồng bộ Google Drive hoặc kết nối dịch vụ bên ngoài phải là tùy chọn, không ảnh hưởng chức năng cốt lõi.

---

# 3. Kiến trúc kỹ thuật

## 3.1. Công nghệ

| Thành phần | Công nghệ |
|---|---|
| Platform | Android Native |
| Language | Kotlin |
| UI | Jetpack Compose |
| Design System | Material 3 tùy chỉnh |
| Architecture | MVVM + Repository |
| Database | Room / SQLite |
| Dependency Injection | Hilt |
| Async | Kotlin Coroutines, Flow |
| Settings | DataStore |
| Navigation | Navigation Compose |
| Background tasks | WorkManager |
| Health data | Android Health Connect |
| Charts | Thư viện Compose Chart phù hợp |
| Backup | JSON, ZIP |
| Export | JSON, CSV |
| Widget | Jetpack Glance |
| Build | Gradle Kotlin DSL |
| Testing | JUnit, Room Test, Compose UI Test |

Sử dụng các phiên bản dependency ổn định, tương thích với nhau tại thời điểm triển khai.

Đề xuất minSdk 26, targetSdk và compileSdk sử dụng phiên bản ổn định phù hợp với môi trường build hiện tại. Kiểm tra khả năng chạy trên thiết bị Android 13 của Owner.

Tên ứng dụng tạm thời: TNT Gym.

Package ID đề xuất: `vn.tnt.gym`.

## 3.2. Cấu trúc mã nguồn

Tổ chức theo feature, phân tách rõ UI, domain và data:

- app
- core/model
- core/database
- core/designsystem
- core/common
- core/analytics
- core/backup
- core/health
- feature/dashboard
- feature/calendar
- feature/program
- feature/exercises
- feature/workout
- feature/history
- feature/progress
- feature/body
- feature/nutrition
- feature/recovery
- feature/reports
- feature/settings
- feature/widget
- docs

Không bắt buộc mỗi thư mục là một Gradle module. Lựa chọn cấu trúc module hợp lý, tránh overengineering đối với ứng dụng cá nhân.

Business logic không được đặt trực tiếp trong Composable.

Các công thức tính toán phải nằm trong domain hoặc analytics engine độc lập, có unit test.

---

# 4. Thiết kế giao diện tổng thể

## 4.1. Phong cách

Thiết kế hiện đại, thể thao, tối giản, dễ đọc khi sử dụng trong phòng Gym.

- Dark Mode: nền đen xám, điểm nhấn xanh lime hoặc xanh lá.
- Light Mode: nền sáng, độ tương phản tốt.
- Hạn chế hiệu ứng và animation không cần thiết.
- Số liệu quan trọng hiển thị lớn, rõ ràng.
- Nút thao tác đủ lớn để sử dụng bằng một tay.
- Tối ưu thao tác nhập liệu khi đang tập.
- Hỗ trợ cỡ chữ hệ thống.
- Không lạm dụng card, gradient và khoảng trắng.
- Không sử dụng dữ liệu mẫu để giả lập kết quả thực tế.

## 4.2. Thanh điều hướng

Gồm 5 mục:

1. Tổng quan.
2. Lịch tập.
3. Tập luyện.
4. Tiến độ.
5. Cá nhân.

Mục Tập luyện là hành động trọng tâm.

Có thể hiển thị thanh trạng thái buổi tập đang diễn ra khi người dùng chuyển sang màn hình khác.

---

# 5. MODULE M01 – Hồ sơ và mục tiêu cá nhân

Cho phép nhập, cập nhật:

- Tên hiển thị.
- Ngày sinh.
- Giới tính, nếu Owner muốn cung cấp.
- Chiều cao.
- Cân nặng ban đầu.
- Cân nặng mục tiêu.
- Kinh nghiệm tập luyện.
- Mục tiêu tập luyện.
- Số buổi tập mỗi tuần.
- Thời lượng dự kiến mỗi buổi.
- Thiết bị tập luyện hiện có.
- Nhóm cơ muốn ưu tiên.
- Ghi chú về tình trạng thể chất.
- Bài tập muốn hạn chế hoặc tránh.

Các mục tiêu:

- Tăng cơ.
- Giảm mỡ.
- Tăng sức mạnh.
- Duy trì thể trạng.
- Cải thiện vóc dáng.
- Tăng sức bền.
- Mục tiêu tùy chỉnh.

Không bắt buộc nhập toàn bộ thông tin để sử dụng ứng dụng.

Mục tiêu có thể thay đổi theo thời gian và lưu lịch sử thay đổi.

---

# 6. MODULE M02 – Dashboard tổng quan

Trang chủ phải trả lời nhanh các câu hỏi:

- Hôm nay tập gì?
- Buổi tập gần nhất thế nào?
- Tuần này đã tập bao nhiêu buổi?
- Cân nặng đang thay đổi ra sao?
- Những nhóm cơ nào mới được tập?
- Có mục tiêu hoặc kỷ lục nào vừa đạt được?

Nội dung:

### Khu vực hôm nay

- Ngày tháng hiện tại.
- Tên buổi tập.
- Nhóm cơ chính.
- Danh sách bài tập dự kiến.
- Số set dự kiến.
- Thời lượng ước tính.
- Nút Bắt đầu tập.
- Nút đổi hoặc dời lịch tập.

### Tiến độ tuần

- Số buổi hoàn thành / kế hoạch.
- Tổng thời gian tập.
- Tổng số set.
- Tổng training volume.
- Lịch 7 ngày gần nhất.

### Chỉ số cơ thể

- Cân nặng mới nhất.
- Thay đổi trong 7 ngày và 30 ngày.
- Biểu đồ cân nặng thu nhỏ.
- Chỉ số khác nếu đã có dữ liệu.

### Phục hồi và nhóm cơ

- Thời gian kể từ lần tập gần nhất của từng nhóm cơ.
- Số set đã tập trong tuần.
- Mức độ đau cơ tự đánh giá.
- Gợi ý tham khảo về lịch phục hồi.

### Kỷ lục cá nhân

Hiển thị các Personal Record mới nhất.

Dashboard chỉ sử dụng dữ liệu thực. Khi chưa có dữ liệu phải có empty state và hướng dẫn nhập dữ liệu.

---

# 7. MODULE M03 – Thư viện bài tập

## 7.1. Danh mục

Phân loại chi tiết theo nhóm cơ:

- Ngực trên, giữa, dưới.
- Lưng xô.
- Lưng giữa.
- Lưng dưới.
- Cầu vai.
- Vai trước, giữa, sau.
- Tay trước.
- Tay sau.
- Cẳng tay.
- Bụng.
- Cơ liên sườn.
- Đùi trước.
- Đùi sau.
- Mông.
- Bắp chân.
- Cardio.
- Mobility.
- Stretching.
- Toàn thân.

Phân loại theo thiết bị:

- Barbell.
- Dumbbell.
- Cable.
- Machine.
- Smith Machine.
- Kettlebell.
- Bodyweight.
- Resistance Band.
- Cardio Machine.
- Thiết bị khác.

## 7.2. Dữ liệu bài tập

Mỗi bài tập gồm:

- ID ổn định.
- Tên tiếng Việt.
- Tên tiếng Anh.
- Tên gọi khác.
- Nhóm cơ chính.
- Nhóm cơ phụ.
- Thiết bị.
- Loại chuyển động.
- Mức độ khó.
- Phương thức đo kết quả.
- Hướng dẫn thực hiện từng bước.
- Kỹ thuật hít thở.
- Lỗi thường gặp.
- Lưu ý an toàn.
- Link video hướng dẫn.
- Nguồn hướng dẫn.
- Hình minh họa nếu có nguồn hợp lệ.
- Bài tập thay thế.
- Ghi chú cá nhân.
- Trạng thái yêu thích.

## 7.3. Dữ liệu khởi tạo

Xây dựng thư viện tối thiểu 150 bài tập phổ biến, ưu tiên chất lượng và tính chính xác.

Dữ liệu được đóng gói sẵn trong ứng dụng dưới dạng seed dataset có version.

Không tự tạo URL video YouTube giả.

Các video phải là link thực tế đã được xác minh hoặc link tìm kiếm có nhãn rõ ràng nếu chưa xác minh được video cụ thể.

Ưu tiên các nguồn hướng dẫn kỹ thuật đáng tin cậy. Không sao chép video hoặc hình ảnh khi không có quyền sử dụng.

Người dùng được phép:

- Tạo bài tập mới.
- Chỉnh sửa hướng dẫn cá nhân.
- Thay đổi link video.
- Thêm bài tập yêu thích.
- Ẩn hoặc lưu trữ bài tập không sử dụng.
- Tìm kiếm tiếng Việt có dấu, không dấu và tiếng Anh.
- Lọc theo thiết bị và nhóm cơ.

Cập nhật seed dataset không được ghi đè dữ liệu do Owner chỉnh sửa.

---

# 8. MODULE M04 – Giáo án tập luyện

Cho phép tạo nhiều chương trình tập luyện.

Cung cấp giáo án mẫu:

- Full Body 3 buổi/tuần.
- Upper/Lower 4 buổi/tuần.
- Push/Pull/Legs.
- Push/Pull/Legs 6 buổi/tuần.
- Bro Split 5 buổi/tuần.
- Giáo án tăng sức mạnh.
- Giáo án cho người mới.
- Giáo án giảm mỡ kết hợp cardio.
- Giáo án tự thiết kế.

Mỗi chương trình gồm:

- Tên chương trình.
- Mục tiêu.
- Ngày bắt đầu.
- Thời lượng chu kỳ.
- Số buổi mỗi tuần.
- Các buổi tập.
- Danh sách bài tập.
- Thứ tự bài tập.
- Số set.
- Rep tối thiểu và tối đa.
- Mức tạ dự kiến, nếu có.
- RIR hoặc RPE mục tiêu.
- Thời gian nghỉ.
- Loại set.
- Ghi chú kỹ thuật.

Hỗ trợ:

- Tạo mới.
- Sao chép giáo án.
- Chỉnh sửa.
- Kéo thả thứ tự bài tập.
- Thay thế bài tập.
- Tăng giảm số set.
- Kích hoạt hoặc tạm dừng giáo án.
- Lưu trữ giáo án cũ.

Phân biệt dữ liệu giáo án dự kiến và kết quả tập luyện thực tế.

Khi thay đổi giáo án, không được thay đổi dữ liệu lịch sử của các buổi đã hoàn thành.

Chỉ có một chương trình chính đang hoạt động tại một thời điểm để đơn giản hóa lịch tập, nhưng vẫn có thể tạo buổi tập tự do ngoài chương trình.

---

# 9. MODULE M05 – Lịch tập luyện

Hỗ trợ giao diện:

- Lịch tuần.
- Lịch tháng.
- Danh sách buổi tập.

Trạng thái buổi tập:

- PLANNED.
- IN_PROGRESS.
- COMPLETED.
- PARTIAL.
- MISSED.
- SKIPPED.
- RESCHEDULED.

Chức năng:

- Lên lịch lặp theo tuần.
- Lên lịch theo chu kỳ giáo án.
- Chọn giờ tập.
- Ngày nghỉ.
- Đổi ngày tập.
- Dời một hoặc nhiều buổi.
- Thêm buổi tập tự do.
- Nhắc lịch.
- Xem lịch sử.
- Đánh dấu bỏ qua buổi tập.
- Gợi ý điều chỉnh lịch khi bỏ lỡ buổi tập.

Không tự động thay đổi lịch của Owner nếu chưa được đồng ý.

Không xóa lịch sử gốc khi dời buổi tập.

Cho phép lựa chọn nhắc lịch bằng notification trên thiết bị.

---

# 10. MODULE M06 – Workout Session

Đây là module quan trọng nhất của toàn bộ dự án.

## 10.1. Bắt đầu buổi tập

Người dùng có thể:

- Bắt đầu từ lịch hôm nay.
- Chọn một buổi trong giáo án.
- Lặp lại buổi tập trước.
- Tạo buổi tập tự do.

Khi bắt đầu, tạo snapshot của giáo án để việc chỉnh sửa giáo án sau này không ảnh hưởng session hiện tại.

## 10.2. Giao diện đang tập

Hiển thị:

- Tên buổi tập.
- Thời gian đã tập.
- Tiến độ hoàn thành.
- Bài tập hiện tại.
- Nhóm cơ.
- Link hướng dẫn.
- Kết quả lần tập trước.
- Personal Record.
- Mức tạ được đề xuất.
- Số set còn lại.

Bảng nhập liệu:

| Set | Lần trước | Tạ | Rep | RIR | Hoàn thành |
|---|---|---|---|---|---|

Có thể ẩn các trường nâng cao như RIR/RPE để thao tác nhanh.

Chức năng:

- Tự điền mức tạ và rep từ lịch sử phù hợp.
- Chỉnh sửa mức tạ.
- Chỉnh sửa số rep.
- Thêm hoặc xóa set.
- Hoàn thành set.
- Hủy đánh dấu hoàn thành.
- Thay đổi bài tập.
- Bỏ qua bài tập.
- Thêm bài tập ngoài giáo án.
- Thay đổi thứ tự bài tập.
- Nhập ghi chú.
- Chuyển bài nhanh.

## 10.3. Các loại set

- Warm-up Set.
- Working Set.
- Drop Set.
- Failure Set.
- Back-off Set.
- Superset.
- Bodyweight Set.
- Timed Set.

Superset được quản lý theo nhóm liên kết để hỗ trợ chuyển đổi giữa các bài.

## 10.4. Phương thức ghi nhận

Phải hỗ trợ:

- Mức tạ và số rep.
- Trọng lượng cơ thể và số rep.
- Trọng lượng cơ thể cộng tạ.
- Máy hỗ trợ giảm trọng lượng.
- Thời gian thực hiện.
- Quãng đường.
- Tốc độ.
- Độ dốc.
- Nhịp tim, nếu có nguồn dữ liệu.

Quy ước mức tạ phải rõ ràng:

- Barbell: tổng trọng lượng thanh và bánh tạ.
- Dumbbell: cho phép quy ước mức tạ mỗi tay hoặc tổng hai tay.
- Machine: mức tải thực tế người dùng nhập.
- Bodyweight: ghi riêng trọng lượng cơ thể và tải bổ sung.

Không cộng gộp volume của các phương thức đo không tương đương một cách sai lệch.

## 10.5. Đồng hồ nghỉ

Khi hoàn thành set:

- Tự động bắt đầu đếm ngược nếu bật cấu hình.
- Cho phép cộng/trừ thời gian.
- Tạm dừng.
- Bỏ qua.
- Rung hoặc phát âm thanh khi hết giờ.
- Hiển thị notification phù hợp khi ứng dụng ở nền.

Timer phải tính dựa trên timestamp thực tế, không phụ thuộc vào số lần UI cập nhật.

Phải xử lý đúng khi:

- Tắt màn hình.
- Chuyển ứng dụng.
- Android hủy process.
- Mở lại ứng dụng.
- Người dùng thay đổi giờ hệ thống.

Sử dụng monotonic clock khi phù hợp và lưu thông tin khôi phục. Xử lý minh bạch khi thiết bị khởi động lại.

## 10.6. Tự động lưu

Mọi set đã nhập được lưu vào Room ngay khi có thay đổi hợp lệ.

Không chỉ lưu khi bấm kết thúc buổi tập.

Phải khôi phục buổi tập đang diễn ra sau khi ứng dụng bị đóng hoặc process bị hủy.

Không tạo session trùng lặp khi người dùng bấm nút nhiều lần.

## 10.7. Kết thúc buổi tập

Hiển thị:

- Tổng thời gian.
- Số bài đã hoàn thành.
- Số set.
- Tổng rep.
- Training volume hợp lệ.
- Kỷ lục cá nhân mới.
- Mức độ hoàn thành giáo án.
- So sánh với buổi tập tương đương trước đó.
- Mức độ gắng sức.
- Ghi chú cuối buổi.

Cho phép lưu buổi tập chưa hoàn thành.

Các bài hoặc set chưa thực hiện không được tính thành kết quả đã tập.

---

# 11. MODULE M07 – Nhật ký tập luyện

Cho phép xem toàn bộ lịch sử:

- Theo ngày.
- Theo tuần.
- Theo tháng.
- Theo năm.
- Theo giáo án.
- Theo nhóm cơ.
- Theo từng bài tập.

Chi tiết từng buổi:

- Thời gian bắt đầu và kết thúc.
- Thời lượng.
- Danh sách bài tập.
- Từng set.
- Tạ, rep, RIR/RPE.
- Thời gian nghỉ.
- Ghi chú.
- Personal Record.
- Thống kê buổi tập.

Cho phép sửa dữ liệu nhập nhầm và xóa buổi tập sau khi xác nhận.

Khi chỉnh sửa lịch sử, phải tính lại các thống kê và Personal Record liên quan.

Có thể sao chép một buổi tập lịch sử thành buổi tập mới.

---

# 12. MODULE M08 – Chỉ số cơ thể

Theo dõi các chỉ số:

### Chỉ số cơ bản

- Cân nặng.
- Chiều cao.
- BMI.
- Cân nặng mục tiêu.

### Thành phần cơ thể

- Tỷ lệ mỡ.
- Khối lượng mỡ.
- Khối lượng cơ.
- Khối lượng không mỡ.
- Tỷ lệ nước.
- Mỡ nội tạng nếu có dữ liệu từ thiết bị đo.

### Số đo hình thể

- Vòng cổ.
- Vòng vai.
- Vòng ngực.
- Vòng eo.
- Vòng bụng.
- Vòng mông.
- Bắp tay trái/phải.
- Cẳng tay trái/phải.
- Đùi trái/phải.
- Bắp chân trái/phải.

### Chức năng

- Nhập dữ liệu theo ngày giờ.
- Ghi nhận nguồn đo.
- Xem lịch sử.
- Chỉnh sửa dữ liệu.
- So sánh giữa hai thời điểm.
- Biểu đồ xu hướng.
- Trung bình động cân nặng 7 ngày.
- Thay đổi theo tuần, tháng, quý, năm.
- Theo dõi tiến độ mục tiêu.

Không tự suy đoán tỷ lệ mỡ, khối lượng cơ hoặc các chỉ số không có dữ liệu đo.

Phân biệt rõ dữ liệu đo thực tế, dữ liệu nhập thủ công và dữ liệu ước tính.

Giá trị không có dữ liệu phải là null, không mặc định bằng 0.

---

# 13. MODULE M09 – Nhật ký hình thể

Cho phép lưu ảnh tiến độ theo các góc:

- Chính diện.
- Bên trái.
- Bên phải.
- Sau lưng.
- Góc tùy chọn.

Chức năng:

- Chụp ảnh.
- Chọn ảnh từ thư viện.
- Lưu ngày giờ.
- Gắn với số đo cơ thể.
- So sánh hai ảnh theo thời gian.
- Hiển thị song song.
- Xem album theo tháng.

Ảnh mặc định lưu trong vùng dữ liệu riêng của ứng dụng.

Không tự upload ảnh.

Không tự phân tích hoặc kết luận về sức khỏe dựa trên ngoại hình.

Có thể bật bảo vệ màn hình ảnh bằng xác thực sinh trắc học của thiết bị.

Cho phép lựa chọn đưa ảnh vào file backup hoặc không.

---

# 14. MODULE M10 – Analytics Engine

Xây dựng bộ tính toán tập trung, độc lập với UI.

## 14.1. Training Volume

Đối với bài tập có tải ngoài:

Volume = tổng (trọng lượng chuẩn hóa × số rep hoàn thành).

Chỉ tính các set đã hoàn thành.

Cho phép xem:

- Volume từng bài.
- Volume từng buổi.
- Volume từng tuần.
- Volume từng tháng.

Warm-up volume có thể thống kê riêng, không mặc định trộn vào working volume.

Các bài bodyweight, cardio, assisted và timed cần thống kê phù hợp với loại dữ liệu của chúng.

## 14.2. Estimated 1RM

Sử dụng công thức Epley làm phương án mặc định:

e1RM = Weight × (1 + Reps / 30).

Nếu rep bằng 1 thì e1RM bằng mức tạ thực hiện.

Ưu tiên dữ liệu rep từ 1 đến 10 để hạn chế sai số. Không coi e1RM là mức tạ tối đa đã thực hiện.

Có thể mở rộng công thức trong tương lai.

## 14.3. Personal Record

Theo dõi:

- Mức tạ lớn nhất.
- Rep lớn nhất tại cùng mức tạ.
- e1RM cao nhất.
- Volume lớn nhất của một set.
- Volume lớn nhất của một buổi.
- Thời gian hoặc quãng đường tốt nhất đối với bài cardio phù hợp.

Chỉ so sánh dữ liệu tương đương về bài tập, thiết bị, quy ước mức tải và phương thức ghi nhận.

## 14.4. Muscle Volume

Thống kê:

- Working set theo nhóm cơ chính.
- Số buổi kích thích nhóm cơ.
- Tần suất tập.
- Thời gian từ lần tập gần nhất.
- Khối lượng theo từng tuần.

Có thể bổ sung thống kê nhóm cơ phụ, nhưng phải hiển thị riêng hoặc sử dụng hệ số minh bạch, tránh đếm trùng tổng số set thực tế.

## 14.5. Consistency

- Số buổi đã hoàn thành.
- Số buổi dự kiến.
- Số buổi bỏ qua.
- Số ngày tập.
- Chuỗi tuần duy trì tập luyện.
- Tỷ lệ hoàn thành giáo án.
- Tổng thời gian tập.

Định nghĩa rõ cách tính khi buổi tập bị dời hoặc chỉ hoàn thành một phần.

## 14.6. Biểu đồ

Hỗ trợ:

- Line Chart.
- Bar Chart.
- Calendar Heatmap.
- Biểu đồ so sánh.
- Sơ đồ nhóm cơ.

Cho phép chọn khoảng thời gian:

- 7 ngày.
- 30 ngày.
- 90 ngày.
- 6 tháng.
- 1 năm.
- Toàn bộ.
- Khoảng tùy chọn.

Các biểu đồ phải xử lý được dữ liệu trống, dữ liệu thiếu, khoảng cách thời gian không đều và lịch sử nhiều năm.

---

# 15. MODULE M11 – Smart Training Engine

Xây dựng hệ thống gợi ý tập luyện chạy offline bằng rule engine.

Không sử dụng LLM hoặc API AI trong phiên bản đầu tiên.

## 15.1. Double Progression

Ví dụ:

Giáo án Bench Press gồm 3 set, mục tiêu 8–12 rep.

Buổi 1: 50 kg, 10/10/8.

Buổi 2: 50 kg, 12/10/10.

Buổi 3: 50 kg, 12/12/12.

Nếu hoàn thành toàn bộ working set ở giới hạn rep trên, kỹ thuật phù hợp, không có ghi nhận đau và mức độ gắng sức đáp ứng cấu hình, hệ thống có thể đề xuất tăng mức tạ ở buổi tiếp theo.

Mức tăng phải cấu hình theo:

- Bài tập.
- Thiết bị.
- Mức tạ hiện tại.
- Bước tạ nhỏ nhất có thể sử dụng.

Không mặc định mọi bài tăng 2,5 kg.

## 15.2. Giữ nguyên mức tạ

Khi chưa đạt giới hạn rep trên hoặc thiếu dữ liệu cần thiết, ưu tiên giữ nguyên hoặc không đưa ra đề xuất.

## 15.3. Gợi ý giảm tải

Cân nhắc khi:

- Liên tục không đạt rep tối thiểu.
- Hiệu suất giảm qua nhiều buổi tương đương.
- RPE thường xuyên quá cao.
- Owner ghi nhận mệt mỏi.
- Owner ghi nhận đau hoặc khó chịu.

Nếu có dấu hiệu đau, ưu tiên cảnh báo xem xét lại bài tập thay vì chỉ đề xuất giảm tạ.

## 15.4. Phát hiện chững tiến độ

Đánh giá dựa trên nhiều buổi tương đương:

- Mức tạ.
- Số rep.
- e1RM.
- Volume.
- RIR/RPE.
- Thời gian nghỉ.
- Tần suất tập.

Không kết luận chững tiến độ chỉ từ một buổi tập.

## 15.5. Gợi ý bài tập thay thế

Dựa trên:

- Nhóm cơ.
- Thiết bị hiện có.
- Kiểu chuyển động.
- Mức độ khó.
- Danh sách bài Owner hạn chế.

## 15.6. Nguyên tắc vận hành

Mọi gợi ý phải có:

- Nội dung đề xuất.
- Lý do.
- Dữ liệu làm căn cứ.
- Thời điểm tạo.
- Trạng thái chấp nhận hoặc từ chối.

Owner toàn quyền quyết định.

Không tự động tăng tạ, giảm tạ, đổi lịch, xóa bài tập hoặc thay đổi giáo án.

Không khóa chức năng tập luyện dựa trên kết quả của rule engine.

Toàn bộ threshold phải cấu hình được, có tài liệu giải thích và unit test.

---

# 16. MODULE M12 – Phục hồi và tình trạng thể chất

Cho phép ghi nhận hằng ngày:

- Thời lượng ngủ.
- Chất lượng giấc ngủ.
- Mức năng lượng.
- Mức độ căng thẳng.
- Mức độ mệt mỏi.
- Đau cơ theo nhóm cơ.
- Cảm nhận phục hồi.
- Nhịp tim nghỉ nếu có.
- HRV nếu có nguồn hợp lệ.
- Ghi chú.

Hiển thị sơ đồ cơ thể trước và sau để dễ ghi nhận nhóm cơ.

Theo dõi thời gian kể từ lần tập gần nhất của từng nhóm cơ.

Các gợi ý phục hồi chỉ mang tính tham khảo.

Không khẳng định một nhóm cơ đã phục hồi hoàn toàn chỉ vì đã đủ 24, 48 hoặc 72 giờ.

Không xây dựng chẩn đoán y tế.

Nếu không đủ dữ liệu thì hiển thị chưa đủ dữ liệu, không tự tạo điểm phục hồi giả.

---

# 17. MODULE M13 – Dinh dưỡng

Xây dựng module theo dõi dinh dưỡng cá nhân đơn giản, không cần dịch vụ database thực phẩm trực tuyến.

Chỉ số:

- Tổng kcal.
- Protein.
- Carbohydrate.
- Fat.
- Chất xơ.
- Lượng nước.

Chức năng:

- Nhập nhanh tổng dinh dưỡng trong ngày.
- Nhập theo bữa ăn.
- Tạo thực phẩm cá nhân.
- Tạo món ăn thường dùng.
- Lưu khẩu phần.
- Sao chép bữa ăn trước.
- Thiết lập mục tiêu hằng ngày.
- Biểu đồ theo tuần/tháng.
- Theo dõi lượng protein trên kg cân nặng.

Có thể tính BMR và TDEE tham khảo bằng công thức được ghi rõ, chẳng hạn Mifflin–St Jeor khi đủ dữ liệu.

Owner được phép nhập mục tiêu kcal và macro thủ công.

Không tự động áp đặt mức thâm hụt calo hoặc chế độ ăn.

Không tính trùng lượng calo hoạt động khi kết hợp TDEE với dữ liệu Health Connect.

---

# 18. MODULE M14 – Health Connect

Tích hợp Android Health Connect dưới dạng chức năng tùy chọn.

Đọc các loại dữ liệu được hỗ trợ và Owner cấp quyền:

- Cân nặng.
- Số bước chân.
- Nhịp tim.
- Nhịp tim nghỉ.
- HRV.
- Giấc ngủ.
- Năng lượng tiêu hao.
- Hoạt động thể chất.
- Quãng đường.

Yêu cầu:

- Kiểm tra thiết bị có Health Connect hay không.
- Kiểm tra phiên bản và khả năng hỗ trợ.
- Chỉ yêu cầu quyền cần thiết.
- Có màn hình quản lý kết nối.
- Hiển thị nguồn dữ liệu.
- Không nhập trùng bản ghi.
- Xử lý việc thu hồi quyền.
- Xử lý nhiều nguồn cùng cung cấp dữ liệu.
- Không làm ứng dụng bị lỗi khi không có Health Connect.
- Không tự ghi dữ liệu ngược sang Health Connect nếu chưa có thiết lập đồng ý.

Mặc định tích hợp theo hướng read-only.

Có thể triển khai ghi buổi tập sang Health Connect như một tùy chọn riêng sau khi xác minh đầy đủ nghiệp vụ.

Không được giả lập dữ liệu sức khỏe nếu thiết bị không cung cấp.

---

# 19. MODULE M15 – Báo cáo tổng hợp

Tạo báo cáo:

- Báo cáo buổi tập.
- Báo cáo tuần.
- Báo cáo tháng.
- Báo cáo quý.
- Báo cáo năm.
- Báo cáo theo khoảng thời gian.

Nội dung báo cáo:

- Số buổi tập.
- Tỷ lệ hoàn thành lịch.
- Tổng thời gian tập.
- Tổng set và rep.
- Training volume.
- Tiến bộ sức mạnh.
- Personal Record mới.
- Phân bổ nhóm cơ.
- Thay đổi cân nặng.
- Thay đổi số đo.
- Dinh dưỡng trung bình.
- Giấc ngủ trung bình.
- Nhận xét dựa trên rule engine.
- Gợi ý cho giai đoạn tiếp theo.

Chỉ đưa vào báo cáo những chỉ số có dữ liệu hợp lệ.

Hỗ trợ xuất:

- CSV.
- JSON.
- Markdown.
- Báo cáo văn bản dễ đọc.

Ưu tiên thiết kế một định dạng `AI_EXPORT` có cấu trúc rõ ràng để Owner có thể xuất và gửi trực tiếp vào ChatGPT phân tích chuyên sâu mà không cần tích hợp API AI trả phí.

Dữ liệu AI_EXPORT chỉ được xuất khi Owner chủ động thực hiện và được lựa chọn phạm vi dữ liệu.

---

# 20. MODULE M16 – Sao lưu và khôi phục

Đây là chức năng bắt buộc, không được để sang giai đoạn sau.

Hỗ trợ:

- Backup toàn bộ dữ liệu.
- Backup dữ liệu không bao gồm ảnh.
- Backup có bao gồm ảnh.
- Backup thủ công.
- Backup tự động định kỳ nếu Owner cấu hình.
- Khôi phục sau khi đổi điện thoại.
- Xuất dữ liệu sang thư mục do Owner lựa chọn.
- Hỗ trợ Storage Access Framework.

File backup có:

- Schema version.
- App version.
- Thời gian tạo.
- Danh sách thành phần.
- Số lượng bản ghi.
- Checksum kiểm tra toàn vẹn.
- Dữ liệu JSON.
- Ảnh đính kèm nếu được chọn.

Các file backup chứa thông tin sức khỏe phải có cảnh báo về quyền riêng tư. Cung cấp tùy chọn mã hóa backup bằng phương thức chuẩn đã được kiểm thử, không tự phát minh thuật toán mã hóa.

Quá trình restore:

1. Kiểm tra cấu trúc.
2. Kiểm tra checksum.
3. Kiểm tra schema version.
4. Hiển thị thông tin backup.
5. Tạo backup dữ liệu hiện tại.
6. Yêu cầu Owner xác nhận.
7. Khôi phục bằng cơ chế an toàn.
8. Đối chiếu số lượng dữ liệu.
9. Tính lại thống kê.
10. Báo cáo kết quả.

Nếu khôi phục thất bại, không được làm mất dữ liệu hiện tại.

Không sử dụng destructive migration trong production.

Có thể tận dụng Google Drive thông qua trình chọn tệp của Android nếu thiết bị hỗ trợ, không bắt buộc xây dựng server đồng bộ riêng.

---

# 21. MODULE M17 – Notification và Android Widget

## Notification

- Nhắc lịch tập.
- Nhắc cân trọng lượng.
- Nhắc đo cơ thể.
- Nhắc uống nước nếu bật.
- Nhắc nghỉ giữa các set.
- Thông báo báo cáo tuần đã sẵn sàng.

Cho phép bật/tắt từng loại thông báo.

Xử lý đúng quyền notification và các giới hạn background execution của Android.

Không yêu cầu quyền exact alarm nếu không thực sự cần thiết.

## Widget Android

Thiết kế widget kích thước:

- 2×2.
- 4×2.
- 4×3.

Widget hiển thị:

- Ngày hiện tại.
- Buổi tập hôm nay.
- Nhóm cơ.
- Tiến độ tuần.
- Cân nặng gần nhất.
- Nút mở nhanh màn hình tập luyện.

Tự động cập nhật khi dữ liệu liên quan thay đổi.

Widget không được tạo background polling liên tục gây tốn pin.

---

# 22. Thiết kế Database

Các bảng đề xuất:

| Table | Chức năng |
|---|---|
| user_profile | Hồ sơ cá nhân |
| user_goals | Lịch sử mục tiêu |
| muscle_groups | Danh mục nhóm cơ |
| equipment | Danh mục thiết bị |
| exercises | Thư viện bài tập |
| exercise_muscles | Quan hệ bài tập – nhóm cơ |
| exercise_media | Link và hình hướng dẫn |
| exercise_alternatives | Bài tập thay thế |
| exercise_preferences | Cấu hình cá nhân |
| training_programs | Chương trình tập luyện |
| workout_templates | Mẫu buổi tập |
| template_exercises | Bài tập trong mẫu |
| template_sets | Cấu hình set dự kiến |
| workout_schedule | Lịch tập |
| workout_sessions | Buổi tập thực tế |
| session_exercises | Bài tập thực tế |
| workout_sets | Kết quả từng set |
| body_measurements | Chỉ số cơ thể |
| progress_photos | Metadata ảnh hình thể |
| recovery_logs | Nhật ký phục hồi |
| nutrition_logs | Nhật ký dinh dưỡng |
| food_items | Thực phẩm cá nhân |
| meal_templates | Bữa ăn mẫu |
| water_logs | Nhật ký uống nước |
| personal_records | Kỷ lục đã tính |
| training_recommendations | Lịch sử đề xuất |
| health_records | Dữ liệu Health Connect |
| health_sync_state | Trạng thái đồng bộ |
| reminder_rules | Cấu hình nhắc nhở |
| backup_history | Lịch sử backup |

Codex được phép điều chỉnh schema nếu có lý do kỹ thuật hợp lý và phải cập nhật tài liệu.

## Yêu cầu toàn vẹn dữ liệu

- Sử dụng primary key ổn định.
- Foreign key và index phù hợp.
- Lưu timestamp thống nhất.
- Phân biệt timestamp thực tế và ngày địa phương.
- Định nghĩa rõ precision và đơn vị đo.
- Sử dụng transaction với các thao tác nhiều bảng.
- Dữ liệu lịch sử là source of truth.
- Personal Record và thống kê tổng hợp phải có thể tái tạo từ dữ liệu gốc.
- Không lưu số liệu tổng hợp theo cách dễ sai lệch với dữ liệu gốc.
- Không xóa lịch sử khi xóa hoặc lưu trữ giáo án.
- Không lưu dữ liệu thiếu dưới dạng giá trị 0.
- Có Room migration test cho các thay đổi schema.

---

# 23. Kế hoạch triển khai

## PHASE 0 – Foundation & Design

Nhiệm vụ:

- Kiểm tra môi trường Android SDK, JDK, Gradle.
- Khởi tạo repository hoặc kiểm tra repository được Owner cung cấp.
- Thiết lập project Android.
- Xây dựng Design System.
- Thiết kế navigation.
- Thiết kế database.
- Viết đặc tả nghiệp vụ.
- Thiết lập CI build và test.
- Chuẩn bị dữ liệu thư viện bài tập.

Deliverables:

- Project skeleton.
- MASTER_PLAN.md.
- ARCHITECTURE.md.
- DATABASE_SCHEMA.md.
- UI_DESIGN_SYSTEM.md.
- IMPLEMENTATION_TRACKER.md.

Gate 0:

- Build thành công.
- Ứng dụng mở được.
- Navigation hoạt động.
- Database khởi tạo đúng.
- Có giao diện sáng/tối.

## PHASE 1 – Core Workout MVP

Triển khai:

- M01 Hồ sơ.
- M02 Dashboard cơ bản.
- M03 Thư viện bài tập.
- M04 Giáo án.
- M05 Lịch tập.
- M06 Workout Session.
- M07 Nhật ký.
- M16 Backup cơ bản.

Gate 1:

Owner có thể sử dụng ứng dụng để thực hiện một buổi tập Gym hoàn chỉnh từ đầu đến cuối.

Kiểm thử:

- Tạo giáo án.
- Lên lịch.
- Bắt đầu tập.
- Nhập set, rep, tạ.
- Sử dụng timer.
- Thay bài tập.
- Thoát ứng dụng giữa buổi.
- Khôi phục session.
- Kết thúc buổi tập.
- Xem lịch sử.
- Backup và restore.

Tất cả thao tác cốt lõi phải hoạt động offline.

## PHASE 2 – Tracking & Analytics

Triển khai:

- M08 Chỉ số cơ thể.
- M09 Nhật ký hình thể.
- M10 Analytics Engine.
- M15 Báo cáo cơ bản.
- Hoàn thiện biểu đồ và dashboard.

Gate 2:

- Tính toán thống kê chính xác.
- Đối chiếu kết quả với dữ liệu test độc lập.
- Personal Record chính xác.
- Chỉnh sửa lịch sử phải cập nhật thống kê.
- Biểu đồ hoạt động đúng với nhiều khoảng thời gian.
- Backup bao gồm toàn bộ dữ liệu mới.

## PHASE 3 – Smart Training & Recovery

Triển khai:

- M11 Smart Training Engine.
- M12 Phục hồi.
- Gợi ý tăng tạ.
- Gợi ý giữ nguyên.
- Gợi ý giảm tải.
- Phát hiện chững tiến độ.
- Gợi ý bài thay thế.

Gate 3:

- Các rule có unit test.
- Có giải thích cho từng đề xuất.
- Không có thay đổi giáo án tự động ngoài ý muốn.
- Không có cơ chế tự động khóa việc tập.
- Không đưa ra kết luận thiếu dữ liệu.

## PHASE 4 – Nutrition & Health Integration

Triển khai:

- M13 Dinh dưỡng.
- M14 Health Connect.
- Đồng bộ dữ liệu có quyền.
- Tổng hợp dữ liệu sức khỏe vào báo cáo.

Gate 4:

- Hoạt động khi có và không có Health Connect.
- Không trùng dữ liệu.
- Không tính trùng calo.
- Xử lý đúng khi thu hồi quyền.
- Không phụ thuộc Internet để sử dụng chức năng Gym.

## PHASE 5 – Personal Automation

Triển khai:

- M15 Báo cáo hoàn chỉnh.
- M16 Backup nâng cao.
- M17 Notification và Widget.
- AI_EXPORT.
- Tối ưu nhập liệu.
- Tối ưu giao diện trên thiết bị thực.

Gate 5:

- Widget hiển thị đúng dữ liệu.
- Notification hoạt động phù hợp với quyền hệ thống.
- Backup/restore toàn bộ dữ liệu.
- Xuất báo cáo đúng.
- Không phát sinh dịch vụ trả phí bắt buộc.

## PHASE 6 – Final QA & Release

Nhiệm vụ:

- Kiểm tra toàn bộ nghiệp vụ.
- Kiểm thử offline.
- Kiểm thử process death.
- Kiểm thử cập nhật phiên bản.
- Kiểm thử migration.
- Kiểm thử backup/restore.
- Kiểm thử giao diện trên nhiều kích thước màn hình.
- Kiểm tra quyền riêng tư.
- Kiểm tra hiệu năng.
- Kiểm tra mức tiêu hao pin.
- Build release APK.
- Chuẩn bị hướng dẫn cài đặt.
- Chuẩn bị hướng dẫn sử dụng.
- Chuẩn bị phương án cập nhật APK không mất dữ liệu.

---

# 24. Yêu cầu kiểm thử bắt buộc

Tạo unit test, integration test và UI test phù hợp.

Tối thiểu phải kiểm tra:

1. Training Volume tính đúng.
2. e1RM tính đúng.
3. Warm-up không bị tính nhầm thành working set.
4. Set chưa hoàn thành không được tính vào kết quả.
5. Dumbbell không bị nhân đôi mức tạ sai quy ước.
6. Bodyweight và assisted exercise được phân loại đúng.
7. Personal Record cập nhật đúng khi sửa hoặc xóa lịch sử.
8. Giáo án sửa đổi không ảnh hưởng session cũ.
9. Workout Session phục hồi đúng sau khi process bị hủy.
10. Timer hoạt động đúng khi chuyển nền.
11. Không tạo trùng session.
12. Không mất dữ liệu khi cập nhật APK.
13. Backup và restore round-trip giữ nguyên dữ liệu.
14. Backup lỗi không làm hỏng database hiện tại.
15. Migration không xóa dữ liệu.
16. Health Connect không nhập trùng.
17. Gợi ý tăng tạ đúng rule.
18. Gợi ý không tự thay đổi giáo án.
19. Dời lịch không tạo trùng buổi tập.
20. Báo cáo thống nhất với database.
21. Ứng dụng hoạt động khi không có Internet.
22. Biểu đồ xử lý đúng dữ liệu trống.
23. Seed dataset không ghi đè bài tập cá nhân.
24. File export không chứa dữ liệu ngoài phạm vi đã chọn.
25. Notification bị từ chối quyền không gây crash.

Bổ sung dataset kiểm thử giả lập lịch sử tập luyện nhiều năm để kiểm tra hiệu năng.

Dữ liệu test phải tách biệt hoàn toàn khỏi database production.

---

# 25. Yêu cầu hiệu năng và bảo mật

- Không truy vấn toàn bộ database không cần thiết.
- Không đọc ảnh độ phân giải lớn trực tiếp gây OOM.
- Sử dụng thumbnail phù hợp.
- Tối ưu recomposition.
- Sử dụng lazy list cho danh sách dài.
- Không tạo background service hoạt động liên tục nếu không cần.
- Không polling không cần thiết.
- Không ghi dữ liệu sức khỏe nhạy cảm vào log.
- Không tích hợp quảng cáo hoặc analytics tracking bên thứ ba.
- Không đưa signing key hoặc mật khẩu lên GitHub.
- Không yêu cầu quyền Android không cần thiết.
- Kiểm tra cấu hình Android Auto Backup để tránh tự sao lưu dữ liệu nhạy cảm ngoài chủ ý của Owner.
- Không có network request ẩn.
- Đảm bảo khả năng khôi phục dữ liệu lâu dài.

Đo hiệu năng thực tế trong quá trình QA và báo cáo số liệu, không tự tuyên bố đã tối ưu nếu chưa kiểm tra.

---

# 26. Quản lý mã nguồn và tài liệu

Sử dụng Git.

Mỗi phase hoặc nhóm chức năng lớn cần commit rõ ràng.

Không đưa các file sau vào repository:

- APK không cần thiết.
- Build cache.
- Dữ liệu sức khỏe cá nhân.
- Database production.
- Signing keystore.
- Mật khẩu.
- File backup cá nhân.
- Ảnh hình thể.

Tạo và duy trì tài liệu:

- README.md.
- MASTER_PLAN.md.
- ARCHITECTURE.md.
- DATABASE_SCHEMA.md.
- UI_DESIGN_SYSTEM.md.
- BUSINESS_RULES.md.
- ANALYTICS_FORMULAS.md.
- TRAINING_RULES.md.
- EXERCISE_DATA_SOURCES.md.
- BACKUP_RESTORE.md.
- HEALTH_CONNECT.md.
- USER_GUIDE.md.
- BUILD_RELEASE.md.
- TEST_PLAN.md.
- IMPLEMENTATION_TRACKER.md.
- CHANGELOG.md.
- FINAL_ACCEPTANCE_REPORT.md.

Sử dụng semantic versioning phù hợp cho ứng dụng cá nhân.

Duy trì applicationId và signing identity ổn định để các bản APK sau có thể cập nhật trực tiếp mà không cần gỡ ứng dụng.

---

# 27. Định nghĩa hoàn thành

Dự án chỉ được coi là hoàn thành khi:

- Có ứng dụng Android thực tế.
- Có release APK cài được.
- Các module đã triển khai hoạt động đúng nghiệp vụ.
- Có thư viện bài tập thực tế.
- Có hướng dẫn và link video.
- Tạo được giáo án và lịch tập.
- Ghi nhận được toàn bộ buổi tập.
- Lưu và phân tích lịch sử.
- Theo dõi được chỉ số cơ thể.
- Có báo cáo tiến độ.
- Có hệ thống đề xuất tập luyện.
- Có chức năng backup và restore đáng tin cậy.
- Có tài liệu hướng dẫn.
- Có kết quả kiểm thử.
- Không cần backend.
- Không phát sinh chi phí vận hành bắt buộc.

Không đánh dấu PASS cho chức năng chưa được kiểm chứng.

Phân biệt rõ:

- IMPLEMENTED.
- TESTED.
- PASS.
- FAIL.
- BLOCKED.
- NOT_IMPLEMENTED.

---

# 28. Chỉ thị thực thi dành cho Codex

Bắt đầu triển khai ngay từ Phase 0, sau đó lần lượt hoàn thành Phase 1 đến Phase 6.

Không dừng lại ở việc phân tích hoặc lập kế hoạch.

Không chỉ tạo mockup.

Không tạo chức năng giả hoặc nút bấm không có nghiệp vụ.

Không tự ý bỏ bớt chức năng trong đặc tả.

Không phát sinh kiến trúc backend, tài khoản, phân quyền hoặc dịch vụ thương mại ngoài phạm vi.

Được chủ động xử lý các quyết định kỹ thuật thông thường, nhưng phải ghi lại quyết định và lý do trong tài liệu.

Đối với các thay đổi nghiệp vụ quan trọng hoặc có nguy cơ mất dữ liệu, phải báo cáo Owner trước khi thực hiện.

Sau mỗi phase:

1. Hoàn thành code.
2. Chạy build.
3. Chạy test.
4. Kiểm tra kết quả.
5. Cập nhật tracker.
6. Cập nhật tài liệu.
7. Commit mã nguồn.
8. Báo cáo các vấn đề chưa hoàn thành.
9. Chuyển sang phase tiếp theo nếu không có blocker thực sự.

Nếu môi trường không có thiết bị Android hoặc emulator, thực hiện toàn bộ kiểm thử khả thi, ghi rõ phần chưa được kiểm chứng trên thiết bị và không tuyên bố nghiệm thu hoàn tất.

Không cần chờ Owner xác nhận từng bước kỹ thuật thông thường.

Khi hoàn tất, bàn giao:

- Toàn bộ source code.
- Release APK.
- Hướng dẫn build lại.
- Hướng dẫn cài đặt.
- Hướng dẫn sử dụng.
- Hướng dẫn backup và restore.
- Báo cáo kiểm thử.
- Báo cáo nghiệm thu từng module.
- Danh sách giới hạn và vấn đề còn tồn tại.
- Đề xuất nâng cấp nếu cần.

Ưu tiên cao nhất: dữ liệu chính xác, không mất lịch sử, thao tác nhanh khi tập luyện và khả năng sử dụng ổn định trong nhiều năm.

Hãy bắt đầu triển khai dự án TNT Gym Personal.
