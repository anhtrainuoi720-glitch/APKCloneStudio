# APK Clone Studio 0.3.0

Android native (Kotlin), không cần root, package `com.vy.apkclone`, minSdk 30 (Android 11), targetSdk 35.

## Trạng thái module

| Module | Trạng thái |
| --- | --- |
| APK Analyzer | Đã có mã nguồn (đã sửa lỗi biên dịch của bản 0.2.0) |
| App Cloner (Work Profile) | Đã có mã nguồn, chưa kiểm thử trên máy thật |
| APK Editor / Builder / Signer | Chưa triển khai (cần engine riêng) |
| Crash Analyzer | Chưa triển khai |

Chưa có kết quả biên dịch hay chạy thử nào. Mã được viết và rà bằng tay.

## Build

Cách 1, Android Studio (JDK 17, Android SDK 35): mở thư mục dự án, chọn Build > Build APK(s).

Cách 2, dòng lệnh: `./gradlew assembleDebug`

Cách 3, không cần máy tính: đẩy thư mục này lên GitHub. Workflow `.github/workflows/build.yml` tự build và đưa `app-debug.apk` vào mục Artifacts của lần chạy.

APK nằm ở `app/build/outputs/apk/debug/app-debug.apk`.

## App Cloner hoạt động thế nào

Ứng dụng được cài ở cả hồ sơ cá nhân và Work Profile. Hồ sơ cá nhân tạo Work Profile (`ACTION_PROVISION_MANAGED_PROFILE`), chọn app rồi gửi yêu cầu qua cross-profile intent filter. Bên trong Work Profile, app là profile owner, hỏi xác nhận rồi gọi `enableSystemApp` (app hệ thống) hoặc `installExistingPackage` (app đã cài). Bản nhân bản có dữ liệu và tài khoản riêng.

Dùng:

1. Mở APK Clone Studio ở hồ sơ cá nhân, bấm TẠO WORK PROFILE và làm theo màn hình hệ thống.
2. Mở lại app ở hồ sơ cá nhân, chọn ứng dụng, bấm NHÂN BẢN.
3. Xác nhận hộp thoại hiện ra trong Work Profile.
4. Mở bản nhân bản từ launcher (biểu tượng có cặp tài liệu) hoặc từ danh sách trong app khi chạy ở Work Profile.

Giới hạn:

- Chỉ nhân bản được ứng dụng đã cài trên máy. Không đổi tên package hay biểu tượng bản nhân bản.
- Một Work Profile cho mỗi máy; ROM hoặc chính sách có thể chặn việc tạo.
- Ứng dụng phát hiện Work Profile, cần Google Play Services/tài khoản riêng, hoặc gắn chặt với máy có thể không chạy.
- Nếu NHÂN BẢN báo chưa sẵn sàng: mở APK Clone Studio trong Work Profile một lần (bước này bật lại cấu hình cross-profile) rồi thử lại.

## Cấu trúc

```
app/src/main/java/com/vy/apkclone/
  MainActivity.kt          giao diện
  ApkAnalyzer.kt           phân tích APK
  ApkModels.kt             kết quả phân tích
  WorkProfileManager.kt    engine App Cloner
  CloneAdminReceiver.kt    profile owner
  ProvisioningActivities.kt  hai activity hệ thống yêu cầu khi tạo profile
  CloneRequestActivity.kt  nhận yêu cầu nhân bản trong Work Profile
```
