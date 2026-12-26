package local.launchskip;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.KeyguardManager;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class SkipService extends AccessibilityService implements SharedPreferences.OnSharedPreferenceChangeListener {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private String foreground="", lastOpen="", lastPackage="", lastAction="";
    private boolean startHint, restricted, demoInside, demoOpening;
    private int window=-1;
    private long openTime=-1, lastOpenTime, lastTap, pause;
    private final ScanPacer pacer=new ScanPacer();
    private long posted=ScanPacer.NONE;
    private final Runnable scanLater=new Runnable(){@Override public void run(){
        posted=ScanPacer.NONE;
        try{
            int tasks=pacer.take(now());
            if(tasks!=0)scan(tasks);
            schedule();
        }catch(RuntimeException ignored){reset();}
    }};
    private static String text(CharSequence c){return c==null?"":c.toString();}
    private static long now(){return SystemClock.uptimeMillis();}
    @Override protected void onServiceConnected(){
        Config.prefs(this).registerOnSharedPreferenceChangeListener(this);
        Config.refresh(this);
        filter();
    }
    private void filter(){
        reset();
        AccessibilityServiceInfo meta=getServiceInfo();
        if(meta==null)return;
        ArrayList<String> accepted=new ArrayList<>();
        accepted.add(Config.SELF);
        for(String p:Config.apps().keySet())
            if(Config.enabled(this,p) || Config.inside(this,p))accepted.add(p);
        String[] packages=accepted.toArray(new String[0]);
        if(Arrays.equals(packages,meta.packageNames))return;
        meta.packageNames=packages;
        setServiceInfo(meta);
    }
    @Override public void onSharedPreferenceChanged(SharedPreferences pref,String key){
        if(!"number".equals(key) && !"insideCount".equals(key))filter();
    }
    @Override public void onDestroy(){
        Config.prefs(this).unregisterOnSharedPreferenceChangeListener(this);
        reset(); super.onDestroy();
    }
    @Override public void onInterrupt(){reset();}
    private void cancelChecks(){
        if(posted!=ScanPacer.NONE)handler.removeCallbacks(scanLater);
        posted=ScanPacer.NONE;
        pacer.clear();
    }
    private void schedule(){
        long due=Math.max(pacer.next(),pause);
        // During the existing click cooldown even a different action is blocked.
        if(!demoInside && !demoOpening && foreground.equals(lastPackage))
            due=Math.max(due,lastTap+3000);
        if(due==posted)return;
        if(posted!=ScanPacer.NONE)handler.removeCallbacks(scanLater);
        posted=due;
        if(due!=ScanPacer.NONE)handler.postAtTime(scanLater,due);
    }
    private void reset(){
        cancelChecks();
        foreground="";window=-1; openTime=-1;pause=0;
        startHint=restricted=demoOpening=demoInside=false;
    }
    private boolean opening(){
        return openTime>=0 && Rules.within(now()-openTime) && (demoOpening || Config.enabled(this,foreground));
    }
    private boolean inside(){
        return demoInside ? Config.master(this) : Config.inside(this,foreground);
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent e){
        try{event(e);}catch(RuntimeException ignored){reset();}
    }
    private void event(AccessibilityEvent e){
        String p=text(e.getPackageName());
        if(!Config.enabled(this,p) && !Config.inside(this,p)){reset();return;}
        int type=e.getEventType();
        if(e.isPassword()){reset();return;}
        boolean demo=Config.SELF.equals(p);
        if(type==AccessibilityEvent.TYPE_VIEW_CLICKED){
            if(p.equals(foreground)){
                openTime=-1; pause=Math.max(pause,now()+450); cancelChecks();
            }
            return;
        }
        if(type==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED){
            String cls=text(e.getClassName());
            if(!p.equals(foreground))reset();
            boolean changed=window!=e.getWindowId();
            if(changed)cancelChecks();
            foreground=p;window=e.getWindowId();
            if(demo){
                demoOpening=DemoActivity.class.getName().equals(cls);
                demoInside=InAppDemoActivity.class.getName().equals(cls);
                if(!demoOpening && !demoInside){reset();return;}
                lastAction="";lastTap=0;
            }
            boolean activity=cls.endsWith("Activity") || cls.endsWith("ActivityV2") || cls.equals(Config.entry(p));
            if(activity || AdRule.sensitive(cls))restricted=AdRule.sensitive(cls);
            if(restricted){openTime=-1;cancelChecks();return;}
            boolean valid=demo ? demoOpening : Rules.entry(cls,Config.entry(p)) || Rules.knownLaunch(p,cls);
            if(valid && Config.enabled(this,p)){
                if(!opening() && (demoOpening || !p.equals(lastOpen) || now()-lastOpenTime>12000)){
                    openTime=e.getEventTime();
                    if(!demo){ lastOpen=p;lastOpenTime=now(); }
                }
                startHint=demoOpening || Rules.splash(cls) || (Rules.knownLaunch(p,cls) && cls.endsWith(".AdActivity"));
            }else if(changed || activity || cls.toLowerCase(Locale.ROOT).contains("dialog")){
                // A new unrecognized window must not inherit splash-only rules.
                openTime=-1;startHint=false;
            }
        }else if(type==AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED){
            if(!p.equals(foreground) || e.getWindowId()!=window)return;
        }else return;
        if(restricted)return;
        boolean open=opening(), in=inside();
        if(!open && !in){cancelChecks();return;}
        pacer.request(now(),open?openTime+Rules.LIMIT:0L,in);
        schedule();
    }
    private Rect screen(){
        Rect screen=new Rect();
        if(android.os.Build.VERSION.SDK_INT>=30)
            screen.set(getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds());
        else screen.set(0,0,getResources().getDisplayMetrics().widthPixels,getResources().getDisplayMetrics().heightPixels);
        return screen;
    }
    private void scan(int tasks){
        if(foreground.isEmpty() || restricted || now()<pause)return;
        boolean open=(tasks & ScanPacer.OPEN)!=0 && opening();
        boolean in=(tasks & ScanPacer.INSIDE)!=0 && inside();
        if(!open && !in)return;
        KeyguardManager kg=getSystemService(KeyguardManager.class);
        if(kg==null || kg.isKeyguardLocked()){reset();return;}
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null)return;
        try {
            if(!foreground.equals(text(root.getPackageName())) || root.getWindowId()!=window ||
               root.isPassword() || AdRule.sensitive(text(root.getClassName())))return;
            Rect screen=screen();
            if(open && opening()){
                Rect bounds=new Rect();
                root.getBoundsInScreen(bounds);
                if(bounds.width()>=screen.width()*.84 && bounds.height()>=screen.height()*.70 &&
                   (search(root,"跳过",screen,false) || search(root,"skip",screen,false)))return;
            }
            if(in && inside()){
                if(search(root,"广告",screen,true))return;
                search(root,"ad",screen,true);
            }
        }finally{root.recycle();}
    }
    private boolean eligible(AccessibilityNodeInfo n){
        return n.isVisibleToUser() && n.isEnabled() && !n.isEditable() && !n.isPassword() &&
            !n.isCheckable() && !n.isScrollable() && n.getWindowId()==window &&
            foreground.equals(text(n.getPackageName())) && !AdRule.sensitive(text(n.getClassName())) &&
            !AdRule.sensitive(text(n.getViewIdResourceName()).replaceFirst("^.*:id/",""));
    }
    private boolean safeAncestors(AccessibilityNodeInfo node){
        AccessibilityNodeInfo parent=node.getParent();
        for(int i=0;parent!=null && i<20;i++){
            boolean risky=parent.isPassword() || parent.isEditable() ||
                AdRule.sensitive(text(parent.getClassName())) ||
                AdRule.sensitive(text(parent.getViewIdResourceName()).replaceFirst("^.*:id/",""));
            AccessibilityNodeInfo next=risky?null:parent.getParent();
            parent.recycle();
            if(risky)return false;
            parent=next;
        }
        if(parent!=null){parent.recycle();return false;}
        return true;
    }
    private boolean label(AccessibilityNodeInfo n,boolean in){
        String a=text(n.getText()).trim(), b=text(n.getContentDescription()).trim();
        if(in)return AdRule.inAppLabel(a,b);
        String usable=a.isEmpty()?b:a;
        return Rules.label(usable) && (b.isEmpty() || Rules.label(b)) &&
            Rules.marked(usable,text(n.getViewIdResourceName()),startHint);
    }
    private boolean validated(AccessibilityNodeInfo n,AccessibilityNodeInfo button,Rect s,boolean in){
        if(!eligible(n) || !label(n,in) || !eligible(button) || !button.isClickable())return false;
        if(n!=button){
            if(button.getChildCount()!=1)return false;
            if(!text(button.getText()).isEmpty() || !text(button.getContentDescription()).isEmpty())
                if(!label(button,in))return false;
        }
        if(button.getChildCount()>1)return false;
        Rect b=new Rect();button.getBoundsInScreen(b);
        if(in)return AdRule.safeBox(b.left,b.top,b.right,b.bottom,s.width(),s.height(),getResources().getDisplayMetrics().density);
        String a=text(n.getText());
        boolean explicit=Rules.marked(a.isEmpty()?n.getContentDescription():a,text(n.getViewIdResourceName()),false);
        return Rules.corner(b.left,b.top,b.right,b.bottom,s.width(),s.height(),explicit);
    }
    private boolean search(AccessibilityNodeInfo root,String q,Rect screen,boolean in){
        List<AccessibilityNodeInfo> hits=root.findAccessibilityNodeInfosByText(q);
        if(hits==null)return false;
        try{
            for(int i=0;i<Math.min(24,hits.size());i++){
                AccessibilityNodeInfo n=hits.get(i);
                if(!label(n,in) || !eligible(n))continue;
                AccessibilityNodeInfo b=n.isClickable()?n:n.getParent();
                if(b==null)continue;
                try{
                    if(!validated(n,b,screen,in) || !safeAncestors(b))continue;
                    if(!n.refresh() || (n!=b && !b.refresh()) || !validated(n,b,screen,in))continue;
                    if(in?!inside():!opening())return false;
                    String action=(text(n.getText())+text(n.getContentDescription())).toLowerCase(Locale.ROOT);
                    // Only the action type goes into volatile debounce state, never screen strings.
                    String key=(action.contains("关闭") || action.contains("close") || action.contains("dismiss"))?"close":"skip";
                    long t=now();
                    if(!demoInside && !demoOpening && foreground.equals(lastPackage) &&
                      t-lastTap<(key.equals(lastAction)?14000:3000))continue;
                    openTime=-1; cancelChecks();pause=t+650;
                    lastTap=t;lastAction=key;lastPackage=foreground;
                    if(demoOpening)DemoActivity.testClickAt=t;
                    if(demoInside)InAppDemoActivity.testClickAt=t;
                    boolean ok=b.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                    if(ok && !Config.SELF.equals(foreground))Config.counted(this,in);
                    return true;
                }finally{if(b!=n)b.recycle();}
            }
            return false;
        }finally{for(AccessibilityNodeInfo n:hits)n.recycle();}
    }
}
