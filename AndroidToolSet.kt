package vn.namtrinh.assistant.ai

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import android.os.Handler
import android.os.Looper
import com.google.ai.edge.litertlm.Tool
import com.google.ai.edge.litertlm.ToolParam
import com.google.ai.edge.litertlm.ToolSet
import vn.namtrinh.assistant.core.ExpressionCalculator
import vn.namtrinh.assistant.core.WebKnowledge
import vn.namtrinh.assistant.service.AssistantAccessibilityService
import vn.namtrinh.assistant.util.TextNormalizer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Narrow tools exposed to the on-device model; sensitive actions stop at Android confirmation UI. */
class AndroidToolSet(private val context: Context) : ToolSet {
    @Tool(description = "Open an installed Android app by its visible app name. Use this before interacting with another app.")
    fun openApp(@ToolParam(description = "Visible name of the installed app, for example YouTube or Zalo") appName: String): String = onMain {
        try {
            val pm = context.packageManager
            val q = TextNormalizer.fold(appName)
            if (q.isBlank()) return@onMain "Tên ứng dụng đang trống."
            val apps = pm.getInstalledApplications(0)
            val match = apps.firstOrNull { TextNormalizer.fold(pm.getApplicationLabel(it).toString()) == q }
                ?: apps.firstOrNull { TextNormalizer.fold(pm.getApplicationLabel(it).toString()).contains(q) }
            if (match == null) return@onMain "Không tìm thấy ứng dụng đã cài tên $appName."
            val launch = pm.getLaunchIntentForPackage(match.packageName) ?: return@onMain "Ứng dụng ${pm.getApplicationLabel(match)} không có màn hình khởi chạy công khai."
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            "Đã gửi lệnh mở ${pm.getApplicationLabel(match)}. Hãy đọc màn hình để xác nhận ứng dụng đã mở."
        } catch (e: Exception) { "Không mở được ứng dụng $appName: ${e.message}" }
    }

