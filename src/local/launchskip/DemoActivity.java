package local.launchskip;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class DemoActivity extends Activity {
    // Written by the service immediately before its local demo ACTION_CLICK.
    static volatile long testClickAt;
    private Button skip, back;
    private TextView title, detail;
    private long started;
    private boolean completed, serviceAction;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (completed) return;
            long elapsed = SystemClock.uptimeMillis() - started;
            if (elapsed >= 7000) {
                result("未检测到自动点击", "请确认无障碍服务已开启，再返回重试。", false);
                return;
            }
            int seconds = 5 - (int) (elapsed / 1000);
            skip.setText(seconds > 0 ? "跳过 " + seconds + "s" : "跳过");
            skip.postDelayed(this, 1000 - elapsed % 1000);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("本地测试");
        testClickAt = 0;
        getWindow().setStatusBarColor(0xfff4f7f7);
        getWindow().setNavigationBarColor(0xfff4f7f7);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xfff4f7f7);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(20), dp(30), dp(20), dp(30));
        card.setBackground(shape(Color.WHITE, 20));
        FrameLayout.LayoutParams content = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        int edge = dp(Math.max(18, (getResources().getConfiguration().screenWidthDp - 520) / 2));
        content.setMargins(edge, dp(70), edge, dp(42));
        root.addView(card, content);
        card.addView(label("开屏轻跳  ·  本地测试", 14, 0xff006c65));
        title = label("等待自动点击", 23, 0xff152e30);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, dp(14), 0, dp(10));
        card.addView(title);
        detail = label("请勿手动点击右上角的按钮。\n测试将在 7 秒内显示结果。", 15, 0xff526768);
        card.addView(detail);
        back = new Button(this);
        back.setText("返回设置");
        back.setTextColor(Color.WHITE);
        back.setBackgroundTintList(null);
        back.setBackground(shape(0xff006c65, 14));
        back.setVisibility(View.GONE);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(-1, dp(50));
        backLp.topMargin = dp(20);
        card.addView(back, backLp);

        skip = new Button(this) {
            @Override public boolean performAccessibilityAction(int action, Bundle args) {
                if (action != AccessibilityNodeInfo.ACTION_CLICK) {
                    return super.performAccessibilityAction(action, args);
                }
                long now = SystemClock.uptimeMillis();
                long stamp = testClickAt;
                serviceAction = stamp > 0 && stamp >= started && stamp <= now
                        && now - stamp <= 1000 && now - started < 7000;
                try {
                    return super.performAccessibilityAction(action, args);
                } finally {
                    serviceAction = false;
                    testClickAt = 0;
                }
            }
        };
        skip.setAllCaps(false);
        skip.setTextColor(Color.WHITE);
        skip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        skip.setBackgroundTintList(null);
        skip.setBackground(shape(0xff355153, 25));
        skip.setPadding(dp(10), 0, dp(10), 0);
        skip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (serviceAction) {
                    result("自动跳过测试通过", "服务已点击本页的测试按钮。实际效果取决于应用能否提供可识别的按钮。", true);
                } else {
                    result("测试已中断", "本次点击并非来自开屏轻跳。请返回重新测试，等待服务自动点击。", false);
                }
            }
        });
        FrameLayout.LayoutParams pill = new FrameLayout.LayoutParams(dp(94), dp(44),
                Gravity.TOP | Gravity.RIGHT);
        pill.setMargins(0, dp(14), dp(16), 0);
        root.addView(skip, pill);
        started = SystemClock.uptimeMillis();
        setContentView(root);
        tick.run();
    }

    private void result(String headline, String body, boolean success) {
        if (completed) return;
        completed = true;
        skip.removeCallbacks(tick);
        skip.setVisibility(View.GONE);
        title.setText(headline);
        title.setTextColor(success ? 0xff006c65 : 0xff152e30);
        detail.setText(body);
        back.setVisibility(View.VISIBLE);
    }

    @Override protected void onDestroy() {
        skip.removeCallbacks(tick);
        testClickAt = 0;
        super.onDestroy();
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }

    private TextView label(String text, int size, int color) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(color);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setGravity(Gravity.CENTER);
        view.setLineSpacing(dp(2), 1f);
        return view;
    }
}
