package local.launchskip;
public final class Checks {
    static int n;
    static void ok(boolean value) {n++; if(!value)throw new RuntimeException("Case " + n);}
    public static void main(String[] args) {
        for(String s:new String[]{"跳过","跳过 5s","广告 | 4s 跳过","3秒跳过广告","跳过广告","Skip Ad","Skip","5 | 跳过","跳过（3秒）","跳过 4 S","跳过 2s"})ok(Rules.label(s));
        for(String s:new String[]{"立即购买","关闭","点击跳过支付","跳过验证","跳过登录","领取优惠","继续跳过","跳过片头","跳过此步骤","Skip Intro","跳过 123s","跳过 5s 去看看","","跳过教程","等待 3 秒后可跳过","允许","跳过更新","立即下载","不要跳过","跳过广告了解更多"})ok(!Rules.label(s));
        ok(!Rules.label(null));
        ok(!Rules.marked("跳过","",false));
        ok(Rules.marked("跳过","",true));
        ok(Rules.marked("跳过广告","",false));
        ok(Rules.marked("跳过 3s","",false));
        ok(Rules.corner(773,165,1096,319,1152,2376,true));
        ok(!Rules.corner(60,120,1096,315,1152,2376,true));
        ok(!Rules.corner(773,2150,1096,2300,1152,2376,false));
        ok(!Rules.corner(655,800,960,940,1152,2376,true));
        ok(!Rules.corner(20,120,350,315,1152,2376,true));
        ok(Rules.within(7999) && !Rules.within(8000) && !Rules.within(-200));
        ok(Rules.entry("demo.Main","demo.Main"));
        ok(Rules.entry("demo.SplashAdActivity","demo.Main"));
        ok(!Rules.entry("demo.PaymentActivity","demo.Main"));
        ok(Rules.knownLaunch("com.mt.mtxx.mtxx","com.meitu.business.ads.core.activity.AdActivity"));
        ok(!Rules.knownLaunch("com.tencent.mm","com.meitu.business.ads.core.activity.AdActivity"));
        ok(Rules.knownLaunch("com.huawei.android.totemweather","com.huawei.android.totemweather.WeatherMainActivity"));
        for(String x:new String[]{"关闭广告","跳过广告","关闭此条广告","关闭当前广告","跳过视频广告","跳过广告 3秒","Close Ad","Skip ads","Skip this ad","Dismiss ad","关闭广告按钮"}) {
            ok(AdRule.inAppLabel(x,"")); ok(AdRule.inAppLabel("",x));
        }
        for(String x:new String[]{"×","X","关闭","跳过","跳过片头","跳过验证","直接关闭","开通会员跳过广告","VIP关闭广告","花1元跳过广告","开启无广告模式","付款","广告","关闭广告推荐","关闭广告个性化","了解详情","为什么会看到此广告","跳过（5）","观看完整版","去除广告","广告设置","关闭弹窗","No ads","立即跳过广告领积分","skip","skip ad with premium"," "})
            ok(!AdRule.inAppLabel(x,""));
        ok(!AdRule.inAppLabel("",""));
        ok(!AdRule.inAppLabel("会员","跳过广告"));
        ok(!AdRule.inAppLabel("关闭广告","购买会员"));
        ok(!AdRule.inAppLabel("×","关闭广告"));
        ok(AdRule.sensitive("com.example.pay.CashierActivity"));
        ok(AdRule.sensitive("com.demo.SubscriptionPage"));
        ok(AdRule.sensitive("android.webkit.WebView"));
        ok(AdRule.sensitive("com.example.VIPDialog"));
        ok(!AdRule.sensitive("android.widget.Button"));
        ok(AdRule.safeBox(706,142,1070,274,1152,2376,3));
        ok(AdRule.safeBox(1780,616,2090,725,2376,1152,3));
        ok(!AdRule.safeBox(1,1,1134,115,1152,2376,3));
        ok(!AdRule.safeBox(-10,1,100,130,1152,2376,3));
        System.out.println("Rules passed: "+n);
    }
}
