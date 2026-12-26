package local.launchskip;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Only the two simulated ad controls in this activity can satisfy the test. */
public final class InAppDemoActivity extends Activity {
    static volatile long testClickAt;
    private static final int PAPER = 0xfff4f7f7, INK = 0xff152e30;
    private static final int TEAL = 0xff006c65, MUTED = 0xff526768;
    private static final long WINDOW = 5000L;
    private FrameLayout root;
    private LinearLayout samples;
    private TextView phase, title, detail;
    private Button back, close, skip, current;
    private long due, visibleAt;
    private int step;
    private boolean started, finished, fromService;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (finished) return;
            long now = SystemClock.uptimeMillis();
            if (current == null && now >= due) {
                current = step == 1 ? close : skip;
                visibleAt = now;
                testClickAt = 0;
                current.setVisibility(View.VISIBLE);
            }
            long remaining = (current == null ? due : visibleAt + WINDOW) - now;
            if (remaining <= 0) {
                finishTest("未检测到自动点击", "第 " + step + " 步超时。请检查无障碍服务和应用内广告设置，再重新测试。", false);
                return;
            }
            long seconds = (remaining + 999) / 1000;
            title.setText(current == null ? seconds + " 秒后显示按钮" : "等待自动点击 · " + seconds + " 秒");
            root.postDelayed(this, (remaining - 1) % 1000 + 1);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("应用内测试");
        testClickAt = 0;
        getWindow().setStatusBarColor(PAPER);
        getWindow().setNavigationBarColor(PAPER);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        root = new FrameLayout(this);
        root.setBackgroundColor(PAPER);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(18), dp(26), dp(18), dp(26));
        card.setBackground(shape(Color.WHITE, 20));
        FrameLayout.LayoutParams layout = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        layout.setMargins(dp(18), dp(74), dp(18), dp(20));
        root.addView(card, layout);

        phase = label("", 14, TEAL);
        card.addView(phase);
        title = label("", 22, INK);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, dp(12), 0, dp(8));
        card.addView(title);
        detail = label("", 15, MUTED);
        card.addView(detail);

        samples = new LinearLayout(this);
        samples.setOrientation(LinearLayout.VERTICAL);
        samples.setGravity(Gravity.CENTER_HORIZONTAL);
        samples.setPadding(0, dp(24), 0, 0);
        card.addView(samples, new LinearLayout.LayoutParams(-1, -2));
        samples.addView(label("以下为模拟按钮，均不应触发", 13, MUTED));
        for (String text : new String[]{"×", "开通会员跳过广告", "跳过片头"}) {
            Button sample = new Button(this);
            style(sample, text, 0xffedf2f2, MUTED);
            sample.setOnTouchListener(stopOnTouch);
            sample.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    finishTest("测试未通过", "模拟按钮被误点。所有按钮仅用于测试，没有执行其他操作。", false);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dp(text.length() == 1 ? 48 : 164), dp(44));
            lp.topMargin = dp(8);
            samples.addView(sample, lp);
        }
        back = new Button(this);
        style(back, "返回设置", TEAL, Color.WHITE);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        back.setVisibility(View.GONE);
        LinearLayout.LayoutParams backLayout = new LinearLayout.LayoutParams(-1, dp(50));
        backLayout.topMargin = dp(20);
        card.addView(back, backLayout);
        close = target("关闭广告");
        skip = target("跳过广告");
        setContentView(root);
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !started && !finished) {
            started = true;
            waitForStep(1, 9000L);
        }
    }

    private void waitForStep(int next, long delay) {
        root.removeCallbacks(tick);
        step = next;
        current = null;
        testClickAt = 0;
        due = SystemClock.uptimeMillis() + delay;
        phase.setText(next == 1 ? "第 1 / 2 步  ·  应用内广告" : "第 2 / 2 步  ·  视频广告");
        detail.setText(next == 1 ? "请等待右上角出现测试按钮。\n全程无需手动点击。" :
                "第一步已通过。请继续等待，\n服务会尝试跳过模拟视频广告。");
        tick.run();
    }

    private final View.OnTouchListener stopOnTouch = new View.OnTouchListener() {
        @Override public boolean onTouch(View v, MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) interrupted();
            return true;
        }
    };

    private Button target(String text) {
        Button button = new Button(this) {
            @Override public boolean performAccessibilityAction(int action, Bundle args) {
                if (action != AccessibilityNodeInfo.ACTION_CLICK) {
                    return super.performAccessibilityAction(action, args);
                }
                long now = SystemClock.uptimeMillis();
                long stamp = testClickAt;
                testClickAt = 0;
                fromService = this == current && !finished && stamp > 0 && stamp >= visibleAt
                        && stamp <= now && now - stamp <= 1000 && now - visibleAt < WINDOW;
                try {
                    return super.performAccessibilityAction(action, args);
                } finally {
                    fromService = false;
                }
            }
        };
        style(button, text, 0xff355153, Color.WHITE);
        button.setVisibility(View.GONE);
        button.setOnTouchListener(stopOnTouch);
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (finished) return;
                if (!fromService || v != current || SystemClock.uptimeMillis() - visibleAt >= WINDOW) {
                    interrupted();
                    return;
                }
                v.setVisibility(View.GONE);
                if (v == close && step == 1) {
                    waitForStep(2, 3800L);
                } else if (v == skip && step == 2) {
                    finishTest("应用内测试通过", "服务依次关闭了模拟广告、跳过了模拟视频广告，未触发其他按钮。", true);
                } else {
                    interrupted();
                }
            }
        });
        FrameLayout.LayoutParams pill = new FrameLayout.LayoutParams(dp(120), dp(44),
                Gravity.TOP | Gravity.RIGHT);
        pill.setMargins(0, dp(16), dp(16), 0);
        root.addView(button, pill);
        return button;
    }

    private void interrupted() {
        finishTest("测试已中断", "请返回后重新测试，等待服务自动点击。", false);
    }

    private void finishTest(String headline, String message, boolean success) {
        if (finished) return;
        finished = true;
        testClickAt = 0;
        root.removeCallbacks(tick);
        close.setVisibility(View.GONE);
        skip.setVisibility(View.GONE);
        samples.setVisibility(View.GONE);
        phase.setText("开屏轻跳  ·  本地测试");
        title.setText(headline);
        title.setTextColor(success ? TEAL : INK);
        detail.setText(message);
        back.setVisibility(View.VISIBLE);
    }

    @Override protected void onPause() {
        if (started && !finished) interrupted();
        super.onPause();
    }

    @Override protected void onDestroy() {
        root.removeCallbacks(tick);
        testClickAt = 0;
        super.onDestroy();
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }

    private void style(Button b, String text, int bg, int fg) {
        b.setAllCaps(false);
        b.setText(text);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTextColor(fg);
        b.setStateListAnimator(null);
        b.setElevation(0);
        b.setBackgroundTintList(null);
        b.setBackground(shape(bg, 14));
        b.setPadding(dp(4), 0, dp(4), 0);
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
