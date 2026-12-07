package vn.namtrinh.assistant.agent;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import vn.namtrinh.assistant.service.AssistantAccessibilityService;
import vn.namtrinh.assistant.util.TextNormalizer;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Executes an explicit plan through Android intents and the user's enabled Accessibility service. */
public final class AgentExecutor {
    public interface Callback { void complete(String result); }
    private AgentExecutor(){}

    public static void execute(Context context,AgentPlan plan,Callback callback){
        if(plan==null||plan.isEmpty()){callback.complete("Tôi chưa chuyển được yêu cầu thành các bước thao tác cụ thể.");return;}
        run(context,plan,0,new StringBuilder(),callback);
    }
    private static void run(Context c,AgentPlan p,int index,StringBuilder trace,Callback cb){
        if(index>=p.getSteps().size()){
            AssistantAccessibilityService a=AssistantAccessibilityService.instance;
            String screen=a==null?"Không có quyền đọc giao diện cuối.":a.readScreen();
            cb.complete("Mục tiêu: "+p.getGoal()+". "+trace+" Trạng thái màn hình quan sát được: "+screen);return;
        }
        AgentPlan.Step step=p.getSteps().get(index);boolean ok=true;String result="";
        try{
            switch(step.kind){
                case OPEN_APP: ok=openApp(c,step.argument);result=ok?"Đã gửi lệnh mở "+step.argument+".":"Không tìm thấy ứng dụng "+step.argument+".";break;
                case SEARCH_WEB:
                    Intent web=new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q="+URLEncoder.encode(step.argument, "UTF-8"))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);c.startActivity(web);result="Đã mở tìm kiếm web.";break;
                case READ_SCREEN:
                    AssistantAccessibilityService read=AssistantAccessibilityService.instance;ok=read!=null;result=ok?read.readScreen():"Cần bật quyền Trợ năng để đọc màn hình.";break;
                case CLICK_TEXT:
                    AssistantAccessibilityService click=AssistantAccessibilityService.instance;ok=click!=null&&click.clickText(step.argument);result=ok?"Đã bấm mục "+step.argument+".":"Không tìm thấy mục để bấm: "+step.argument;break;
                case TYPE_TEXT:
                    AssistantAccessibilityService type=AssistantAccessibilityService.instance;ok=type!=null&&type.setFocusedText(step.argument);result=ok?"Đã nhập nội dung vào ô đang focus.":"Không có ô nhập đang focus hoặc app không cho phép nhập.";break;
                case SCROLL_DOWN: case SCROLL_UP:
                    AssistantAccessibilityService scroll=AssistantAccessibilityService.instance;ok=scroll!=null;if(ok)scroll.scroll(step.kind==AgentPlan.Kind.SCROLL_DOWN);result=ok?"Đã gửi thao tác cuộn.":"Cần bật quyền Trợ năng để cuộn.";break;
                case BACK:
                    AssistantAccessibilityService back=AssistantAccessibilityService.instance;ok=back!=null;if(ok)back.performBack();result=ok?"Đã gửi thao tác quay lại.":"Cần bật quyền Trợ năng.";break;
                case HOME:
                    AssistantAccessibilityService home=AssistantAccessibilityService.instance;ok=home!=null;if(ok)home.performHome();result=ok?"Đã gửi thao tác về màn hình chính.":"Cần bật quyền Trợ năng.";break;
                case WAIT_AND_VERIFY:
                    new Handler(Looper.getMainLooper()).postDelayed(()->run(c,p,index+1,trace,cb),850);return;
                case SPEAK: result=step.argument;break;
                default: ok=false;result="Bước chưa được hỗ trợ.";
            }
        }catch(Exception e){ok=false;result="Lỗi khi thực hiện bước: "+e.getClass().getSimpleName();}
        trace.append("[Bước ").append(index+1).append(": ").append(result).append("] ");
        if(!ok){cb.complete("Đã dừng kế hoạch tại bước "+(index+1)+". "+trace);return;}
        run(c,p,index+1,trace,cb);
    }
    private static boolean openApp(Context c,String requested){
        try{android.content.pm.PackageManager pm=c.getPackageManager();String q=TextNormalizer.fold(requested);
            for(android.content.pm.ApplicationInfo ai:pm.getInstalledApplications(0)){
                String label=pm.getApplicationLabel(ai).toString();if(TextNormalizer.fold(label).equals(q)||TextNormalizer.fold(label).contains(q)){
                    Intent i=pm.getLaunchIntentForPackage(ai.packageName);if(i!=null){i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);c.startActivity(i);return true;}
                }
            }
        }catch(Exception ignored){}return false;
    }
}
