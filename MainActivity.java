package vn.namtrinh.assistant;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import vn.namtrinh.assistant.core.AssistantPrefs;
import vn.namtrinh.assistant.core.ModelManager;
import vn.namtrinh.assistant.ai.OnDeviceAi;
import vn.namtrinh.assistant.core.CommandEngine;
import vn.namtrinh.assistant.service.AssistantService;
import vn.namtrinh.assistant.service.AssistantAccessibilityService;

public class MainActivity extends Activity {
    private static final int REQ_PERMS=70;
    private TextView status, log;
    private EditText command, maleName, femaleName, idleSeconds;
    private LinearLayout root;

    @Override public void onCreate(Bundle state){super.onCreate(state);buildUi();refreshStatus();}
    @Override protected void onResume(){super.onResume();if(status!=null)refreshStatus();}
    private void buildUi(){
        ScrollView scroll=new ScrollView(this);root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(22,24,22,32);root.setBackgroundColor(0xFFF2F6FB);scroll.addView(root);setContentView(scroll);
        TextView title=new TextView(this);title.setText("NAM – TRINH AI");title.setTextSize(25);title.setTextColor(0xFF0D47A1);title.setGravity(Gravity.CENTER);title.setTypeface(null,1);root.addView(title,lp(-1,-2));
        TextView sub=new TextView(this);sub.setText("Trợ lý giọng nói thử nghiệm • Android 10 trở lên");sub.setTextSize(13);sub.setTextColor(0xFF526477);sub.setGravity(Gravity.CENTER);root.addView(sub,lp(-1,-2));
        status=label("Trạng thái: chưa khởi động");root.addView(status,lp(-1,-2));
        Button start=button("BẬT TRỢ LÝ / CHỜ CÂU GỌI");start.setOnClickListener(v->startAssistant());root.addView(start,lp(-1,54));
        Button stop=button("TẮT TRỢ LÝ");stop.setOnClickListener(v->{AssistantService.stop(this);refreshStatus();});root.addView(stop,lp(-1,48));
        addAction("Hiện lại bảng điều khiển nổi",()->{if(AssistantAccessibilityService.instance!=null)AssistantAccessibilityService.instance.showControls();else Toast.makeText(this,"Bạn cần bật quyền Trợ năng trước.",Toast.LENGTH_SHORT).show();});
        section("1. CẤP QUYỀN CẦN THIẾT");
        addAction("Cấp quyền Micro và thông báo",this::requestPermissionsNow);
        addAction("Bật quyền Trợ năng (điều khiển ứng dụng khác)",()->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        addAction("Cho phép chạy nền / không hạn chế pin",()->{try{if(Build.VERSION.SDK_INT>=23){PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);if(!pm.isIgnoringBatteryOptimizations(getPackageName()))startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,Uri.parse("package:"+getPackageName())));else Toast.makeText(this,"Đã được miễn tối ưu pin",Toast.LENGTH_SHORT).show();}}catch(Exception e){startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));}});
        addAction("Cài đặt / tải dữ liệu giọng đọc trên điện thoại",()->{try{startActivity(new Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA));}catch(Exception e){Toast.makeText(this,"Không mở được cài đặt giọng đọc trên máy.",Toast.LENGTH_SHORT).show();}});
        section("2. TÊN GỌI VÀ GIỌNG TRỢ LÝ");
        maleName=edit("Tên trợ lý giọng nam",AssistantPrefs.maleName(this));root.addView(maleName,lp(-1,52));
        femaleName=edit("Tên trợ lý giọng nữ",AssistantPrefs.femaleName(this));root.addView(femaleName,lp(-1,52));
        Button save=button("LƯU TÊN GỌI");save.setOnClickListener(v->{AssistantPrefs.names(this,maleName.getText().toString(),femaleName.getText().toString());Toast.makeText(this,"Đã lưu tên gọi. Khởi động lại trợ lý để áp dụng.",Toast.LENGTH_LONG).show();});root.addView(save,lp(-1,48));
        idleSeconds=edit("Tự kết thúc hội thoại sau 60–120 giây",String.valueOf(AssistantPrefs.idleSeconds(this)));root.addView(idleSeconds,lp(-1,52));
        Button saveTimeout=button("LƯU THỜI GIAN TỰ KẾT THÚC");saveTimeout.setOnClickListener(v->{try{AssistantPrefs.idleSeconds(this,Integer.parseInt(idleSeconds.getText().toString().trim()));idleSeconds.setText(String.valueOf(AssistantPrefs.idleSeconds(this)));Toast.makeText(this,"Đã lưu thời gian chờ.",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(this,"Nhập số giây từ 60 đến 120.",Toast.LENGTH_SHORT).show();}});root.addView(saveTimeout,lp(-1,48));
        section("3. TRÍ TUỆ NHÂN TẠO CHẠY TRỰC TIẾP TRÊN ĐIỆN THOẠI");
        addAction("TẢI MÔ HÌNH AI OFFLINE GEMMA 4 E2B (~2,6 GB – CHỈ WIFI)",()->new AlertDialog.Builder(this).setTitle("Tải AI offline").setMessage("Mô hình khoảng 2,6 GB, cần chừa tối thiểu 4 GB dung lượng trống. Tệp được tải qua Wi-Fi và lưu trong vùng dữ liệu riêng của ứng dụng. Sau khi tải xong, bấm Nạp mô hình. Mô hình chạy trên điện thoại, không cần API AI trả phí.").setNegativeButton("Để sau",null).setPositiveButton("Tải mô hình",(d,w)->{try{String current=ModelManager.status(this);if(current.startsWith("Đang tải")){Toast.makeText(this,current,Toast.LENGTH_LONG).show();return;}long id=ModelManager.enqueue(this);Toast.makeText(this,"Đã bắt đầu tải mô hình. Theo dõi tiến trình trong thông báo tải xuống.",Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(this,"Không bắt đầu tải được: "+e.getMessage(),Toast.LENGTH_LONG).show();}}).show());
        addAction("NẠP MÔ HÌNH AI OFFLINE",()->{if(!ModelManager.exists(this)){Toast.makeText(this,ModelManager.status(this)+" Hãy tải mô hình trước.",Toast.LENGTH_LONG).show();return;}Toast.makeText(this,"Đang nạp AI offline, lần đầu có thể mất một lúc.",Toast.LENGTH_LONG).show();OnDeviceAi.INSTANCE.load(this,ModelManager.modelFile(this).getAbsolutePath(),(ok,message)->runOnUiThread(()->{Toast.makeText(this,message,Toast.LENGTH_LONG).show();refreshStatus();}));});
        addAction("GIẢI PHÓNG BỘ NHỚ AI OFFLINE",()->{OnDeviceAi.INSTANCE.release();Toast.makeText(this,"Đã yêu cầu giải phóng mô hình AI khỏi RAM.",Toast.LENGTH_SHORT).show();});
        addAction("KIỂM TRA TRẠNG THÁI MÔ HÌNH",()->Toast.makeText(this,(OnDeviceAi.INSTANCE.isReady()?"AI đang sẵn sàng. ":"")+ModelManager.status(this),Toast.LENGTH_LONG).show());
        section("4. GỬI LỆNH THỬ BẰNG CHỮ");
        command=edit("Ví dụ: mở YouTube / tìm kiếm cách tính thép / đọc màn hình","");root.addView(command,lp(-1,54));
        Button send=button("THỰC HIỆN LỆNH");send.setOnClickListener(v->{String q=command.getText().toString().trim();if(q.isEmpty())return;addLog("Bạn: "+q);if(OnDeviceAi.INSTANCE.isReady()){OnDeviceAi.INSTANCE.ask(q,answer->{addLog("Trợ lý: "+answer);AssistantService.speak(this,answer);});}else{CommandEngine.handle(this,q,answer->{addLog("Trợ lý: "+answer);AssistantService.speak(this,answer);});}});root.addView(send,lp(-1,48));
        section("NHẬT KÝ PHẢN HỒI");log=label("Các phản hồi sẽ hiển thị tại đây.");root.addView(log,lp(-1,-2));
        TextView note=label("Lưu ý vận hành: AI Gemma 4 E2B chạy trên máy sau khi tải và nạp mô hình. Nhận dạng giọng nói vẫn phụ thuộc dịch vụ SpeechRecognizer có trên điện thoại. Trợ năng không thể điều khiển mọi giao diện bảo mật/canvas/CAPTCHA; ứng dụng không vượt khóa màn hình, OTP hoặc xác nhận cuộc gọi/tin nhắn thay người dùng.");note.setTextSize(12);root.addView(note,lp(-1,-2));
    }
    private void startAssistant(){
        if(Build.VERSION.SDK_INT>=23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissionsNow();return;}
        
        try{AssistantService.start(this);Toast.makeText(this,"Đang bật trợ lý. Hãy nói Ê "+AssistantPrefs.maleName(this)+" hoặc Ê "+AssistantPrefs.femaleName(this),Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(this,"Không thể bật dịch vụ: "+e.getMessage(),Toast.LENGTH_LONG).show();}
        refreshStatus();
    }
    private void requestPermissionsNow(){
        if(Build.VERSION.SDK_INT>=23){java.util.ArrayList<String> p=new java.util.ArrayList<>();if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)p.add(Manifest.permission.RECORD_AUDIO);if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)p.add(Manifest.permission.POST_NOTIFICATIONS);if(!p.isEmpty())requestPermissions(p.toArray(new String[0]),REQ_PERMS);else Toast.makeText(this,"Đã có quyền Micro và thông báo",Toast.LENGTH_SHORT).show();}
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results){super.onRequestPermissionsResult(requestCode,permissions,results);if(requestCode==REQ_PERMS){boolean ok=true;for(int r:results)ok&=r==PackageManager.PERMISSION_GRANTED;if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)startAssistant();else Toast.makeText(this,"Bạn cần cấp quyền Micro để dùng trợ lý giọng nói.",Toast.LENGTH_LONG).show();}}
    private void refreshStatus(){if(status==null)return;boolean a=AssistantAccessibilityService.instance!=null;boolean r=AssistantService.isRunning();status.setText("Trạng thái: "+(r?"đang chạy / chờ câu gọi":"đang tắt")+"\nTrợ năng: "+(a?"đã bật":"chưa bật")+"\nAI offline: "+(OnDeviceAi.INSTANCE.isReady()?"đã nạp":"chưa nạp")+"\nCâu gọi: Ê "+AssistantPrefs.maleName(this)+" / Ê "+AssistantPrefs.femaleName(this));}
    private void section(String s){TextView t=label(s);t.setTextColor(0xFF0D47A1);t.setTypeface(null,1);t.setPadding(0,22,0,8);root.addView(t,lp(-1,-2));}
    private void addAction(String text,Runnable r){Button b=button(text);b.setOnClickListener(v->r.run());root.addView(b,lp(-1,48));}
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setTextSize(13);b.setAllCaps(false);b.setTextColor(0xFFFFFFFF);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF1565C0));return b;}
    private TextView label(String s){TextView t=new TextView(this);t.setText(s);t.setTextColor(0xFF1B2D40);t.setTextSize(14);t.setPadding(4,12,4,12);return t;}
    private EditText edit(String hint,String value){EditText e=new EditText(this);e.setSingleLine(true);e.setText(value);e.setHint(hint);e.setTextSize(14);e.setPadding(12,4,12,4);e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF90A4AE));return e;}
    private LinearLayout.LayoutParams lp(int w,int h){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h);p.bottomMargin=10;return p;}
    private void addLog(String s){if(log==null)return;String old=log.getText().toString();log.setText((old.equals("Các phản hồi sẽ hiển thị tại đây.")?"":old+"\n")+s);}
}