    @Tool(description = "List installed user apps or filter them by a keyword. Use when the requested app name is unclear.")
    fun listApps(@ToolParam(description = "Optional keyword to filter app names; use all for no filter") filter: String): String = onMain {
        try {
            val pm = context.packageManager
            val q = TextNormalizer.fold(filter)
            val names = pm.getInstalledApplications(0)
                .filter { (it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 }
                .map { pm.getApplicationLabel(it).toString() }
                .filter { q.isBlank() || q == "all" || TextNormalizer.fold(it).contains(q) }
                .distinct().take(60)
            if (names.isEmpty()) "Không tìm thấy ứng dụng phù hợp." else "Ứng dụng đã cài: ${names.joinToString(", ")}"
        } catch (e: Exception) { "Không đọc được danh sách ứng dụng: ${e.message}" }
    }

    @Tool(description = "Read visible text and labels from the currently active Android app screen. Call this before choosing what to tap.")
    fun readScreen(): String = onMain { AssistantAccessibilityService.instance?.readScreen()
        ?: "Chưa bật quyền Trợ năng nên tôi không đọc được giao diện ứng dụng khác." }

    @Tool(description = "Tap a visible button, field, tab, menu item, or link by its text or accessibility label.")
    fun tapElement(@ToolParam(description = "Visible text or accessibility label of the target element") label: String): String {
        val service = onMain { AssistantAccessibilityService.instance } ?: return "Chưa bật quyền Trợ năng."
        return if (onMain { service.clickText(label) }) "Đã gửi thao tác bấm vào '$label'. Hãy đọc màn hình để kiểm tra thay đổi."
        else "Không tìm thấy thành phần '$label' để bấm. Hãy đọc lại màn hình và chọn nhãn chính xác hơn."
    }

    @Tool(description = "Tap the center coordinates of a clickable element when it has no readable text. Read screen bounds first. Coordinates are physical screen pixels.")
    fun tapCoordinates(
        @ToolParam(description = "Horizontal screen pixel coordinate") x: Int,
        @ToolParam(description = "Vertical screen pixel coordinate") y: Int
    ): String {
        val service = onMain { AssistantAccessibilityService.instance } ?: return "Chưa bật quyền Trợ năng."
        return if (onMain { service.tap(x.toFloat(), y.toFloat()) }) "Đã gửi thao tác chạm tại $x,$y. Hãy đọc màn hình để xác nhận."
        else "Không thực hiện được thao tác chạm tại tọa độ đó."
    }

    @Tool(description = "Long-press a visible UI element by its text or accessibility label.")
    fun longPressElement(@ToolParam(description = "Visible text or label of the element") label: String): String {
        val service = onMain { AssistantAccessibilityService.instance } ?: return "Chưa bật quyền Trợ năng."
        return if (onMain { service.clickText(label, true) }) "Đã gửi thao tác nhấn giữ '$label'."
        else "Không tìm thấy phần tử có thể nhấn giữ '$label'."
    }

    @Tool(description = "Enter text into the currently focused editable field in the active app. The user must focus the intended field first.")
    fun enterText(@ToolParam(description = "Exact text to enter into the focused field") text: String): String {
        val service = onMain { AssistantAccessibilityService.instance } ?: return "Chưa bật quyền Trợ năng."
        return if (onMain { service.setFocusedText(text) }) "Đã nhập nội dung vào ô đang focus. Hãy đọc màn hình để kiểm tra."
        else "Không có ô nhập đang focus hoặc ứng dụng không cho phép tự nhập."
    }

    @Tool(description = "Clear the currently focused editable field.")
    fun clearInput(): String {
        val service = onMain { AssistantAccessibilityService.instance } ?: return "Chưa bật quyền Trợ năng."
        return if (onMain { service.clearFocusedText() }) "Đã xóa nội dung ô đang focus." else "Không xóa được ô nhập hiện tại."
    }

    @Tool(description = "Scroll the active app screen. Direction must be up or down.")
    fun scrollScreen(@ToolParam(description = "up or down") direction: String): String {
        val service = onMain { AssistantAccessibilityService.instance } ?: return "Chưa bật quyền Trợ năng."
        val down = TextNormalizer.fold(direction).contains("down") || TextNormalizer.fold(direction).contains("xuong")
        onMain { service.scroll(down) }
        return "Đã gửi lệnh cuộn ${if (down) "xuống" else "lên"}. Hãy đọc màn hình để kiểm tra."
    }

    @Tool(description = "Swipe the active screen. Direction must be up, down, left, or right.")
    fun swipeScreen(@ToolParam(description = "up, down, left, or right") direction: String): String {
        val service = onMain { AssistantAccessibilityService.instance } ?: return "Chưa bật quyền Trợ năng."
        val d = TextNormalizer.fold(direction)
        val canonical = when { d.contains("left") || d.contains("trai") -> "trái"; d.contains("right") || d.contains("phai") -> "phải"; d.contains("up") || d.contains("len") -> "lên"; else -> "xuống" }
        return if (onMain { service.swipeDirection(canonical) }) "Đã gửi thao tác vuốt $canonical." else "Không thực hiện được thao tác vuốt."
    }

    @Tool(description = "Press the Android Back navigation action.")
    fun pressBack(): String { val s = onMain { AssistantAccessibilityService.instance } ?: return "Chưa bật quyền Trợ năng."; onMain { s.performBack() }; return "Đã gửi thao tác quay lại." }

    @Tool(description = "Return to the Android home screen.")
    fun pressHome(): String { val s = onMain { AssistantAccessibilityService.instance } ?: return "Chưa bật quyền Trợ năng."; onMain { s.performHome() }; return "Đã gửi thao tác về màn hình chính." }

    @Tool(description = "Search public web information for a question. Requires Internet; the query is sent to DuckDuckGo Instant Answer.")
    fun searchWeb(@ToolParam(description = "Question or search phrase") query: String): String {
        val answer = WebKnowledge.lookupNow(query)
        if (!answer.isNullOrBlank()) return answer
        return try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + java.net.URLEncoder.encode(query, "UTF-8"))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            onMain { context.startActivity(i) }
            "Không lấy được câu trả lời ngắn; đã mở trình duyệt với kết quả tìm kiếm."
        } catch (e: Exception) { "Không truy cập được kết quả web: ${e.message}" }
    }

    @Tool(description = "Calculate a mathematical expression using +, -, *, /, and parentheses.")
    fun calculate(@ToolParam(description = "Arithmetic expression, for example (200*600)/1000") expression: String): String {
        val value = ExpressionCalculator.evaluate(expression) ?: return "Biểu thức không hợp lệ hoặc chia cho 0."
        return "Kết quả phép tính là $value."
    }

    @Tool(description = "Create an alarm using the Android Clock app. Android will show a confirmation screen; do not claim it is saved until the user confirms.")
    fun setAlarm(@ToolParam(description = "Time in 24-hour HH:mm format, for example 06:30") time: String): String {
        val m = Regex("^(\\d{1,2})[:h ](\\d{1,2})$").find(time.trim()) ?: return "Hãy cung cấp giờ theo dạng HH:mm, ví dụ 06:30."
        val h = m.groupValues[1].toIntOrNull() ?: return "Giờ không hợp lệ."
        val min = m.groupValues[2].toIntOrNull() ?: return "Phút không hợp lệ."
        if (h !in 0..23 || min !in 0..59) return "Thời gian không hợp lệ."
        return try {
            val i = Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h).putExtra(AlarmClock.EXTRA_MINUTES, min)
                .putExtra(AlarmClock.EXTRA_MESSAGE, "Báo thức từ Nam – Trinh").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            onMain { context.startActivity(i) }; "Đã mở màn hình Đồng hồ để xác nhận báo thức $time."
        } catch (e: Exception) { "Không mở được ứng dụng Đồng hồ: ${e.message}" }
    }

    @Tool(description = "Open the Android phone dialer with a number filled in. The user must tap Call to place the call.")
    fun dialPhone(@ToolParam(description = "Phone number to dial") number: String): String {
        val safe = number.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (safe.length < 3) return "Số điện thoại chưa hợp lệ."
        return try { onMain { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$safe")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }; "Đã mở trình gọi với số $safe; người dùng phải tự xác nhận cuộc gọi." }
        catch (e: Exception) { "Không mở được trình gọi: ${e.message}" }
    }

    @Tool(description = "Open an SMS draft addressed to a phone number with the message filled in. Never sends the SMS automatically.")
    fun draftSms(
        @ToolParam(description = "Recipient phone number") phoneNumber: String,
        @ToolParam(description = "Message body") message: String
    ): String {
        val safe = phoneNumber.filter { it.isDigit() || it == '+' }
        if (safe.length < 3 || message.isBlank()) return "Thiếu số điện thoại hoặc nội dung tin nhắn."
        return try { onMain { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$safe")).putExtra("sms_body", message).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }; "Đã mở bản nháp SMS; người dùng phải kiểm tra và tự bấm gửi." }
        catch (e: Exception) { "Không mở được ứng dụng SMS: ${e.message}" }
    }

    @Tool(description = "Open a safe Android settings page: wifi, bluetooth, sound, or accessibility.")
    fun openSettings(@ToolParam(description = "One of: wifi, bluetooth, sound, accessibility") page: String): String {
        val action = when (TextNormalizer.fold(page)) {
            "wifi", "wi-fi", "network" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "sound", "audio" -> Settings.ACTION_SOUND_SETTINGS
            "accessibility", "tro nang" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            else -> return "Trang cài đặt chưa được hỗ trợ. Hãy chọn wifi, bluetooth, sound hoặc accessibility."
        }
        return try { onMain { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }; "Đã mở trang cài đặt $page." }
        catch (e: Exception) { "Không mở được cài đặt $page: ${e.message}" }
    }

    private fun <T> onMain(block: () -> T): T {
        if (Looper.myLooper() == Looper.getMainLooper()) return block()
        val latch = CountDownLatch(1)
        var result: Any? = null
        var failure: Throwable? = null
        Handler(Looper.getMainLooper()).post {
            try { result = block() } catch (t: Throwable) { failure = t } finally { latch.countDown() }
        }
        if (!latch.await(20, TimeUnit.SECONDS)) throw IllegalStateException("Main thread action timed out")
        failure?.let { throw it }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

}
