package vn.namtrinh.assistant.service;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.graphics.PixelFormat;
import android.graphics.Path;
import android.accessibilityservice.GestureDescription;
import android.view.MotionEvent;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import vn.namtrinh.assistant.util.TextNormalizer;

public class AssistantAccessibilityService extends AccessibilityService {
    public static volatile AssistantAccessibilityService instance;
    private WindowManager wm;
    private View bubble;
    private boolean paused;

    @Override public void onServiceConnected() {
        super.onServiceConnected(); instance = this;
        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) { info.flags |= AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS | AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS; setServiceInfo(info); }
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        showBubble();
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {}
    @Override public void onInterrupt() { paused = true; }
    @Override public void onDestroy() { removeBubble(); if (instance == this) instance = null; super.onDestroy(); }

    public boolean clickText(String query) { return clickText(query,false); }
    public boolean clickText(String query,boolean longClick) {
        if(paused || query==null || query.trim().isEmpty()) return false;
        AccessibilityNodeInfo root = getRootInActiveWindow(); if (root == null) return false;
        AccessibilityNodeInfo node = find(root, TextNormalizer.fold(query));
        if (node == null) { root.recycle(); return false; }
        boolean ok = clickNode(node,longClick); node.recycle(); root.recycle(); return ok;
    }
    private AccessibilityNodeInfo find(AccessibilityNodeInfo n, String q) {
        CharSequence t=n.getText(), d=n.getContentDescription(); String id=n.getViewIdResourceName();
        if ((t != null && TextNormalizer.fold(t.toString()).contains(q)) || (d != null && TextNormalizer.fold(d.toString()).contains(q)) || (id != null && TextNormalizer.fold(id).contains(q))) return AccessibilityNodeInfo.obtain(n);
        for (int i=0;i<n.getChildCount();i++) { AccessibilityNodeInfo c=n.getChild(i); if(c==null) continue; AccessibilityNodeInfo r=find(c,q); c.recycle(); if(r!=null) return r; }
        return null;
    }
    private boolean clickNode(AccessibilityNodeInfo node,boolean longClick) {
        AccessibilityNodeInfo cur=AccessibilityNodeInfo.obtain(node);
        while(cur!=null) {
            if(cur.isEnabled() && (longClick?cur.isLongClickable():cur.isClickable())) { boolean ok=cur.performAction(longClick?AccessibilityNodeInfo.ACTION_LONG_CLICK:AccessibilityNodeInfo.ACTION_CLICK); cur.recycle(); return ok; }
            AccessibilityNodeInfo parent=cur.getParent(); cur.recycle(); cur=parent;
        }
        return false;
    }
    public boolean setFocusedText(String value) {
        if(paused) return false;
        AccessibilityNodeInfo root=getRootInActiveWindow(); if(root==null) return false;
        AccessibilityNodeInfo focus=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        boolean ok=false;
        if(focus!=null && focus.isEditable()) {
            android.os.Bundle args=new android.os.Bundle(); args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value);
            ok=focus.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args); focus.recycle();
        }
        root.recycle(); return ok;
    }
    public boolean clearFocusedText(){return setFocusedText("");}
    public boolean copyFocusedText(){if(paused)return false;AccessibilityNodeInfo root=getRootInActiveWindow();if(root==null)return false;AccessibilityNodeInfo f=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);boolean ok=f!=null&&f.performAction(AccessibilityNodeInfo.ACTION_COPY);if(f!=null)f.recycle();root.recycle();return ok;}
    public String readScreen() {
        AccessibilityNodeInfo root=getRootInActiveWindow(); if(root==null) return "Tôi chưa đọc được nội dung cửa sổ hiện tại. Có thể ứng dụng đang dùng giao diện bảo vệ.";
        List<String> parts=new ArrayList<>(); collect(root,parts); root.recycle();
        if(parts.isEmpty()) return "Màn hình hiện tại không cung cấp văn bản để đọc.";
        StringBuilder b=new StringBuilder("Nội dung nhìn thấy: "); int count=0;
        for(String p:parts) { if(count++>0)b.append("; "); b.append(p); if(b.length()>1100)break; }
        return b.toString();
    }
    private void collect(AccessibilityNodeInfo n,List<String> out) {
        CharSequence t=n.getText(), d=n.getContentDescription();
        String s=t!=null?t.toString().trim():""; if(s.isEmpty()&&d!=null)s=d.toString().trim();
        String viewId=n.getViewIdResourceName(); if(s.isEmpty()&&viewId!=null&&(n.isClickable()||n.isEditable()))s=viewId;
        if(!s.isEmpty() && !out.contains(s)) {
            String detail=s;
            if(n.isClickable()||n.isEditable()){
                android.graphics.Rect r=new android.graphics.Rect();n.getBoundsInScreen(r);
                detail += n.isEditable()?" [ô nhập]":" [có thể bấm]";
                detail += " [tọa độ tâm "+r.centerX()+","+r.centerY()+"]";
            }
            out.add(detail);
        }
        for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null){collect(c,out);c.recycle();}}
    }
    public void scroll(boolean down) {
        if(paused) return;
        AccessibilityNodeInfo root=getRootInActiveWindow(); if(root==null)return;
        AccessibilityNodeInfo target=findScrollable(root);
        if(target!=null){target.performAction(down?AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);target.recycle();}
        root.recycle();
    }
    private AccessibilityNodeInfo findScrollable(AccessibilityNodeInfo n) {
        if(n.isScrollable()) return AccessibilityNodeInfo.obtain(n);
        for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null){AccessibilityNodeInfo r=findScrollable(c);c.recycle();if(r!=null)return r;}}
        return null;
    }
    public void performBack(){performGlobalAction(GLOBAL_ACTION_BACK);}
    public void performHome(){performGlobalAction(GLOBAL_ACTION_HOME);}
    public boolean openNotifications(){return performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);}
    public boolean openQuickSettings(){return performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS);}
    public boolean lockScreen(){return Build.VERSION.SDK_INT>=28&&performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);}
    public boolean takeScreenshot(){return Build.VERSION.SDK_INT>=28&&performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT);}
    public boolean tap(float x,float y){
        if(paused)return false; Path path=new Path();path.moveTo(x,y);
        GestureDescription g=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,90)).build();
        return dispatchGesture(g,null,null);
    }
    public boolean swipe(boolean down){return swipeDirection(down?"xuống":"lên");}
    public boolean swipeDirection(String direction){
        if(paused)return false; android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        float x1=dm.widthPixels*0.5f,x2=x1,y1=dm.heightPixels*0.78f,y2=dm.heightPixels*0.28f;
        if("lên".equals(direction)){y1=dm.heightPixels*0.28f;y2=dm.heightPixels*0.78f;}
        if("trái".equals(direction)){x1=dm.widthPixels*0.82f;x2=dm.widthPixels*0.18f;y1=y2=dm.heightPixels*0.5f;}
        if("phải".equals(direction)){x1=dm.widthPixels*0.18f;x2=dm.widthPixels*0.82f;y1=y2=dm.heightPixels*0.5f;}
        Path path=new Path();path.moveTo(x1,y1);path.lineTo(x2,y2);
        GestureDescription g=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,420)).build();
        return dispatchGesture(g,null,null);
    }

    public void showControls(){showBubble();}
    private void showBubble() {
        if(wm==null || bubble!=null) return;
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(14,10,14,10); box.setBackgroundColor(0xEE123B63);
        TextView title=new TextView(this); title.setText("Nam – Trinh"); title.setTextColor(0xFFFFFFFF); title.setTextSize(13); box.addView(title);
        Button toggle=new Button(this); toggle.setText("Tạm dừng thao tác"); toggle.setMinHeight(42); box.addView(toggle);
        Button end=new Button(this); end.setText("Kết thúc hội thoại"); end.setMinHeight(42); box.addView(end);
        Button close=new Button(this); close.setText("Ẩn bảng nổi"); close.setMinHeight(42); box.addView(close);
        end.setOnClickListener(v->AssistantService.endCurrent());
        toggle.setOnClickListener(v->{paused=!paused;AssistantService.pause(paused);toggle.setText(paused?"Tiếp tục trợ lý":"Tạm dừng trợ lý");});
        close.setOnClickListener(v->removeBubble());
        box.setAlpha(0.82f);
        final android.os.Handler fadeHandler=new android.os.Handler(android.os.Looper.getMainLooper());
        Runnable fade=()->{if(bubble==box)box.animate().alpha(0.48f).setDuration(450).start();};
        fadeHandler.postDelayed(fade,7000);
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        lp.gravity=Gravity.RIGHT|Gravity.CENTER_VERTICAL; lp.x=12; lp.y=0;
        title.setOnTouchListener(new View.OnTouchListener(){float sx,sy;int ox,oy;long downAt;
            @Override public boolean onTouch(View v,MotionEvent e){
                if(e.getAction()==MotionEvent.ACTION_DOWN){fadeHandler.removeCallbacks(fade);box.animate().alpha(1f).setDuration(120).start();sx=e.getRawX();sy=e.getRawY();ox=lp.x;oy=lp.y;downAt=System.currentTimeMillis();return true;}
                if(e.getAction()==MotionEvent.ACTION_MOVE){lp.x=ox+(int)(sx-e.getRawX());lp.y=oy+(int)(e.getRawY()-sy);try{wm.updateViewLayout(box,lp);}catch(Exception ignored){}return true;}
                if(e.getAction()==MotionEvent.ACTION_UP){fadeHandler.postDelayed(fade,7000);return true;}return true;
            }});
        try { wm.addView(box,lp); bubble=box; } catch(Exception ignored) {}
    }
    private void removeBubble(){if(wm!=null&&bubble!=null){try{wm.removeView(bubble);}catch(Exception ignored){} bubble=null;}}
}
