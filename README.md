# NAM – TRINH AI | Android Studio project

Dự án Android native (Java) cho một trợ lý giọng nói hai persona, điều khiển ứng dụng Android qua Accessibility và thực hiện các tác vụ hệ thống trong phạm vi API Android cho phép.

## Mục tiêu thiết kế

- Hai persona giọng nói: Nam (pitch thấp hơn) và Trinh (pitch cao hơn); đổi tên câu gọi được trong ứng dụng.
- Gọi trợ lý bằng “Ê Nam”, “Ê Trinh”, hoặc gọi tên đã đặt ở đầu câu. Trong phiên hội thoại không cần lặp câu gọi; có thể gọi tên persona kia để chuyển giọng.
- Nhận dạng tiếng Việt; ưu tiên SpeechRecognizer on-device nếu máy có dịch vụ nhận dạng ngoại tuyến tương thích, nếu không dùng dịch vụ nhận dạng hệ thống và yêu cầu offline khi có thể.
- AI hội thoại tổng quát chạy trực tiếp trên điện thoại bằng LiteRT-LM + Gemma 4 E2B (mô hình khoảng 2,59 GB, tải riêng qua Wi-Fi sau khi cài app). Không cần API AI trả phí để suy luận. AI giữ ngữ cảnh hội thoại, đọc mục tiêu, lập kế hoạch và gọi các công cụ Android để thao tác.
- Hội thoại tự trở về chế độ chờ sau 60–120 giây không có yêu cầu (mặc định 90 giây).
- Dịch vụ foreground microphone, thông báo thường trực, giữ CPU thức khi chờ, rung và yêu cầu bật sáng màn hình ngắn khi nhận câu gọi. Không mở khóa hoặc vượt qua bảo mật màn hình khóa.
- Mở ứng dụng bất kỳ đã cài theo tên hiển thị; tìm/liệt kê ứng dụng.
- Điều khiển giao diện ứng dụng khác bằng Accessibility: đọc chữ trên màn hình, bấm theo nhãn, nhấn giữ, nhập/xóa nội dung ô đang focus, sao chép nội dung ô, cuộn, vuốt bốn hướng, chạm tọa độ, Back, Home, bảng thông báo, cài đặt nhanh, khóa màn hình và chụp màn hình.
- Thực hiện chuỗi hành động nói liên tiếp bằng “rồi”, “sau đó”, “tiếp theo”; đợi giữa các bước và đọc lại nội dung màn hình cuối để báo trạng thái quan sát được.
- Tác vụ hệ thống: mở cài đặt Wi-Fi/Bluetooth/âm thanh, tăng giảm âm lượng, mở màn hình gọi, soạn SMS nháp, đặt báo thức, tìm kiếm web, tra cứu câu hỏi qua nguồn DuckDuckGo Instant Answer miễn phí và tính toán số học có ngoặc.
- Bảng nổi có thể kéo bằng thanh tiêu đề, tạm dừng/tiếp tục trợ lý, kết thúc phiên và ẩn; bảng tự mờ khi không thao tác.

## Mở dự án

1. Giải nén ZIP.
2. Android Studio → **Open** → chọn thư mục `NamTrinhAssistant` (nơi có `settings.gradle`).
3. Dùng JDK 17 trở lên; dự án cấu hình Android Gradle Plugin 8.7.3, Gradle 8.9, compileSdk 35, minSdk 29.
4. Chờ Gradle Sync; cài Android SDK Platform 35 nếu Android Studio yêu cầu.
5. Kết nối điện thoại, chọn Run.

## Cấp quyền lần đầu

1. Cấp Microphone. Cấp Notifications trên Android 13+ để thấy thông báo dịch vụ.
2. Trong app, mở **Bật quyền Trợ năng** → bật **Nam – Trinh điều khiển ứng dụng**. Đây là quyền bắt buộc cho thao tác trong ứng dụng khác.
3. Trên Oppo/ColorOS, cho phép chạy nền/không hạn chế pin nếu muốn duy trì chờ lâu. Hệ thống có thể vẫn giới hạn microphone khi khóa màn hình.
4. Quyền hiển thị lớp phủ thông thường không cần thiết cho bảng nổi này vì bảng được tạo bằng loại cửa sổ Accessibility Overlay.
5. Bấm **BẬT TRỢ LÝ / CHỜ CÂU GỌI** khi app đang mở. Android 14+ yêu cầu microphone foreground service được khởi chạy trong điều kiện hợp lệ khi ứng dụng đang hiển thị.

## Ví dụ lệnh

- `Ê Nam`, `Ê Trinh`, `Nam ơi mở YouTube`
- `Mở YouTube rồi bấm Tìm kiếm rồi nhập cách tính khối lượng thép`
- `Đọc màn hình`, `Bấm Đăng nhập`, `Nhấn giữ tên tệp`, `Nhập nội dung`, `Xóa ô nhập`
- `Cuộn xuống`, `Vuốt trái`, `Chạm tọa độ 500 800`, `Quay lại`, `Về màn hình chính`
- `Liệt kê ứng dụng đã cài`, `Tìm app máy tính`
- `Tìm kiếm cách tính khối lượng thép hộp`
- `Đặt báo thức 6 giờ 30`
- `Gọi 09xxxxxxxx` (mở trình gọi để người dùng xác nhận)
- `Soạn tin nhắn 09xxxxxxxx nội dung Tôi sẽ đến muộn` (mở bản nháp để người dùng kiểm tra và gửi)
- `Tính (200*600)/1000`
- `Kết thúc` (kết thúc hội thoại, vẫn chờ câu gọi); `Tắt trợ lý` (dừng dịch vụ)

