package vn.namtrinh.assistant.core;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Free public instant-answer lookup. If no concise answer exists, falls back to a browser search. */
public final class WebKnowledge {
    public interface Callback { void result(String answer); }
    private static final ExecutorService IO=Executors.newSingleThreadExecutor();
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private WebKnowledge(){}

    public static void ask(Context context,String question,Callback callback){
        IO.execute(()->{
            String answer=lookupNow(question);
            if(answer==null||answer.trim().isEmpty()){
                try{Intent i=new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q="+URLEncoder.encode(question,"UTF-8"))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);context.startActivity(i);answer="Tôi chưa lấy được câu trả lời ngắn từ nguồn tra cứu. Tôi đã mở kết quả tìm kiếm để bạn xem thêm.";}
                catch(Exception e){answer="Hiện không kết nối được nguồn tra cứu và cũng không mở được trình duyệt.";}
            }
            final String result=answer;MAIN.post(()->callback.result(result));
        });
    }
    public static String lookupNow(String q){
        HttpURLConnection c=null;
        try{
            String url="https://api.duckduckgo.com/?q="+URLEncoder.encode(q,"UTF-8")+"&format=json&no_html=1&skip_disambig=1";
            c=(HttpURLConnection)new URL(url).openConnection();c.setRequestMethod("GET");c.setConnectTimeout(8000);c.setReadTimeout(10000);c.setRequestProperty("User-Agent","NamTrinhAssistant/1.0 (Android)");
            if(c.getResponseCode()!=200)return null;
            InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>1_000_000)break;}in.close();
            JSONObject root=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
            String answer=clean(root.optString("Answer",""));if(!answer.isEmpty())return answer;
            answer=clean(root.optString("AbstractText",""));if(!answer.isEmpty())return trim(answer,900);
            JSONArray topics=root.optJSONArray("RelatedTopics");if(topics!=null){for(int i=0;i<topics.length();i++){JSONObject item=topics.optJSONObject(i);if(item==null)continue;String text=clean(item.optString("Text",""));if(!text.isEmpty())return trim(text,900);JSONArray nested=item.optJSONArray("Topics");if(nested!=null&&nested.length()>0){JSONObject child=nested.optJSONObject(0);if(child!=null){text=clean(child.optString("Text",""));if(!text.isEmpty())return trim(text,900);}}}}
        }catch(Exception ignored){}finally{if(c!=null)c.disconnect();}
        return null;
    }
    private static String clean(String s){return s==null?"":s.replaceAll("<[^>]+>"," ").replaceAll("\\s+"," ").trim();}
    private static String trim(String s,int max){return s.length()<=max?s:s.substring(0,max)+"…";}
}
