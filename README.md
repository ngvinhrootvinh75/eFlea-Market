# eFlea Market

Ứng dụng Android mua bán đồ cũ. Người dùng đăng bán, tìm kiếm, nhắn tin, giao dịch và thanh toán ngay trên ứng dụng, có hỗ trợ AI khi đăng tin, tìm kiếm, gợi ý giá bán.

Đồ án môn NT118.R11 - Phát triển ứng dụng trên thiết bị di động, Trường ĐH Công nghệ Thông tin, ĐHQG-HCM. Giảng viên hướng dẫn: ThS Trần Mạnh Hùng. Nhóm 28.

## Thành viên

| Họ tên | MSSV |
|---|---|
| Võ Diệp Thành | 24521644 | 
| Nguyễn Nhật Thanh | 24521633 | 


## Tính năng

- Đăng ký, đăng nhập bằng email, số điện thoại, Google, Facebook; quên mật khẩu; ghi nhớ đăng nhập
- Đăng tin tối đa 5 ảnh, quản lý tin đăng (sửa, xoá, đánh dấu đã bán)
- Tìm kiếm theo từ khoá không dấu, lọc theo giá, danh mục, tình trạng
- Lưu tin yêu thích
- Nhắn tin realtime giữa người mua và người bán, gửi ảnh và video
- Giao dịch: đề nghị giá, chấp nhận hoặc từ chối, hẹn gặp trên bản đồ hoặc giao hàng tận nơi
- Thanh toán bằng mã VietQR, tự động xác nhận qua webhook SePay, hoặc tiền mặt khi nhận hàng
- Thông báo đẩy (FCM), đánh giá người bán, báo cáo vi phạm
- Trang quản trị: quản lý người dùng, duyệt tin, xử lý báo cáo

Tính năng AI (Google Gemini, gọi qua server):

- Tự điền thông tin tin đăng từ ảnh sản phẩm
- Gợi ý khoảng giá tham khảo
- Tìm kiếm bằng hình ảnh và bằng câu mô tả tự nhiên
- Kiểm duyệt tin đăng tự động
- Trợ lý ảo hỗ trợ tìm đồ, tham khảo giá

## Công nghệ

| Thành phần | Công nghệ |
|---|---|
| Ngôn ngữ, giao diện | Java, XML, Material Design 3 |
| Kiến trúc | MVVM (ViewModel, LiveData, Repository) |
| Xác thực, dữ liệu | Firebase Authentication, Cloud Firestore, Cloud Messaging |
| Lưu ảnh | Cloudinary, Glide |
| Gọi API | OkHttp, HttpURLConnection |
| Bản đồ | osmdroid (OpenStreetMap) |
| Backend | Node.js trên Vercel (xem repo eFlea-Server) |

Yêu cầu: Android 7.0 trở lên (minSdk 24), targetSdk 37.

## Kiến trúc

Ứng dụng làm việc trực tiếp với Firebase cho các thao tác thông thường. Các chức năng AI và thanh toán đi qua backend serverless, kèm ID Token của người dùng, nên khoá bí mật không nằm trong ứng dụng.

Backend: https://github.com/ngvinhrootvinh75/eFlea-Server

## Cấu trúc thư mục

```
app/src/main/java/com/example/efleamarket/
  activities/    các màn hình (Activity)
  adapters/      Adapter cho RecyclerView
  viewmodels/    ViewModel
  repositories/  truy cập Firebase, backend, Cloudinary
  utils/         tiện ích (ví dụ BottomNavInsets)
app/src/main/res/layout/   layout XML
```

[Kiểm tra lại tên thư mục cho đúng với dự án]

## Cài đặt và chạy

1. Clone dự án và mở bằng Android Studio (JDK 11), đồng bộ Gradle.
2. Thêm file `google-services.json` của dự án Firebase vào thư mục `app/`.
3. Cấu hình địa chỉ backend và thông tin Cloudinary: [ghi rõ file và tên biến cấu hình].
4. Chạy bằng Android Studio, hoặc tạo APK:

```
./gradlew assembleDebug
```

APK nằm tại `app/build/outputs/apk/debug/app-debug.apk`.
