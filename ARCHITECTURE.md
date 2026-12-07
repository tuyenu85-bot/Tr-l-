# Kiến trúc Nam – Trinh

## Luồng giọng nói

`MainActivity` → `AssistantService` (foreground microphone) → `SpeechRecognizer` → wake phrase/persona → `OnDeviceAi` (Gemma 4 E2B + LiteRT-LM) → `AndroidToolSet` → Android Intent / `AssistantAccessibilityService` → kết quả công cụ được trả lại model → phản hồi cuối → `TextToSpeech` → quay lại nghe. Nếu chưa tải/nạp model, `CommandEngine` + `AgentPlanner` + `AgentExecutor` là chế độ dự phòng. Câu hỏi tra cứu online có thể gọi `WebKnowledge`.

## Phân quyền trách nhiệm

- Activity chỉ cấu hình và khởi động/dừng dịch vụ; không giữ microphone.
- Foreground service quản lý vòng đời nhận dạng/TTS và timeout phiên.
- Accessibility service là lớp duy nhất được phép quan sát và thao tác cây giao diện ứng dụng khác.
- Command engine không báo thành công khi không dispatch được thao tác; thao tác nhạy cảm chuyển sang UI xác nhận Android.
- Các chuỗi tác vụ chạy tuần tự, dừng khi một bước trả lỗi nhận diện được và đọc lại màn hình sau bước cuối.

## Quy tắc an toàn

- Không tự điền mật khẩu/OTP, không vượt khóa màn hình, không tự gửi SMS hoặc tự thực hiện cuộc gọi.
- Không tuyên bố thao tác thành công chỉ vì đã phát lệnh; phản hồi phân biệt “đã mở/đã gửi thao tác” và nội dung quan sát được.
- Người dùng có thể tạm dừng hoặc dừng hẳn dịch vụ bằng bảng nổi/lệnh thoại.
