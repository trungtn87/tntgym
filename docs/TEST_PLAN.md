# Kế hoạch kiểm thử

`testDebugUnitTest` kiểm tra volume thường và warm-up, các quy ước tạ đôi, phân loại loại đo, e1RM, tính lại PR, trung bình cân, gợi ý tải và xuất đúng phạm vi. Kiểm tra backup JSON, AES-GCM, checksum, mật khẩu sai và ciphertext bị đổi.

`connectedDebugAndroidTest` chạy luồng Room trong RAM, mở lại DB thật, giao dịch dời lịch, nhấn bắt đầu đồng thời, snapshot giáo án, timer và rollback khi khôi phục lỗi. Migration 1 → 2 được đối chiếu bằng schema Room đã xuất. Bộ thử Room dùng 1.095 buổi tổng hợp qua ba năm để đối chiếu kết quả truy vấn và volume. Compose test khởi chạy, chuyển tab, bắt đầu buổi trống, lưu một phần và mở tiến độ. CI cấu hình emulator Android 13 và bật chế độ máy bay trước khi chạy Android test.

Trên điện thoại Owner cần kiểm tra quy trình cài cập nhật với khóa thực tế, sử dụng trong nền và khi màn hình tắt, force-stop đang tập, thông báo Android từ chối quyền, reboot trong lúc bấm giờ, widget các cỡ, chụp ảnh, xác thực, Health Connect có dữ liệu từ nhiều nguồn và sao lưu qua trình chọn tệp. Đo hiệu năng bằng dữ liệu thử tách biệt khỏi dữ liệu thật, gồm khởi động, cuộn nhật ký và thao tác trên lịch sử nhiều năm.
