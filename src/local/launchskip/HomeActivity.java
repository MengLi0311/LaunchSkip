package local.launchskip;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.LinkedHashMap;
import java.util.Map;

public final class HomeActivity extends Activity {
    private static final int BACKGROUND = 0xfff4f7f7;
    private static final int INK = 0xff152e30;
    private static final int MUTED = 0xff526768;
    private static final int TEAL = 0xff006c65;
    private static final int MINT = 0xffdef5ef;
    private static final int FULL = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int AUTO = ViewGroup.LayoutParams.WRAP_CONTENT;
    private final Map<String, Switch> launches = new LinkedHashMap<>();
    private final Map<String, Switch> inside = new LinkedHashMap<>();
    private TextView status, instructions, selected, launchTotal, inTotal;
    private Switch master;
    private LinearLayout testRow;
    private boolean refreshing;
    private int cellWidth;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("开屏轻跳");
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BACKGROUND);
        LinearLayout page = column();
        int width = getResources().getConfiguration().screenWidthDp;
        int edge = dp(Math.max(width < 360 ? 12 : 18, (width - 560) / 2));
        cellWidth = dp(width < 360 ? 66 : 78);
        page.setPadding(edge, dp(18), edge, dp(32));
        scroll.addView(page, new ScrollView.LayoutParams(FULL, AUTO));

        TextView version = label("2.1", 14, TEAL, true);
        version.setBackground(rounded(MINT, 18));
        version.setPadding(dp(12), dp(3), dp(12), dp(3));
        add(page, heading("开屏轻跳", 28, version), 0);
        add(page, label("应用启动后 8 秒内，尝试点击开屏广告的“跳过”按钮。", 15, MUTED, false), 4);

        LinearLayout mode = card();
        mode.setPadding(dp(16), dp(6), dp(16), dp(14));
        master = toggle();
        master.setText("应用内总开关");
        master.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        master.setTypeface(Typeface.DEFAULT_BOLD);
        master.setTextColor(INK);
        master.setSwitchPadding(dp(10));
        master.setChecked(Config.master(this));
        master.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton view, boolean checked) {
                if (refreshing) return;
                Config.setMaster(HomeActivity.this, checked);
                updateSelection();
            }
        });
        add(mode, master, 0);
        add(mode, label("只点击“关闭广告”“跳过广告”等明确按钮，不点普通 ×。连续滑动时会降低检查频率，可能稍晚跳过。",
                14, MUTED, false), 0);
        add(page, mode, 12);

        LinearLayout service = card();
        status = label("", 13, MUTED, true);
        status.setPadding(dp(10), dp(4), dp(10), dp(4));
        add(service, heading("无障碍服务", 18, status), 0);
        instructions = label("", 14, MUTED, false);
        add(service, instructions, 6);
        Button settings = action("打开无障碍设置", true);
        settings.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                } catch (ActivityNotFoundException | SecurityException ex) {
                    Toast.makeText(HomeActivity.this, "请在手机设置中搜索“无障碍”，找到“开屏轻跳”。",
                            Toast.LENGTH_LONG).show();
                }
            }
        });
        add(service, settings, 10);
        launchTotal = centered("", 14);
        inTotal = centered("", 14);
        add(service, split(launchTotal, inTotal), 12);
        Button demo = action("测试跳过", false);
        demo.setOnClickListener(openDemo(DemoActivity.class));
        Button inDemo = action("测试应用内", false);
        inDemo.setOnClickListener(openDemo(InAppDemoActivity.class));
        testRow = split(demo, inDemo);
        add(service, testRow, 6);
        add(page, service, 12);

        add(page, label("无联网权限，不保存界面内容。不处理微信、支付应用和系统设置。", 14, MUTED, false), 12);
        selected = label("", 13, TEAL, true);
        add(page, heading("应用范围", 18, selected), 18);
        LinearLayout list = card();
        list.setPadding(dp(16), dp(4), dp(6), dp(4));
        LinearLayout header = row();
        header.setMinimumHeight(dp(44));
        header.addView(label("应用名称", 14, MUTED, true), weighted());
        header.addView(centered("开屏", 14), cell());
        header.addView(centered("应用内", 14), cell());
        add(list, header, 0);

        for (Map.Entry<String, String> app : Config.apps().entrySet()) {
            String pkg = app.getKey();
            String name = app.getValue();
            View divider = new View(this);
            divider.setBackgroundColor(0xffe7eeee);
            list.addView(divider, new LinearLayout.LayoutParams(FULL, 1));
            LinearLayout appRow = row();
            appRow.setMinimumHeight(dp(58));
            TextView title = label(name, 16, INK, false);
            title.setSingleLine(false);
            title.setPadding(0, dp(10), dp(2), dp(10));
            appRow.addView(title, weighted());
            appRow.addView(choice(pkg, name, false), cell());
            if (Config.canInApp(pkg)) {
                appRow.addView(choice(pkg, name, true), cell());
            } else {
                TextView unavailable = centered("—", 16);
                unavailable.setTextColor(MUTED);
                unavailable.setContentDescription(name + "不支持应用内跳过");
                appRow.addView(unavailable, cell());
            }
            add(list, appRow, 0);
        }
        add(page, list, 8);
        add(page, label("横线表示不支持应用内跳过。若出现误点，可单独关闭对应的开关。", 14, MUTED, false), 12);
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        boolean active = Config.serviceOn(this);
        status.setText(active ? "已开启" : "未开启");
        status.setTextColor(active ? TEAL : MUTED);
        status.setBackground(rounded(active ? MINT : 0xffedf1f1, 24));
        instructions.setText(active
                ? "服务可读取界面并执行点击。可随时在系统无障碍设置中关闭“开屏轻跳”。"
                : "服务需读取界面并执行点击。请在无障碍设置中找到“开屏轻跳”，阅读提示后开启，随时可关闭。");
        testRow.setVisibility(active ? View.VISIBLE : View.GONE);
        launchTotal.setText("开屏点击 " + Config.count(this) + " 次");
        inTotal.setText("应用内点击 " + Config.inCount(this) + " 次");
        refreshing = true;
        master.setChecked(Config.master(this));
        for (Map.Entry<String, Switch> entry : launches.entrySet()) {
            entry.getValue().setChecked(Config.enabled(this, entry.getKey()));
        }
        for (Map.Entry<String, Switch> entry : inside.entrySet()) {
            entry.getValue().setChecked(Config.inApp(this, entry.getKey()));
        }
        refreshing = false;
        updateSelection();
    }

    private void updateSelection() {
        boolean on = master.isChecked();
        int n = 0, m = 0;
        for (Switch item : launches.values()) if (item.isChecked()) n++;
        for (Switch item : inside.values()) {
            item.setEnabled(on);
            item.setAlpha(on ? 1f : 0.38f);
            if (item.isChecked()) m++;
        }
        selected.setText("开屏 " + n + " 项  ·  应用内" + (on ? " " + m + " 项" : "已暂停"));
    }

    private View.OnClickListener openDemo(final Class<? extends Activity> demo) {
        return new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, demo));
            }
        };
    }

    private View choice(String pkg, String name, boolean inApp) {
        Switch item = toggle();
        item.setContentDescription(name + (inApp ? "应用内跳过" : "开屏跳过"));
        item.setChecked(inApp ? Config.inApp(this, pkg) : Config.enabled(this, pkg));
        item.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton button, boolean checked) {
                if (refreshing) return;
                if (inApp) Config.setInApp(HomeActivity.this, pkg, checked);
                else Config.setEnabled(HomeActivity.this, pkg, checked);
                updateSelection();
            }
        });
        (inApp ? inside : launches).put(pkg, item);
        FrameLayout frame = new FrameLayout(this);
        frame.addView(item, new FrameLayout.LayoutParams(AUTO, AUTO, Gravity.CENTER));
        return frame;
    }

    private Switch toggle() {
        Switch item = new Switch(this);
        item.setShowText(false);
        item.setPadding(0, 0, 0, 0);
        item.setSwitchMinWidth(dp(48));
        item.setMinHeight(dp(48));
        item.setThumbTintList(tint(TEAL, 0xff667878));
        item.setTrackTintList(tint(0xffa2ddd4, 0xffdae3e3));
        return item;
    }

    private Button action(String text, boolean primary) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextColor(primary ? Color.WHITE : TEAL);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, primary ? 16 : 15);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);
        button.setStateListAnimator(null);
        button.setElevation(0);
        button.setBackgroundTintList(null);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(primary ? 0x35ffffff : 0x19006c65),
                rounded(primary ? TEAL : MINT, 14), null));
        button.setPadding(dp(6), dp(8), dp(6), dp(8));
        button.setMinimumHeight(dp(48));
        return button;
    }

    private ColorStateList tint(int on, int off) {
        return new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{on, off});
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private LinearLayout column() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    private LinearLayout row() {
        LinearLayout view = new LinearLayout(this);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setBaselineAligned(false);
        return view;
    }

    private LinearLayout card() {
        LinearLayout view = column();
        view.setPadding(dp(16), dp(14), dp(16), dp(14));
        view.setBackground(rounded(Color.WHITE, 20));
        return view;
    }

    private LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0, AUTO, 1f);
    }

    private LinearLayout.LayoutParams cell() {
        return new LinearLayout.LayoutParams(cellWidth, AUTO);
    }

    private LinearLayout split(View first, View second) {
        LinearLayout pair = row();
        pair.addView(first, weighted());
        LinearLayout.LayoutParams right = weighted();
        right.leftMargin = dp(10);
        pair.addView(second, right);
        return pair;
    }

    private LinearLayout heading(String text, int size, TextView side) {
        LinearLayout line = row();
        line.addView(label(text, size, INK, true), weighted());
        line.addView(side, new LinearLayout.LayoutParams(AUTO, AUTO));
        return line;
    }

    private TextView centered(String text, int size) {
        TextView view = label(text, size, TEAL, true);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setLineSpacing(dp(2), 1f);
        return view;
    }

    private void add(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(FULL, AUTO);
        lp.topMargin = dp(top);
        parent.addView(child, lp);
    }
}
