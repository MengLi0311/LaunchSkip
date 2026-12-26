package local.launchskip;

import java.util.Locale;
import java.util.regex.Pattern;

final class Rules {
    static final long LIMIT = 8000;
    private static final Pattern LABEL = Pattern.compile(
        "^(?:广告|ad)?(?:[0-9]{1,2}(?:秒|s)?)?(?:跳过(?:广告)?|skip(?:ad)?)(?:[0-9]{1,2}(?:秒|s)?)?$");
    private static final Pattern SEP = Pattern.compile("[\\s·|｜（）()丨/＞>»\\[\\]：:\\u00a0\\u3000]+");
    static boolean label(CharSequence raw){
        if(raw==null || raw.length()>28)return false;
        return LABEL.matcher(SEP.matcher(raw.toString().toLowerCase(Locale.ROOT)).replaceAll("")).matches();
    }
    static boolean splash(String cls) {
        String n=cls.substring(cls.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
        return n.endsWith("activity") && (n.contains("splash") || n.equals("launchactivity") ||
            n.equals("startupactivity") || n.equals("advertactivity") || n.equals("startadactivity"));
    }
    // Some launcher aliases redirect to these activities.
    static boolean knownLaunch(String p, String cls) {
        return ("com.huawei.android.totemweather".equals(p) &&
                "com.huawei.android.totemweather.WeatherMainActivity".equals(cls)) ||
               ("com.mt.mtxx.mtxx".equals(p) &&
                "com.meitu.business.ads.core.activity.AdActivity".equals(cls));
    }
    static boolean entry(String cls,String launcher) {
        return cls.equals(launcher) || splash(cls);
    }
    static boolean marked(CharSequence raw,String id,boolean splash) {
        String t=raw.toString().toLowerCase(Locale.ROOT);
        String k=id.substring(id.lastIndexOf('/')+1).toLowerCase(Locale.ROOT);
        return splash || t.contains("广告") || t.contains("ad") || t.matches(".*[0-9].*") ||
               k.contains("splash") || k.contains("ad_skip") || k.contains("skip_ad") || k.contains("adskip");
    }
    static boolean corner(int l,int t,int r,int b,int w,int h,boolean extra){
        if(w<=0 || h<w || l<0 || t<0 || r>w || b>h || l>=r || t>=b)return false;
        if(r-l>w*0.43 || b-t>h*0.115 || r-l<12 || b-t<10)return false;
        // Most splash controls are at top right. Bottom right requires explicit ad evidence.
        return (l+r)>1.26*w && ((t+b)<0.44*h || (extra && (t+b)>1.60*h));
    }
    static boolean within(long elapsed) {return elapsed>=0 && elapsed<LIMIT;}
}
