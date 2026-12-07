package vn.namtrinh.assistant.agent;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Offline-first natural-language task decomposition. Unknown goals are never fabricated as completed. */
public final class AgentPlanner {
    private AgentPlanner(){}
    public static AgentPlan plan(String request){
        String raw=request==null?"":request.trim(); String s=raw.toLowerCase(new Locale("vi","VN"));
        AgentPlan p=new AgentPlan(raw);
        if(s.isEmpty()) return p;
        if(s.startsWith("mở ")||s.startsWith("khởi động ")||s.startsWith("bật ứng dụng ")){
            Matcher m=Pattern.compile("(?i)^(?:mở\\s+(?:ứng dụng\\s+)?|khởi động\\s+(?:ứng dụng\\s+)?|bật ứng dụng\\s+)(.+)$").matcher(raw);
            if(m.find()) p.add(AgentPlan.Kind.OPEN_APP,m.group(1).trim(),"Mở ứng dụng được yêu cầu");
            p.add(AgentPlan.Kind.WAIT_AND_VERIFY,"","Chờ ứng dụng mở rồi kiểm tra giao diện");
            if(s.contains("đọc")||s.contains("xem")) p.add(AgentPlan.Kind.READ_SCREEN,"","Đọc nội dung màn hình");
            return p;
        }
        if(s.startsWith("tìm kiếm ")||s.startsWith("tra cứu ")||s.startsWith("google ")){
            String q=raw.replaceFirst("(?i)^(tìm kiếm|tra cứu|google)\\s+","");
            return p.add(AgentPlan.Kind.SEARCH_WEB,q,"Tìm thông tin trên web").add(AgentPlan.Kind.WAIT_AND_VERIFY,"","Mở kết quả tìm kiếm");
        }
        if(s.contains("đọc màn hình")||s.contains("trên màn hình có gì")||s.contains("đọc nội dung")) return p.add(AgentPlan.Kind.READ_SCREEN,"","Đọc giao diện hiện tại");
        if(s.startsWith("bấm ")||s.startsWith("nhấn ")||s.startsWith("chọn ")||s.startsWith("chạm vào ")||s.startsWith("vào mục ")) return p.add(AgentPlan.Kind.CLICK_TEXT,raw.replaceFirst("(?i)^(bấm|nhấn|chọn|chạm vào|vào mục)\\s+",""),"Tìm và bấm thành phần theo nhãn").add(AgentPlan.Kind.WAIT_AND_VERIFY,"","Kiểm tra thay đổi trên màn hình");
        if(s.startsWith("nhập ")||s.startsWith("điền ")||s.startsWith("gõ ")) return p.add(AgentPlan.Kind.TYPE_TEXT,raw.replaceFirst("(?i)^(nhập|điền|gõ)\\s+",""),"Nhập nội dung vào ô đang được chọn").add(AgentPlan.Kind.WAIT_AND_VERIFY,"","Kiểm tra nội dung đã nhập");
        if(s.contains("cuộn xuống")||s.contains("kéo xuống")) return p.add(AgentPlan.Kind.SCROLL_DOWN,"","Cuộn màn hình xuống").add(AgentPlan.Kind.WAIT_AND_VERIFY,"","Kiểm tra màn hình sau cuộn");
        if(s.contains("cuộn lên")||s.contains("kéo lên")) return p.add(AgentPlan.Kind.SCROLL_UP,"","Cuộn màn hình lên").add(AgentPlan.Kind.WAIT_AND_VERIFY,"","Kiểm tra màn hình sau cuộn");
        if(s.contains("quay lại")||s.equals("back")) return p.add(AgentPlan.Kind.BACK,"","Quay lại màn hình trước");
        if(s.contains("màn hình chính")||s.contains("về trang chủ")) return p.add(AgentPlan.Kind.HOME,"","Về màn hình chính");
        return p;
    }
}
