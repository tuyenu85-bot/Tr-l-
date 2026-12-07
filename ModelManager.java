package vn.namtrinh.assistant.core;

import android.app.DownloadManager;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;

import java.io.File;

/** Downloads the optional on-device Gemma 4 E2B model over Wi-Fi into app-private storage. */
public final class ModelManager {
    public static final String MODEL_FILE="gemma-4-E2B-it.litertlm";
    private static final String PREFS="model_download";
    private static final String KEY_ID="download_id";
    private static final String MODEL_URL="https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm";
    private ModelManager(){}

    public static File modelFile(Context c){File dir=c.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);return new File(dir==null?c.getFilesDir():dir,MODEL_FILE);}
    public static boolean exists(Context c){File f=modelFile(c);return f.exists()&&f.length()>2_000_000_000L;}
    public static long enqueue(Context c){
        File existing=modelFile(c);
        if(existing.exists()&&existing.length()>2_000_000_000L)throw new IllegalStateException("Mô hình đã được tải rồi.");
        if(existing.exists())existing.delete();
        DownloadManager dm=(DownloadManager)c.getSystemService(Context.DOWNLOAD_SERVICE);
        DownloadManager.Request req=new DownloadManager.Request(Uri.parse(MODEL_URL));
        req.setTitle("Nam – Trinh: AI offline Gemma 4 E2B");
        req.setDescription("Đang tải mô hình AI khoảng 2,6 GB. Chỉ tải qua Wi-Fi.");
        req.setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI);
        req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        req.setDestinationInExternalFilesDir(c,Environment.DIRECTORY_DOWNLOADS,MODEL_FILE);
        long id=dm.enqueue(req);c.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putLong(KEY_ID,id).apply();return id;
    }
    public static String status(Context c){
        long id=c.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getLong(KEY_ID,-1);if(id<0)return exists(c)?"Đã có tệp mô hình.":"Chưa tải mô hình.";
        DownloadManager dm=(DownloadManager)c.getSystemService(Context.DOWNLOAD_SERVICE);Cursor cur=null;
        try{cur=dm.query(new DownloadManager.Query().setFilterById(id));if(cur==null||!cur.moveToFirst())return "Không tìm thấy trạng thái tải xuống.";
            int st=cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            if(st==DownloadManager.STATUS_SUCCESSFUL)return exists(c)?"Tải mô hình hoàn tất.":"Tải báo hoàn tất nhưng tệp không đủ dung lượng.";
            if(st==DownloadManager.STATUS_FAILED){int reason=cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));return "Tải mô hình thất bại (mã "+reason+").";}
            long got=cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));long total=cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
            if(total>0)return "Đang tải mô hình: "+(got*100/total)+"%.";return "Đang tải mô hình AI offline qua Wi-Fi.";
        }catch(Exception e){return "Không đọc được trạng thái tải: "+e.getMessage();}finally{if(cur!=null)cur.close();}
    }
}
