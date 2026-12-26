package local.launchskip;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.view.accessibility.AccessibilityManager;
import java.util.LinkedHashMap;
import java.util.HashSet;

final class Config {
    static final String SELF="local.launchskip";
    private static final LinkedHashMap<String,String> titles=new LinkedHashMap<>(), starts=new LinkedHashMap<>();
    private static final HashSet<String> optional=new HashSet<>(), startOnly=new HashSet<>();
    private static final LinkedHashMap<String,String> visible=new LinkedHashMap<>();
    static {
        add("com.huawei.android.totemweather","华为天气",".WeatherHome");
        add("com.xingin.xhs","小红书",".index.v2.IndexActivityV2");
        add("com.smile.gifmaker","快手","com.yxcorp.gifshow.HomeActivity");
        add("com.ss.android.ugc.aweme","抖音",".splash.SplashActivity");
        add("com.luna.music","汽水音乐","com.luna.biz.main.main.MainActivity");
        add("com.hunantv.imgo.activity","芒果 TV",".MainActivity");
        add("com.mt.mtxx.mtxx","美图秀秀",".alias.MainActivity");
        add("com.autonavi.minimap","高德地图","com.autonavi.map.activity.SplashActivity");
        add("com.huawei.himovie","华为视频",".ui.login.SplashScreenActivity");
        add("com.huawei.music","华为音乐","com.android.mediacenter.PageActivity");
        add("com.huawei.phoneservice","我的华为","com.huawei.myhuawei.ui.HwSplashActivity");
        add("com.huawei.appmarket","华为应用市场",".MainActivity");
        add("com.huawei.android.thememanager","华为主题",".mvp.view.activity.onlinebase.PageActivity");
        add("com.yangcong345.android.phone","洋葱学园","com.yangcong345.main.phone.splash.SplashActivity");
        option("com.huawei.gameassistant","应用助手",false);
        option("com.huawei.browser","华为浏览器",true);
        option("com.larus.nova","豆包",true);
        option("com.tencent.qqlive","腾讯视频",false);
        option("com.qiyi.video","爱奇艺",false);
        option("tv.danmaku.bili","哔哩哔哩",false);
        option("com.netease.cloudmusic","网易云音乐",false);
        option("com.tencent.qqmusic","QQ 音乐",false);
        option("com.sina.weibo","微博",false);
        option("com.zhihu.android","知乎",false);
        option("com.ss.android.article.news","今日头条",false);
        option("com.youku.phone","优酷视频",false);
        option("com.kugou.android","酷狗音乐",false);
        option("com.ximalaya.ting.android","喜马拉雅",false);
        option("com.tencent.news","腾讯新闻",false);
        option("com.youdao.dict","有道词典",false);
        option("com.baidu.BaiduMap","百度地图",false);
    }
    private static void add(String p,String name,String entry){
        titles.put(p,name);
        if(entry!=null)starts.put(p,entry.startsWith(".")?p+entry:entry);
    }
    private static void option(String p,String name,boolean opening){
        add(p,name,null); optional.add(p); if(opening)startOnly.add(p);
    }
    // No device-wide enumeration. Look up only specific supported apps.
    static void refresh(Context c){
        PackageManager pm=c.getPackageManager();
        visible.clear();
        for(String p:titles.keySet()){
            try {
                ApplicationInfo info=pm.getApplicationInfo(p,0);
                if(!info.enabled)continue;
                Intent i=pm.getLaunchIntentForPackage(p);
                if(i!=null && i.getComponent()!=null && p.equals(i.getComponent().getPackageName()))
                    starts.put(p,i.getComponent().getClassName());
                if(starts.containsKey(p))visible.put(p,titles.get(p));
            } catch(PackageManager.NameNotFoundException | SecurityException ignored){}
        }
    }
    static LinkedHashMap<String,String> apps(){return new LinkedHashMap<>(visible);}
    static String entry(String p){return starts.get(p);}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("choices",Context.MODE_PRIVATE);}
    static boolean enabled(Context c,String p){
        return SELF.equals(p) || (visible.containsKey(p) && prefs(c).getBoolean(p,!optional.contains(p)));
    }
    static void setEnabled(Context c,String p,boolean b){
        if(visible.containsKey(p)){
            boolean prior=inApp(c,p);
            SharedPreferences.Editor e=prefs(c).edit().putBoolean(p,b);
            if(canInApp(p))e.putBoolean("inside:"+p,prior);
            e.apply();
        }
    }
    static boolean canInApp(String p){return visible.containsKey(p) && !startOnly.contains(p);}
    static boolean inApp(Context c,String p){
        return canInApp(p) && prefs(c).getBoolean("inside:"+p,!optional.contains(p) && prefs(c).getBoolean(p,true));
    }
    static void setInApp(Context c,String p,boolean b){
        if(canInApp(p))prefs(c).edit().putBoolean("inside:"+p,b).apply();
    }
    static boolean master(Context c){return prefs(c).getBoolean("inAppMaster",false);}
    static void setMaster(Context c,boolean b){prefs(c).edit().putBoolean("inAppMaster",b).apply();}
    static boolean inside(Context c,String p){return master(c) && inApp(c,p);}
    static int count(Context c){return prefs(c).getInt("number",0);}
    static int inCount(Context c){return prefs(c).getInt("insideCount",0);}
    static void counted(Context c,boolean inside){
        if(inside)prefs(c).edit().putInt("insideCount",inCount(c)+1).apply();
        else prefs(c).edit().putInt("number",count(c)+1).apply();
    }
    static boolean serviceOn(Context c){
        AccessibilityManager m=(AccessibilityManager)c.getSystemService(Context.ACCESSIBILITY_SERVICE);
        if(m==null)return false;
        for(AccessibilityServiceInfo s:m.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK))
            if(s.getResolveInfo()!=null && s.getResolveInfo().serviceInfo!=null &&
               SELF.equals(s.getResolveInfo().serviceInfo.packageName))return true;
        return false;
    }
}
