# Quy tắc nghiệp vụ

- Mỗi thời điểm có tối đa một giáo án chính và một buổi đang tập. Giáo án có thể có các buổi mẫu lặp theo chu kỳ. Chỉnh sửa giáo án giữ nguyên mục lịch đã tạo và buổi đã bắt đầu.
- Dời lịch đổi trạng thái bản gốc thành RESCHEDULED và tạo thực thể kế tiếp có tham chiếu về bản gốc. Bản kế tiếp giữ nội dung và chương trình đã được lên lịch. Khi dời nhiều buổi, tất cả thay đổi nằm trong một giao dịch. Ngày nghỉ đứng ngoài chỉ số hoàn thành và chặn tạo lịch chu kỳ mới trên ngày đó.
- Lịch PLANNED trong quá khứ hiển thị là lỡ buổi. Có thể bắt đầu, dời hoặc bỏ qua.
- Buổi tập lưu set hợp lệ ngay khi chỉnh sửa. Set chưa đánh dấu hoàn thành có thể giữ dữ liệu dở. Kết quả chưa thực hiện không tham gia thống kê.
- Timer lưu deadline theo elapsed realtime và số lần khởi động thiết bị. Sau reboot, timer đang đếm dừng và giao diện ghi rõ lý do. WorkManager có thể giao thông báo sau thời điểm giao diện đếm về 0 tùy chính sách Android.
- Buổi lưu một phần tính là buổi có dữ liệu và không tăng số buổi hoàn thành lịch. Lịch gốc đã dời đứng ngoài mẫu số hoàn thành.
- Dinh dưỡng cho phép nhập tổng ngày hoặc từng bữa cho một ngày để tránh tính trùng.
