package local.launchskip;
import java.util.Locale;
import java.util.regex.Pattern;

/** Native controls only. The action must explicitly name advertising. */
final class AdRule {
    private static final Pattern EXACT=Pattern.compile(
        "(?:(?:[0-9]{1,2}(?:秒|s)?)?[|丨·]?)?(?:跳过(?:此条|本条|本次|该|此|当前|视频)?广告|关闭(?:此条|本条|本次|该|此|当前|视频)?广告|(?:skip|close|dismiss)(?:this)?ads?)(?:[|丨·]?[0-9]{1,2}(?:秒|s)?)?(?:按钮|button)?");
    private static final Pattern RISK=Pattern.compile(
        "payment|cashier|checkout|recharge|wallet|billing|bindcard|secureinput|alipay|password|login|oauth|passport|permission|webview|browser|webactivity|authenticat|account|purchase|subscription|member|reward|shopping|orderdetail|livestreamshop|privacypolicy|privacysetting|inputmethod|useragreement|redpacket|premium|subscribe|vip|payactivity|paywall|paydialog");
    private static final Pattern SPACE=Pattern.compile("[\\s\\u00a0\\u3000()（）]");
    static boolean sensitive(String s){return RISK.matcher(s.toLowerCase(Locale.ROOT)).find();}
    static boolean label(CharSequence s){
        if(s==null || s.length()<4 || s.length()>32)return false;
        String t=SPACE.matcher(s.toString().toLowerCase(Locale.ROOT)).replaceAll("");
        return EXACT.matcher(t).matches();
    }
    static boolean safeBox(int l,int t,int r,int b,int w,int h,float density){
        if(w<1 || h<1 || l<0 || r>w || t<0 || b>h || density<=0)return false;
        int x=r-l,y=b-t;
        return x>=10 && y>=10 && x<=Math.min(w*.56f,205*density)
            && y<=Math.min(h*.20f,78*density) && (long)x*y<.07f*w*h;
    }
    static boolean inAppLabel(String label,String desc) {
        return (label.isEmpty() || label(label)) && (desc.isEmpty() || label(desc))
            && !(label.isEmpty() && desc.isEmpty());
    }
}