## Cấu trúc mã nguồn

- `MainActivity.java`: giao diện, cấu hình tên persona, thời gian chờ, cấp quyền và lệnh thử bằng chữ.
- `service/AssistantService.java`: foreground service, SpeechRecognizer, TTS, wake phrase, chuyển persona, rung, bật sáng màn hình ngắn, timeout và giữ CPU thức.
- `service/AssistantAccessibilityService.java`: đọc cây giao diện, tìm node, click/long-click, nhập liệu, cử chỉ, global actions và bảng nổi.
- `core/CommandEngine.java`: phân tích lệnh, định tuyến hệ thống, chuỗi tác vụ, mở app và phản hồi.
- `ai/OnDeviceAi.kt`: nạp Gemma 4 E2B bằng LiteRT-LM, giữ cuộc hội thoại và thực hiện suy luận offline.
- `ai/AndroidToolSet.kt`: bộ công cụ AI có thể gọi để mở app, đọc màn hình, bấm, nhập liệu, cuộn, tra cứu, tính toán, đặt báo thức, mở trình gọi và tạo SMS nháp.
- `core/ModelManager.java`: tải mô hình lớn bằng Android DownloadManager qua Wi-Fi.
- `agent/AgentPlanner.java`, `AgentPlan.java`, `AgentExecutor.java`: bộ phân rã/thực thi cục bộ dự phòng khi chưa nạp mô hình.
- `core/ExpressionCalculator.java`: bộ phân tích biểu thức số học an toàn, không dùng eval.
- `core/AssistantPrefs.java`: lưu tên persona và thời gian chờ.
- `util/TextNormalizer.java`: so khớp nhãn tiếng Việt không phụ thuộc dấu.

## Giới hạn nền tảng cần biết

- Accessibility chỉ thao tác được phần giao diện mà ứng dụng đích công khai cho dịch vụ Trợ năng. CAPTCHA, màn hình bảo mật, nội dung canvas/đồ họa tùy biến, một số WebView, trường mật khẩu/OTP hoặc app chủ động chặn trợ năng có thể không đọc/điều khiển được.
- Cuộc gọi và SMS được mở ở màn hình xác nhận/soạn nháp; ứng dụng không tự ý gọi hoặc gửi tin nhắn.
- Android/ColorOS có thể ngắt nhận dạng liên tục khi khóa màn hình hoặc hạn chế nền dù đã cấp quyền và bỏ tối ưu pin. Ứng dụng không vượt qua khóa bảo mật.
- Pitch tạo khác biệt cao/thấp giữa hai persona; giọng nam/nữ thực tế phụ thuộc engine và gói giọng tiếng Việt đã cài trên điện thoại.
- AI hội thoại dùng Gemma 4 E2B chạy trên CPU qua LiteRT-LM. Model không nằm trong ZIP; sau khi cài app cần tải riêng khoảng 2,59 GB qua Wi-Fi và bấm Nạp mô hình. Lần nạp đầu có thể mất thời gian và cần đủ RAM/trống bộ nhớ. Nếu không tải/nạp model, ứng dụng vẫn dùng bộ lệnh cục bộ dự phòng.
- Gemma 4 có khả năng suy luận và gọi công cụ, nhưng vẫn có thể hiểu sai mục tiêu hoặc chọn nhầm thành phần giao diện. Ứng dụng yêu cầu đọc màn hình trước/sau thao tác và báo lỗi nếu không tìm thấy phần tử; người dùng cần quan sát kết quả thực tế, đặc biệt khi thao tác trên ứng dụng lạ.
- Tra cứu web dùng endpoint công khai miễn phí của DuckDuckGo Instant Answer; câu hỏi và từ khóa tra cứu được gửi qua Internet tới nguồn này. Suy luận LLM vẫn chạy trên điện thoại, không gửi hội thoại tới API AI trả phí.
- Kết quả cuối chuỗi được đối chiếu bằng văn bản mà Accessibility đọc được; đây không phải xác minh ngữ nghĩa hoàn hảo và không đảm bảo phát hiện mọi lỗi của app đích.

## Trạng thái kiểm tra trong môi trường tạo mã

Các lớp Java thuần (bộ lập kế hoạch, biểu thức và chuẩn hóa văn bản) đã được biên dịch kiểm tra. Không có Android SDK hoặc bản phân phối Gradle tải sẵn trong môi trường này; truy cập mạng để tải Gradle bị chặn, nên chưa thể chạy Android Gradle Build tại đây. Việc build APK cần thực hiện trong Android Studio với SDK 35 và JDK 17+.

## Mô hình AI offline được sử dụng

- Runtime: LiteRT-LM Android `0.18.0` (CPU backend để ưu tiên tương thích và độ ổn định của tool calls).
- Model: `litert-community/gemma-4-E2B-it-litert-lm`, tệp `gemma-4-E2B-it.litertlm` (~2,59 GB, Apache-2.0).
- Tệp model được tải riêng từ Hugging Face; không đóng gói trong ZIP/APK vì dung lượng lớn.
- Tài liệu runtime: https://developers.google.com/edge/litert-lm/android
- Model: https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm
