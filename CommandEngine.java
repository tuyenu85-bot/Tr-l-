package vn.namtrinh.assistant.core;

import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.text.TextUtils;

import vn.namtrinh.assistant.service.AssistantAccessibilityService;
import vn.namtrinh.assistant.agent.AgentPlan;
import vn.namtrinh.assistant.agent.AgentPlanner;
import vn.namtrinh.assistant.agent.AgentExecutor;
import vn.namtrinh.assistant.util.TextNormalizer;
import vn.namtrinh.assistant.service.AssistantService;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A deterministic local command router. It does not pretend to be a general LLM planner. */
public final class CommandEngine {
    public interface Callback { void reply(String text); }
    private CommandEngine() {}

    public static void handle(Context context, String raw, Callback cb) {
        String input = raw == null ? "" : raw.trim();
        String s = input.toLowerCase(new Locale("vi", "VN"));
        if (s.isEmpty()) return;
        // Split a spoken multi-action request into ordered steps. Each step is run only
        // after the preceding Android action has been dispatched.
        String[] sequence = input.split("(?i)\\s+(?:rồi|sau đó|tiếp theo)\\s+");
        if (sequence.length > 1) { executeSequence(context, sequence, 0, cb); return; }
        String male = AssistantPrefs.maleName(context).toLowerCase();
        String female = AssistantPrefs.femaleName(context).toLowerCase();
        if (s.matches(".*\\b(ê\\s*)?" + Pattern.quote(male) + "\\b.*")) AssistantPrefs.active(context, "male");
        else if (s.matches(".*\\b(ê\\s*)?" + Pattern.quote(female) + "\\b.*")) AssistantPrefs.active(context, "female");

        if (containsAny(s,"tạm dừng trợ lý","tạm dừng nghe","im lặng một lúc")) {AssistantService.pause(true);cb.reply("Đã tạm dừng micro. Dùng nút Tiếp tục trên bảng nổi hoặc mở ứng dụng để bật nghe lại.");return;}
        if (containsAny(s,"tiếp tục nghe","bật nghe lại","tiếp tục trợ lý")) {AssistantService.pause(false);cb.reply("Đã bật nghe lại.");return;}
        if (containsAny(s,"tắt trợ lý","tắt nghe","ngừng chờ câu gọi")) {cb.reply("Đang tắt dịch vụ trợ lý.");new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->AssistantService.stop(context),1200);return;}
        if (containsAny(s, "kết thúc", "dừng trợ lý", "thôi nha", "tạm biệt")) {
            if (context instanceof AssistantService) ((AssistantService) context).endConversation();
            else AssistantService.endCurrent();
            cb.reply("Đã kết thúc phiên trò chuyện. Tôi quay lại chế độ chờ."); return;
        }
        if (containsAny(s, "mở cài đặt trợ năng", "bật quyền trợ năng")) {
            context.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            cb.reply("Đã mở phần Trợ năng. Bạn hãy tự bật dịch vụ Nam – Trinh."); return;
        }
        if (containsAny(s,"mở cài đặt wifi","mở wifi","cài đặt mạng")) {openSettings(context,Settings.ACTION_WIFI_SETTINGS,cb,"cài đặt Wi-Fi");return;}
        if (containsAny(s,"mở bluetooth","cài đặt bluetooth")) {openSettings(context,Settings.ACTION_BLUETOOTH_SETTINGS,cb,"cài đặt Bluetooth");return;}
        if (containsAny(s,"mở cài đặt âm thanh","cài đặt âm thanh")) {openSettings(context,Settings.ACTION_SOUND_SETTINGS,cb,"cài đặt âm thanh");return;}
        if (s.startsWith("hỏi ")||s.startsWith("giải thích ")||s.startsWith("cho biết ")||s.startsWith("tra cứu ")||s.startsWith("tìm kiếm ")) {
            String q=input.replaceFirst("(?i)^(hỏi|giải thích|cho biết|tra cứu|tìm kiếm)\\s+","").trim();
            if(q.isEmpty()){cb.reply("Bạn muốn tôi tra cứu nội dung gì?");return;}
            cb.reply("Tôi đang tra cứu thông tin trên Internet.");
            WebKnowledge.ask(context,q,cb::reply);return;
        }
        if (containsAny(s,"liệt kê ứng dụng đã cài","danh sách ứng dụng","các ứng dụng trong máy")) {cb.reply(listApps(context));return;}
        AgentPlan planned = AgentPlanner.plan(input);
        if (!planned.isEmpty()) { AgentExecutor.execute(context,planned,cb::reply); return; }
        if (s.startsWith("tìm ứng dụng ") || s.startsWith("tìm app ")) {String key=input.replaceFirst("(?i)^tìm (ứng dụng|app)\\s+","");cb.reply(findApps(context,key));return;}
        if (s.startsWith("mở ") || s.startsWith("khởi động ") || s.startsWith("bật ứng dụng ")) {
            String app = input.replaceFirst("(?i)^(mở|khởi động|bật ứng dụng)\\s+", "").trim();
            if (launchApp(context, app)) cb.reply("Đã gửi yêu cầu mở " + app + ".");
            else cb.reply("Tôi chưa tìm thấy ứng dụng có tên " + app + " trong danh sách ứng dụng đã cài.");
            return;
        }
        if (s.startsWith("tìm kiếm ") || s.startsWith("tra cứu ") || s.startsWith("google ")) {
            String q = input.replaceFirst("(?i)^(tìm kiếm|tra cứu|google)\\s+", "").trim();
            try { Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + URLEncoder.encode(q, "UTF-8"))); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); context.startActivity(i); cb.reply("Đã mở tìm kiếm web cho: " + q); }
            catch (Exception e) { cb.reply("Không mở được trình duyệt tìm kiếm."); }
            return;
        }
        if (s.startsWith("gọi ")) {
            String number=input.replaceFirst("(?i)^gọi\\s+", "").replaceAll("[^0-9+*#]", "");
            if(number.length()<3){cb.reply("Bạn hãy đọc số điện thoại cần gọi. Tôi sẽ mở màn hình gọi để bạn xác nhận.");return;}
            try { Intent i=new Intent(Intent.ACTION_DIAL,Uri.parse("tel:"+number)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);context.startActivity(i);cb.reply("Đã mở trình gọi với số "+number+". Bạn kiểm tra rồi tự bấm gọi."); }
            catch(Exception e){cb.reply("Không mở được trình gọi điện.");} return;
        }
        if (s.startsWith("soạn tin nhắn ")) {
            Matcher m=Pattern.compile("(?i)^soạn tin nhắn\\s+([+0-9][0-9+ ]*)\\s+nội dung\\s+(.+)$").matcher(input);
            if(!m.find()){cb.reply("Cú pháp: soạn tin nhắn 09xxxxxxxx nội dung lời nhắn. Tôi chỉ mở bản nháp, bạn tự kiểm tra và gửi.");return;}
            String number=m.group(1).replaceAll("\\s", ""), body=m.group(2);
            try { Intent i=new Intent(Intent.ACTION_SENDTO,Uri.parse("smsto:"+number)).putExtra("sms_body",body).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);context.startActivity(i);cb.reply("Đã mở bản nháp SMS tới "+number+". Hãy kiểm tra và tự bấm gửi."); }
            catch(Exception e){cb.reply("Không mở được ứng dụng nhắn tin.");} return;
        }
        if (containsAny(s,"tăng âm lượng","to âm lượng" ) || s.equals("to lên")) { adjustVolume(context,AudioManager.ADJUST_RAISE);cb.reply("Đã yêu cầu tăng âm lượng.");return; }
        if (containsAny(s,"giảm âm lượng","nhỏ âm lượng","bé tiếng")) { adjustVolume(context,AudioManager.ADJUST_LOWER);cb.reply("Đã yêu cầu giảm âm lượng.");return; }
        if (s.startsWith("đặt báo thức") || s.startsWith("báo thức ")) {
            Matcher m = Pattern.compile("(\\d{1,2})[: giờh ]+(\\d{1,2})?").matcher(s);
            if (m.find()) {
                int h = Integer.parseInt(m.group(1)); int min = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
                try { Intent i = new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h).putExtra(AlarmClock.EXTRA_MINUTES, min).putExtra(AlarmClock.EXTRA_MESSAGE, "Báo thức từ Nam – Trinh").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); context.startActivity(i); cb.reply("Đã chuyển thông tin báo thức sang ứng dụng Đồng hồ. Hãy xác nhận lưu báo thức trên màn hình."); }
                catch (Exception e) { cb.reply("Thiết bị không mở được màn hình đặt báo thức."); }
            } else cb.reply("Bạn nói giờ báo thức theo dạng, ví dụ: đặt báo thức 6 giờ 30.");
            return;
        }
        if (s.startsWith("tính ") || s.startsWith("tính giúp ")) {
            String expr = input.replaceFirst("(?i)^tính( giúp)?\\s+", "").replace("×", "*").replace("x", "*").replace("÷", "/");
            Double result = ExpressionCalculator.evaluate(expr);
            cb.reply(result == null ? "Tôi chưa đọc được phép tính. Hãy nói rõ các số và phép cộng, trừ, nhân, chia." : "Kết quả là " + result);
            return;
        }
        AssistantAccessibilityService a = AssistantAccessibilityService.instance;
        if (a == null) { cb.reply("Muốn thao tác trong ứng dụng khác, bạn cần bật quyền Trợ năng cho Nam – Trinh trước."); return; }
        if (containsAny(s,"mở bảng thông báo","mở thông báo")){cb.reply(a.openNotifications()?"Đã mở bảng thông báo.":"Không mở được bảng thông báo.");return;}
        if (containsAny(s,"mở cài đặt nhanh","mở quick settings")){cb.reply(a.openQuickSettings()?"Đã mở cài đặt nhanh.":"Không mở được cài đặt nhanh.");return;}
        if (containsAny(s,"khóa màn hình","khóa điện thoại")){cb.reply(a.lockScreen()?"Đã gửi lệnh khóa màn hình.":"Thiết bị không hỗ trợ thao tác khóa qua Trợ năng.");return;}
        if (containsAny(s,"chụp màn hình","chụp ảnh màn hình")){cb.reply(a.takeScreenshot()?"Đã gửi lệnh chụp màn hình.":"Không chụp được màn hình.");return;}
        if (containsAny(s, "đọc màn hình", "đọc nội dung", "trên màn hình có gì")) { cb.reply(a.readScreen()); return; }
        if (containsAny(s, "cuộn xuống", "kéo xuống", "xuống dưới")) { a.scroll(true); cb.reply("Đã yêu cầu cuộn xuống."); return; }
        if (containsAny(s, "cuộn lên", "kéo lên", "lên trên")) { a.scroll(false); cb.reply("Đã yêu cầu cuộn lên."); return; }
        if (s.startsWith("nhấn giữ ")) {
            String target=input.replaceFirst("(?i)^nhấn giữ\\s+","").trim();
            cb.reply(a.clickText(target,true)?"Đã nhấn giữ mục: "+target:"Không tìm thấy mục có thể nhấn giữ: "+target);return;
        }
        if (s.startsWith("bấm ") || s.startsWith("nhấn ") || s.startsWith("chọn ") || s.startsWith("chạm vào ")) {
            String target = input.replaceFirst("(?i)^(bấm|nhấn|chọn|chạm vào)\\s+", "").trim();
            cb.reply(a.clickText(target) ? "Đã bấm mục có nội dung: " + target : "Không tìm thấy mục để bấm: " + target); return;
        }
        if (containsAny(s,"xóa nội dung ô nhập","xóa ô nhập")){cb.reply(a.clearFocusedText()?"Đã xóa nội dung ô nhập đang chọn.":"Không tìm thấy ô nhập đang chọn.");return;}
        if (containsAny(s,"sao chép nội dung ô nhập","copy nội dung")){cb.reply(a.copyFocusedText()?"Đã gửi lệnh sao chép nội dung ô đang chọn.":"Không sao chép được nội dung ô đang chọn.");return;}

        if (s.startsWith("nhập ") || s.startsWith("điền ") || s.startsWith("gõ ")) {
            String value = input.replaceFirst("(?i)^(nhập|điền|gõ)\\s+", "").trim();
            cb.reply(a.setFocusedText(value) ? "Đã nhập nội dung vào ô đang được chọn." : "Không tìm thấy ô nhập đang được chọn. Bạn hãy chạm vào ô cần nhập rồi nói lại."); return;
        }
        if (s.contains("quay lại") || s.equals("back")) { a.performBack(); cb.reply("Đã quay lại."); return; }
        if (s.contains("màn hình chính") || s.contains("về trang chủ")) { a.performHome(); cb.reply("Đã về màn hình chính."); return; }
        if (s.startsWith("chạm tọa độ ")) {
            Matcher m=Pattern.compile("(?i)chạm tọa độ\\s+(\\d+)\\s*[, ]\\s*(\\d+)").matcher(input);
            if(m.find()){boolean ok=a.tap(Float.parseFloat(m.group(1)),Float.parseFloat(m.group(2)));cb.reply(ok?"Đã gửi thao tác chạm tại tọa độ yêu cầu.":"Không thực hiện được thao tác chạm.");return;}
        }
        if (s.startsWith("vuốt ")) {String dir=containsAny(s,"trái")?"trái":containsAny(s,"phải")?"phải":containsAny(s,"lên")?"lên":"xuống";boolean ok=a.swipeDirection(dir);cb.reply(ok?"Đã gửi thao tác vuốt "+dir+".":"Không thực hiện được thao tác vuốt.");return;}
        cb.reply("Tôi đã nghe: “" + input + "”. Tôi chưa xác định được thao tác an toàn tiếp theo. Bạn có thể nói rõ tên ứng dụng, mục cần bấm hoặc nội dung cần nhập.");
    }

    private static void executeSequence(Context c, String[] steps, int index, Callback cb) {
        if (index >= steps.length) { AssistantAccessibilityService a=AssistantAccessibilityService.instance; String observed=a==null?"Không có quyền đọc giao diện để kiểm tra cuối.":a.readScreen(); cb.reply("Đã gửi đủ "+steps.length+" bước thao tác. Nội dung màn hình quan sát được sau cùng: "+observed); return; }
        String step=steps[index].trim();
        if(step.isEmpty()){executeSequence(c,steps,index+1,cb);return;}
        handleSingle(c,step,reply->{
            if(reply.toLowerCase(new Locale("vi","VN")).contains("không tìm") || reply.toLowerCase(new Locale("vi","VN")).contains("không thực hiện") || reply.toLowerCase(new Locale("vi","VN")).contains("cần bật quyền") || reply.toLowerCase(new Locale("vi","VN")).contains("không mở được")) { cb.reply("Dừng chuỗi tại bước " +(index+1)+ ": "+reply); return; }
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->executeSequence(c,steps,index+1,cb),900);
        });
    }
    private static void handleSingle(Context context,String raw,Callback cb){
        // Re-enter the router with a single action; separator is absent so no recursion loop.
        handle(context,raw,cb);
    }

    private static void openSettings(Context c,String action,Callback cb,String label){try{Intent i=new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);c.startActivity(i);cb.reply("Đã mở "+label+".");}catch(Exception e){cb.reply("Không mở được "+label+".");}}
    private static void adjustVolume(Context c,int direction){try{AudioManager a=(AudioManager)c.getSystemService(Context.AUDIO_SERVICE);a.adjustStreamVolume(AudioManager.STREAM_MUSIC,direction,AudioManager.FLAG_SHOW_UI);}catch(Exception ignored){}}
    private static String listApps(Context c){
        try{java.util.List<android.content.pm.ApplicationInfo> all=c.getPackageManager().getInstalledApplications(0);StringBuilder b=new StringBuilder("Các ứng dụng người dùng đã cài: ");int n=0;for(android.content.pm.ApplicationInfo ai:all){if((ai.flags&android.content.pm.ApplicationInfo.FLAG_SYSTEM)!=0)continue;String name=c.getPackageManager().getApplicationLabel(ai).toString();if(n++>0)b.append(", ");b.append(name);if(n>=45)break;}return n==0?"Không tìm thấy ứng dụng người dùng nào.":b.toString();}catch(Exception e){return "Không đọc được danh sách ứng dụng.";}
    }
    private static String findApps(Context c,String key){
        try{String k=TextNormalizer.fold(key);java.util.List<android.content.pm.ApplicationInfo> all=c.getPackageManager().getInstalledApplications(0);StringBuilder b=new StringBuilder("Ứng dụng khớp: ");int n=0;for(android.content.pm.ApplicationInfo ai:all){String name=c.getPackageManager().getApplicationLabel(ai).toString();if(TextNormalizer.fold(name).contains(k)){if(n++>0)b.append(", ");b.append(name);}}return n==0?"Không tìm thấy ứng dụng phù hợp với "+key+".":b.toString();}catch(Exception e){return "Không tìm được ứng dụng phù hợp.";}
    }
    private static boolean launchApp(Context c, String label) {
        try {
            android.content.pm.PackageManager pm = c.getPackageManager();
            for (android.content.pm.ApplicationInfo ai : pm.getInstalledApplications(0)) {
                String name = pm.getApplicationLabel(ai).toString();
                if (TextNormalizer.fold(name).equals(TextNormalizer.fold(label)) || TextNormalizer.fold(name).contains(TextNormalizer.fold(label))) {
                    Intent i = pm.getLaunchIntentForPackage(ai.packageName);
                    if (i != null) { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); c.startActivity(i); return true; }
                }
            }
        } catch (Exception ignored) {}
        return false;
    }
    private static boolean containsAny(String s, String... terms) { for (String t : terms) if (s.contains(t)) return true; return false; }

}
