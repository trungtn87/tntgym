# Giáo án nhập và xuất bằng tệp

TNT Gym dùng tệp JSON UTF-8, đuôi đề xuất `.tntgym.json`, để mang một giáo án giữa các chu kỳ hoặc thiết bị. Bài tập, chỉ định, hướng dẫn và lịch từng tuần nằm trong tệp. Ứng dụng không cài sẵn một lịch cá nhân và không tự tăng số hiệp theo tuần.

## Nhập trên điện thoại

1. Mở **Lịch tập → Giáo án → Nhập giáo án** và chọn tệp JSON.
2. Xem trước tên, mục tiêu, hướng dẫn và từng tuần. Bài theo thời gian hiển thị giây/phút; bài theo số lần hiển thị khoảng số lần; ngày nghỉ có nhãn riêng.
3. Chọn tạo lịch hoặc chỉ lưu giáo án. Khi tạo lịch, chọn ngày bắt đầu và giờ tập nếu muốn nhận nhắc lịch. Ngày 1 của tuần 1 chính là ngày đã chọn; để lịch thứ 2–Chủ nhật khớp một tệp được thiết kế theo tuần, chọn thứ Hai.
4. Xem các ngày trùng với lịch đã có. Nhập giáo án bổ sung lịch mới, không xóa lịch cũ. Có thể đổi ngày bắt đầu hoặc chỉ nhập mẫu buổi.
5. Chọn kích hoạt nếu muốn dùng giáo án này làm giáo án đang hoạt động, rồi xác nhận nhập.

Nhập cùng mã giáo án, cùng revision và cùng ngày bắt đầu bị chặn để tránh nhập trùng. Để dùng lại tháng sau, chọn một ngày bắt đầu mới hoặc sao chép giáo án. Khi đổi nội dung tệp, tăng `revision`.

## Xuất và chỉnh cho chu kỳ tiếp theo

Chọn **Xuất tệp** trên giáo án, đặt tên và chọn nơi lưu. Tệp xuất có đầy đủ định nghĩa của các bài tập được tham chiếu. Không đưa hồ sơ cá nhân, cân nặng, ảnh, tọa độ GPS hoặc lịch sử tập vào tệp giáo án.

Trong app, sửa nội dung giáo án làm tăng revision; chỉ đổi ngày bắt đầu không tăng revision. Sao chép tạo một giáo án độc lập. Giáo án đã tạo lịch là một bản mẫu: sửa mẫu không sửa ngược những buổi đã tạo hoặc đã tập. Chu kỳ mới nên dùng bản sao hoặc tệp revision mới với ngày bắt đầu mới.

Giáo án cũ chưa có lịch từng ngày vẫn dùng được: chọn các thứ trong tuần để ứng dụng luân phiên các mẫu buổi như trước. Mẫu này cũng có thể xuất ra JSON. Giáo án có `cycle` dùng chính lịch khai báo trong tệp.

## Định dạng v1

- [JSON Schema](program-file.schema.json) kiểm tra cấu trúc.
- [Tệp mẫu hai tuần](examples/program-cycle-v1.tntgym.json) minh họa số hiệp thay đổi theo tuần, ngày nghỉ và bài theo thời gian. Đây là ví dụ định dạng để chỉnh theo người tập.
- `ProgramFormat.read` trong app là bộ kiểm tra cuối cùng: ngoài schema, kiểm tra mã trùng, tham chiếu, loại đo và các giới hạn liên quan nhau.

| Trường | Ý nghĩa |
|---|---|
| `format` | Bắt buộc là `tntgym.program`. Phân biệt với bản sao lưu toàn ứng dụng. |
| `schemaVersion` | Phiên bản cấu trúc, hiện là `1`. |
| `id` | Mã ổn định của giáo án bên ngoài. Giữ nguyên khi sửa cùng giáo án. |
| `revision` | Phiên bản nội dung, số nguyên 1–1.000.000; mặc định 1. Tăng khi đổi bài, chỉ định hoặc lịch. |
| `program` | Tên, mục tiêu, số tuần, lưu ý, mẫu buổi và chu kỳ. |
| `exercises` | Danh mục bài đầy đủ dùng trong giáo án, gồm đơn vị đo và hướng dẫn. |

Mã `id` của giáo án, mẫu buổi và bài tập dài 1–120 ký tự; bắt đầu bằng chữ Latin hoặc số; phần còn lại có thể thêm `.`, `_`, `:`, `-`. Không lấy tên tiếng Việt làm mã. Tên hiển thị và hướng dẫn dùng tiếng Việt bình thường.

### Nội dung giáo án

`program` có `name`, `goal`, `weeks` (1–52), `notes`, `templates`, `cycle`. Mỗi mẫu buổi có `id`, `name`, `items`, `notes` và `estimatedMinutes` tùy chọn. Thời lượng ước tính là tổng thời gian dự kiến của buổi, gồm khởi động, nghỉ và thả lỏng; nó không tự đặt thời lượng cho từng bài.

Mỗi ngày trong `cycle` có:

```json
{"week": 1, "day": 1, "templateId": "main-week-1"}
```

hoặc:

```json
{"week": 1, "day": 2, "restDay": true, "title": "Nghỉ phục hồi"}
```

`week` bắt đầu từ 1, `day` từ 1 đến 7. Ngày thực tế = ngày bắt đầu + `(week - 1) × 7 + day - 1`. Một cặp tuần/ngày chỉ xuất hiện một lần. Ngày nghỉ không có `templateId`. Ngày không khai báo không tạo mục lịch; để thể hiện rõ ngày nghỉ, khai báo `restDay` cho ngày đó.

