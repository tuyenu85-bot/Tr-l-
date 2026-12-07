package vn.namtrinh.assistant.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.PowerManager;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.widget.Toast;


import vn.namtrinh.assistant.MainActivity;
import vn.namtrinh.assistant.R;
import vn.namtrinh.assistant.core.AssistantPrefs;
import vn.namtrinh.assistant.core.CommandEngine;
import vn.namtrinh.assistant.ai.OnDeviceAi;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Set;

public class AssistantService extends Service implements TextToSpeech.OnInitListener {
    private static final String CHANNEL="namtrinh_running";
    private static final int NOTIFICATION_ID=41;
    private static AssistantService current;
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private boolean ttsReady=false, active=false, listening=false, restarting=false, paused=false;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private Runnable idleStop;
    private String pendingSpeech;
    private PowerManager.WakeLock cpuLock;

    public static void start(Context c) {
        Intent i=new Intent(c,AssistantService.class);
        if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i); else c.startService(i);
    }
    public static void stop(Context c) { c.stopService(new Intent(c,AssistantService.class)); }
    public static boolean isRunning(){return current!=null;}

    @Override public void onCreate(){super.onCreate();current=this;createChannel();startForeground(NOTIFICATION_ID,notification());
        try { PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE); cpuLock=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"NamTrinh:VoiceStandby"); cpuLock.setReferenceCounted(false); cpuLock.acquire(); } catch(Exception ignored) {}
        tts=new TextToSpeech(this,this);
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(!SpeechRecognizer.isRecognitionAvailable(this)){say("Thiết bị chưa có dịch vụ nhận dạng giọng nói. Hãy cài hoặc bật dịch vụ nhận dạng giọng nói của Google.");stopSelf();return START_NOT_STICKY;}
        if(recognizer==null){
            if(Build.VERSION.SDK_INT>=31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);
            else recognizer=SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(listener);
        }
        startListening();return START_STICKY;
    }
    private void createChannel(){if(Build.VERSION.SDK_INT>=26){NotificationChannel c=new NotificationChannel(CHANNEL,"Nam – Trinh đang hoạt động",NotificationManager.IMPORTANCE_LOW);c.setDescription("Thông báo khi trợ lý đang chờ câu gọi");getSystemService(NotificationManager.class).createNotificationChannel(c);}}
    private Notification notification(){Intent open=new Intent(this,MainActivity.class);PendingIntent pi=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);return b.setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("Nam – Trinh đang chờ").setContentText("Nói Ê Nam hoặc Ê Trinh để bắt đầu").setContentIntent(pi).setOngoing(true).build();}
    private void startListening(){if(recognizer==null||listening||paused)return;try{Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"vi-VN");i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,"vi-VN");i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,false);i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true);i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3);recognizer.startListening(i);listening=true;}catch(Exception e){listening=false;scheduleRestart(1800);}}
    private final RecognitionListener listener=new RecognitionListener(){
        @Override public void onReadyForSpeech(android.os.Bundle p){}
        @Override public void onBeginningOfSpeech(){}
        @Override public void onRmsChanged(float r){}
        @Override public void onBufferReceived(byte[] b){}
        @Override public void onEndOfSpeech(){listening=false;}
        @Override public void onError(int e){listening=false;scheduleRestart(e==SpeechRecognizer.ERROR_RECOGNIZER_BUSY?1500:900);}
        @Override public void onResults(android.os.Bundle b){listening=false;ArrayList<String> r=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(r!=null&&!r.isEmpty())process(r.get(0));else scheduleRestart(700);}
        @Override public void onPartialResults(android.os.Bundle b){}
        @Override public void onEvent(int t,android.os.Bundle p){}
    };
    private void process(String text){
        String s=text.toLowerCase(new Locale("vi","VN"));
        String male=AssistantPrefs.maleName(this),female=AssistantPrefs.femaleName(this);
        boolean wakeMale=isWakePhrase(s,male),wakeFemale=isWakePhrase(s,female);
        if(!active){
            if(!wakeMale&&!wakeFemale)return;
            active=true;AssistantPrefs.active(this,wakeMale?"male":"female");vibrate();wakeDisplay();
            String name=wakeMale?male:female;say("Tôi nghe đây. Bạn cần tôi làm gì?");resetIdle();
            String cleaned=text.replaceAll("(?i)ê\\s*"+java.util.regex.Pattern.quote(name),"").replaceFirst("(?i)^"+java.util.regex.Pattern.quote(name)+"(?:\\s+ơi)?[, ]*","").trim();
            if(!cleaned.isEmpty()) runCommand(cleaned);
            return;
        }
        if(wakeMale&&!wakeFemale)AssistantPrefs.active(this,"male");else if(wakeFemale&&!wakeMale)AssistantPrefs.active(this,"female");
        resetIdle();
        String cleaned=text.replaceAll("(?i)ê\\s*"+java.util.regex.Pattern.quote(male)+"[, ]*", "").replaceAll("(?i)ê\\s*"+java.util.regex.Pattern.quote(female)+"[, ]*", "").replaceFirst("(?i)^"+java.util.regex.Pattern.quote(male)+"(?:\\s+ơi)?[, ]*", "").replaceFirst("(?i)^"+java.util.regex.Pattern.quote(female)+"(?:\\s+ơi)?[, ]*", "").trim();
        runCommand(cleaned.isEmpty()?text:cleaned);
    }
    private boolean isWakePhrase(String spoken,String name){String n=name.toLowerCase(new Locale("vi","VN"));return spoken.contains("ê "+n)||spoken.startsWith(n+" ơi")||spoken.equals(n)||spoken.startsWith(n+", ")||spoken.startsWith(n+" ");}
    private void runCommand(String text){
        String normalized=text==null?"":text.toLowerCase(new Locale("vi","VN"));
        if(normalized.contains("kết thúc")||normalized.contains("thôi nha")||normalized.contains("tạm biệt")||normalized.contains("dừng trợ lý")||normalized.contains("tắt trợ lý")||normalized.contains("tắt nghe")||normalized.contains("tạm dừng trợ lý")||normalized.contains("tạm dừng nghe")||normalized.contains("tiếp tục nghe")||normalized.contains("bật nghe lại")){
            CommandEngine.handle(this,text,reply->{say(reply);resetIdle();});return;
        }
        if(OnDeviceAi.INSTANCE.isReady() && OnDeviceAi.INSTANCE.ask(text,reply->{say(reply);resetIdle();})) return;
        CommandEngine.handle(this,text,reply->{say(reply);resetIdle();});
    }
    private void resetIdle(){if(idleStop!=null)handler.removeCallbacks(idleStop);int seconds=AssistantPrefs.idleSeconds(this);idleStop=()->{active=false;say("Tôi quay lại chế độ chờ nhé.");};handler.postDelayed(idleStop,seconds*1000L);}
    private void scheduleRestart(long delay){if(restarting||paused)return;restarting=true;handler.postDelayed(()->{restarting=false;if(current!=null&&!paused)startListening();},delay);}
    private void wakeDisplay(){try{PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);PowerManager.WakeLock wl=pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK|PowerManager.ACQUIRE_CAUSES_WAKEUP|PowerManager.ON_AFTER_RELEASE,"NamTrinh:WakeScreen");wl.acquire(5000);}catch(Exception ignored){}}
    public static void pause(boolean value){if(current==null)return;current.paused=value;if(value){if(current.recognizer!=null){try{current.recognizer.cancel();}catch(Exception ignored){}current.listening=false;}}else current.startListening();}
    public static void endCurrent(){if(current!=null)current.endConversation();}

    private void vibrate(){try{Vibrator v=(Vibrator)getSystemService(VIBRATOR_SERVICE);if(v!=null){if(Build.VERSION.SDK_INT>=26)v.vibrate(VibrationEffect.createOneShot(120,VibrationEffect.DEFAULT_AMPLITUDE));else v.vibrate(120);}}catch(Exception ignored){}}
    public static void speak(Context context,String text){ if(current!=null) current.say(text); }
    public void endConversation(){active=false;if(idleStop!=null)handler.removeCallbacks(idleStop);}
    public void say(String text){
        if(!ttsReady){pendingSpeech=text;return;}
        if(recognizer!=null){try{recognizer.cancel();}catch(Exception ignored){}listening=false;}
        String persona=AssistantPrefs.active(this);float pitch="female".equals(persona)?1.18f:0.88f;tts.setPitch(pitch);tts.setSpeechRate(0.96f);
        String id="nt_"+System.currentTimeMillis();tts.speak(text,TextToSpeech.QUEUE_FLUSH,null,id);
    }
    @Override public void onInit(int status){if(status==TextToSpeech.SUCCESS){int result=tts.setLanguage(new Locale("vi","VN"));ttsReady=result!=TextToSpeech.LANG_MISSING_DATA&&result!=TextToSpeech.LANG_NOT_SUPPORTED;tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){@Override public void onStart(String id){}@Override public void onDone(String id){handler.post(()->scheduleRestart(350));}@Override public void onError(String id){handler.post(()->scheduleRestart(700));}});if(ttsReady&&pendingSpeech!=null){String p=pendingSpeech;pendingSpeech=null;say(p);}}}
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public void onDestroy(){current=null;handler.removeCallbacksAndMessages(null);if(recognizer!=null){try{recognizer.cancel();recognizer.destroy();}catch(Exception ignored){}}if(tts!=null){tts.stop();tts.shutdown();}try{if(cpuLock!=null&&cpuLock.isHeld())cpuLock.release();}catch(Exception ignored){}super.onDestroy();}
}
