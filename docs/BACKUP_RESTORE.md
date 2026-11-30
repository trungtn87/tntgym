# Sao lưu và khôi phục

Trong Cá nhân → Cài đặt và sao lưu, chọn **Xuất bản sao lưu**. Chọn có kèm ảnh hình thể hay không, rồi chọn nơi lưu bằng trình chọn tệp Android. Có thể đặt mật khẩu từ 12 ký tự để dùng AES-256-GCM với PBKDF2-HMAC-SHA256 (600.000 vòng), salt 16 byte và nonce 12 byte ngẫu nhiên. Dữ liệu dạng đọc được chứa thông tin cá nhân. Giữ tệp và mật khẩu ở nơi riêng.

Khôi phục qua **Chọn bản sao để khôi phục**. Ứng dụng kiểm tra phiên bản, kích thước, SHA-256, các liên kết chính và số bản ghi trước khi hiển thị bản xem trước. Sau xác nhận, bản hiện tại được ghi vào vùng riêng bằng AtomicFile. Room thay dữ liệu trong một giao dịch và đối chiếu số bản ghi. Có thể xuất bản lưu trước khôi phục từ Cài đặt. Nếu bản sao không có ảnh thì sau khi thay dữ liệu, những ảnh trước đó nằm ở bản lưu trước khôi phục. Timer đang chạy được dừng khi khôi phục.

Schema tệp 1 chứa phiên bản ứng dụng, thời điểm, số bản ghi, SHA-256 và payload JSON. Giới hạn của một tệp là 64 MiB. Danh mục hệ thống có thể được bổ sung sau khôi phục. Thiết lập DataStore, quyền hệ thống và quyền thư mục gắn thiết bị, được chọn lại trên điện thoại mới.

Sao lưu định kỳ tạo một tệp đọc được không kèm ảnh mỗi tuần ở thư mục do người dùng cấp quyền. Android và nhà cung cấp tệp có thể trì hoãn công việc. Chọn thư mục cục bộ để giữ bản sao trên máy. Chọn nhà cung cấp Drive nếu muốn chính nhà cung cấp đó nhận tệp.
