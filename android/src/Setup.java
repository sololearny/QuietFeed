package io.github.sololearny.quietfeed;

import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public final class Setup extends Activity {
    private static final String CLIENT = "app.morphe.android.youtube";
    private static final String MANAGER = "app.morphe.manager";
    private static final String GMS = "app.morphe.android.gms";
    private static final int LIGHT = 0xfff4f3fc, MUTED = 0xffbbbcca, LILAC = 0xffc7baff, BG = 0xff111118;
    private LinearLayout page;
    private boolean ru;
    private byte[] data;

    private String tr(String rus, String eng) { return ru ? rus : eng; }
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private void message(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    private TextView line(String s, int size, int color, int margin, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setLineSpacing(dp(2), 1);
        t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        t.setPadding(0, dp(margin), 0, 0);
        page.addView(t);
        return t;
    }
    private void button(String label, boolean primary, Runnable click) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setMinHeight(dp(54));
        b.setTextColor(primary ? BG : LIGHT);
        b.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(18));
        shape.setColor(primary ? LILAC : 0xff272733);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x447f72aa), shape, null));
        b.setOnClickListener(v -> click.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(12);
        page.addView(b, lp);
    }
    private boolean installed(String pkg) {
        try { return getPackageManager().getApplicationInfo(pkg, 0).enabled; }
        catch (PackageManager.NameNotFoundException e) { return false; }
    }
    private void launch(Intent i) {
        try {
            if (i == null) throw new ActivityNotFoundException();
            startActivity(i);
        } catch (ActivityNotFoundException | SecurityException e) {
            message(tr("Не удалось открыть приложение", "Could not open the app"));
        }
    }
    private void web(String url) { launch(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
    private void save() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, PresetProvider.FILE);
        try { startActivityForResult(i, 1); }
        catch (ActivityNotFoundException e) { message(tr("Скопируй настройки вручную", "Use Copy settings instead")); }
    }
    @Override protected void onActivityResult(int request, int result, Intent i) {
        super.onActivityResult(request, result, i);
        if (request != 1 || result != RESULT_OK || i == null || i.getData() == null) return;
        try {
            if (!"content".equals(i.getData().getScheme())) throw new IOException();
            try (OutputStream out = getContentResolver().openOutputStream(i.getData(), "wt")) {
                if (out == null) throw new IOException();
                out.write(data);
            }
            message(tr("Настройки сохранены", "Preset saved"));
        } catch (IOException | RuntimeException e) { message(tr("Ошибка записи. Скопируй настройки.", "Write failed. Use Copy settings.")); }
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ru = "ru".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        try { data = PresetProvider.readPreset(this); }
        catch (IOException e) { finish(); return; }
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setClipToPadding(false);
        scroll.setOnApplyWindowInsetsListener((v, w) -> {
            v.setPadding(w.getSystemWindowInsetLeft(), w.getSystemWindowInsetTop(),
                w.getSystemWindowInsetRight(), w.getSystemWindowInsetBottom());
            return w;
        });
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(24), dp(26), dp(24), dp(32));
        scroll.addView(page);
        setContentView(scroll);
    }
    @Override protected void onResume() {
        super.onResume();
        if (page == null) return;
        page.removeAllViews();
        boolean client = installed(CLIENT);
        line("QUIETFEED    /    1.0", 13, LILAC, 0, true).setLetterSpacing(.13f);
        line(tr("Только видео", "Just videos"), 34, LIGHT, 16, true);
        line(tr("Без Shorts и постов. Прямые ссылки открываются в обычном плеере.",
            "Hide Shorts and posts. Play direct links in the standard player."), 17, MUTED, 6, false);
        if (!client) {
            line(tr("Сначала нужен Morphe", "Set up Morphe first"), 20, LIGHT, 24, true);
            line(tr("Обычный YouTube не импортирует настройки. Подготовь совместимую копию через Morphe Manager. Если она уже есть под другим именем, открой её вручную.",
                "Stock YouTube cannot import this preset. Patch a compatible copy with Morphe Manager. If you already use a custom package, open it manually."), 15, MUTED, 7, false);
            button(installed(MANAGER) ? tr("Открыть Morphe Manager", "Open Morphe Manager") : tr("Morphe Manager на GitHub", "Morphe Manager on GitHub"), true, () -> {
                if (installed(MANAGER)) launch(getPackageManager().getLaunchIntentForPackage(MANAGER));
                else web("https://github.com/MorpheApp/morphe-manager/releases/latest");
            });
            line(tr("Нужные патчи", "Required patches"), 16, LIGHT, 16, true);
            line("MicroG support · Hide Shorts components · Hide layout components · Navigation bar · Open Shorts in regular player · Disable Shorts resuming on startup", 14, MUTED, 5, false);
        }
        line(tr("Как применить", "Apply the preset"), 20, LIGHT, 24, true);
        line(tr("1. В YouTube открой настройки Morphe. Экспортируй старые настройки, чтобы их можно было вернуть.",
            "1. Open Morphe settings in YouTube. Export a backup first so you can restore other preferences."), 16, MUTED, 8, false);
        line(tr("2. Нажми «Импорт из файла». Открой боковое меню выбора файлов и выбери QuietFeed → quietfeed.json.",
            "2. Choose Import from file. In the file picker sidebar select QuietFeed → quietfeed.json."), 16, MUTED, 12, false);
        line(tr("3. Сохрани изменения и перезапусти YouTube.",
            "3. Save changes and restart YouTube."), 16, MUTED, 12, false);
        if (client) button(tr("Открыть YouTube с Morphe", "Open patched YouTube"), true,
            () -> launch(getPackageManager().getLaunchIntentForPackage(CLIENT)));
        line(tr("Если QuietFeed нет в меню, сохрани файл в «Загрузки» или вставь текст в окно импорта.",
            "If QuietFeed is missing from the sidebar, save to Downloads or paste the settings into the import dialog."), 14, MUTED, 18, false);
        button(tr("Сохранить quietfeed.json", "Save quietfeed.json"), false, this::save);
        button(tr("Скопировать настройки", "Copy settings"), false, () -> {
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(
                "QuietFeed", new String(data, StandardCharsets.UTF_8)));
            message(tr("Скопировано", "Copied"));
        });
        line(tr("Аккаунт Google", "Google account"), 18, LIGHT, 22, true);
        line(tr("QuietFeed не запрашивает вход. Morphe MicroG обрабатывает токены Google и не ограничен только YouTube. Для изоляции используй отдельный аккаунт.",
            "QuietFeed needs no login. Morphe MicroG handles Google tokens without a YouTube-only restriction. Use a separate account for isolation."), 14, MUTED, 6, false);
        if (!installed(GMS)) button(tr("MicroG на GitHub", "MicroG on GitHub"), false,
            () -> web("https://github.com/MorpheApp/morphe-microg/releases/tag/8.0.2"));
        button(tr("Инструкция на GitHub", "Read the guide"), false,
            () -> web("https://github.com/sololearny/QuietFeed/" + tr("blob/main/README.ru.md", "#phone")));
    }
}