Mẫu buổi có thể được dùng lại ở nhiều ngày. Để tăng dần từ tuần 1 sang tuần 2, tạo hai mẫu buổi với chỉ định khác nhau và tham chiếu đúng mẫu trong từng tuần. Không có quy tắc tăng tải hoặc số hiệp ngầm bên trong app.

### Bài tập và chỉ định

`exercises` yêu cầu mỗi bài có `id`, `name`, `muscle`, `equipment`; nên khai báo rõ `measure`. Các kiểu đo là `LOAD`, `BODY`, `LOADED_BODY`, `ASSISTED`, `TIME`, `CARDIO`. Bài có thể kèm `english`, `instructions`, `breathing`, `mistakes`, `safety`, `video`, `source` và thông tin mô tả khác trong schema. Video chỉ chấp nhận URL HTTP/HTTPS.

Mỗi phần tử `items` tham chiếu `exerciseId` và có thể khai báo:

| Trường | Đơn vị / quy tắc |
|---|---|
| `count` | Số hiệp, 1–30; mặc định 3. |
| `minReps`, `maxReps` | Số lần mỗi hiệp, từ 1 đến 10.000, tối đa không nhỏ hơn tối thiểu. Bỏ hai trường này với bài thời gian/cardio; giá trị mặc định không dùng để hiển thị mục tiêu của loại đó. |
| `seconds` | Giây mỗi hiệp, 1–86.400. Bắt buộc với `TIME`. |
| `distanceKm` | Km mỗi hiệp, lớn hơn 0 và tối đa 2.000. `CARDIO` cần ít nhất thời gian hoặc quãng đường. |
| `restSeconds` | Giây nghỉ giữa hiệp, 0–1.800. |
| `load` | Tạ kg, 0–2.000, chỉ dùng cho `LOAD`, `LOADED_BODY`, `ASSISTED`. |
| `perSide` | `true` nếu số lần ghi cho mỗi bên. Một hiệp gồm cả hai bên; tổng rep và volume tính cả hai bên. |
| `perHand` | Quy ước kg mỗi tay, chỉ khi `equipment` là `Dumbbell`. |
| `rir`, `rpe` | Mục tiêu tùy chọn từ 0 đến 10. |
| `kind` | `WARMUP`, `WORK`, `DROP`, `FAILURE`, `BACKOFF`, `SUPERSET`, `BODY`, `TIMED`. |
| `notes`, `group` | Lưu ý bài và nhóm superset tùy chọn. |

Bài theo số lần không dùng `seconds`/`distanceKm`. `TIME` không dùng quãng đường. Các mục tiêu được đưa vào buổi tập mới dưới dạng chỉ định; người tập chỉnh theo kết quả thực tế rồi đánh dấu hoàn thành. Thời gian/tạ đã khai báo luôn được ưu tiên hơn kết quả lần trước. Quy ước mỗi bên và tổng số lần được so sánh riêng.

## Giữ dữ liệu khi đổi chu kỳ

Nhập diễn ra trong một giao dịch: kiểm tra toàn bộ trước khi ghi. Một lỗi làm hủy cả thao tác, không để lại giáo án hoặc lịch nửa chừng.

- Mỗi lần nhập hợp lệ tạo một giáo án cục bộ mới, giữ nguyên các buổi đã tập, hồ sơ, số đo và ảnh.
- Mã bài đã có chỉ được dùng lại nếu tên, loại đo, dụng cụ và nhóm cơ phù hợp. Xung đột bị báo lỗi để người tạo tệp đổi mã.
- Khi cùng một bài được dùng lại, hướng dẫn không rỗng trong tệp cập nhật danh mục. Ghi chú cá nhân, yêu thích và trạng thái lưu trữ được giữ. Trường hướng dẫn rỗng không xóa nội dung đã có.
- Buổi đã bắt đầu giữ bản chụp bài, đơn vị đo, hướng dẫn và chỉ định. Nhập chu kỳ mới không sửa nội dung lịch sử.
- Tạo lại cùng lịch không nhân đôi hoặc làm sống lại buổi đã dời/đã tập.
- Giáo án đã có lịch từng ngày không cho đổi mốc bắt đầu để tránh trộn hai chu kỳ. Nếu cần đổi ngày của các buổi đã tạo, dùng thao tác dời lịch; nếu cần chu kỳ mới, sao chép hoặc nhập với ngày bắt đầu mới.

## Giới hạn và tương thích

Tệp tối đa 2 MiB, UTF-8, tối đa 32 tầng lồng nhau; 1–500 bài tập; 1–200 mẫu buổi; mỗi mẫu 1–100 bài. Trường không được hỗ trợ, kiểu đo không hợp lệ, tham chiếu thiếu và phiên bản cấu trúc khác bị từ chối với thông báo tiếng Việt. Tệp không thực thi mã, không tải nội dung mạng và không chứa chỉ dẫn điều khiển ứng dụng ngoài việc mô tả giáo án.

Nhập giáo án khác với **Sao lưu và khôi phục**: bản sao lưu có toàn bộ dữ liệu cá nhân và dùng đuôi `.tntgym`; tệp giáo án chỉ mang kế hoạch và định nghĩa bài. Bản app hỗ trợ định dạng này đọc được các bản sao lưu cũ nhờ giá trị mặc định cho trường mới. App cũ chưa có chức năng này cần được cập nhật trước khi nhập giáo án v1 hoặc khôi phục bản sao lưu mới.
