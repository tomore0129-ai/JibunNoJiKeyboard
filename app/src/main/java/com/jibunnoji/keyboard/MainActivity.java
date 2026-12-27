package com.jibunnoji.keyboard;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.util.AtomicFile;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity {
    private static final String[] CATEGORIES = {"ひらがな", "カタカナ", "アルファベット", "きごう"};
    private static final String[] CHARACTERS = {
        "あいうえおかきくけこさしすせそたちつてとなにぬねのはひふへほまみむめもやゆよらりるれろわをんがぎぐげござじずぜぞだぢづでどばびぶべぼぱぴぷぺぽぁぃぅぇぉっゃゅょゎ",
        "アイウエオカキクケコサシスセソタチツテトナニヌネノハヒフヘホマミムメモヤユヨラリルレロワヲンガギグゲゴザジズゼゾダヂヅデドバビブベボパピプペポァィゥェォッャュョヮヴ",
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz",
        "0123456789♡☆〇♪！？，。＋−＝＠＆"
    };

    private final int cream = Color.rgb(255,248,235);
    private final int ink = Color.rgb(75,65,60);
    private final int pink = Color.rgb(244,183,202);
    private final int yellow = Color.rgb(255,224,142);
    private final int muted = Color.rgb(137,109,105);

    private DrawingView drawing;
    private TextView letterText, progressText, eraserStatus;
    private Button orderButton, eraseButton;
    private CheckBox traceBox, keyboardBox;
    private boolean practice, dirty, trace = true, order, erasing;
    private int category = 0, index = 0;
    private SharedPreferences settings;
    private TextToSpeech tts;
    private boolean japaneseSpeech;

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private String letter() {
        return CHARACTERS[category].substring(index, index + 1);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        settings = getSharedPreferences("handwriting", MODE_PRIVATE);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        getWindow().setStatusBarColor(cream);
        getWindow().setNavigationBarColor(cream);
        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS && tts != null) {
                japaneseSpeech = tts.setLanguage(Locale.JAPAN) >= TextToSpeech.LANG_AVAILABLE;
            }
        });

        if (state != null) {
            category = Math.max(0, Math.min(CATEGORIES.length - 1, state.getInt("category")));
            index = Math.max(0, Math.min(CHARACTERS[category].length() - 1, state.getInt("index")));
            trace = state.getBoolean("trace", true);
            order = state.getBoolean("order");
        }

        if (state != null && state.getBoolean("practice")) {
            showPractice();
            Serializable saved = state.getSerializable("strokes");
            if (saved instanceof ArrayList) {
                for (Object item : (ArrayList<?>) saved) {
                    if (item instanceof float[]) drawing.strokes.add((float[]) item);
                }
            }
            dirty = state.getBoolean("dirty");
            keyboardBox.setChecked(state.getBoolean("keyboard", true));
            drawing.invalidate();
        } else {
            showHome();
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("practice", practice);
        state.putInt("category", category);
        state.putInt("index", index);
        state.putBoolean("trace", trace);
        state.putBoolean("order", order);
        state.putBoolean("dirty", dirty);
        if (drawing != null) {
            state.putSerializable("strokes", drawing.strokes);
            state.putBoolean("keyboard", keyboardBox.isChecked());
        }
    }

    @Override protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }

    private LinearLayout screen() {
        LinearLayout s = new LinearLayout(this);
        s.setOrientation(LinearLayout.VERTICAL);
        s.setGravity(Gravity.CENTER_HORIZONTAL);
        s.setBackgroundColor(cream);
        s.setPadding(dp(16), dp(12), dp(16), dp(12));
        s.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(dp(16)+safe.left, dp(12)+safe.top, dp(16)+safe.right, dp(12)+safe.bottom);
            } else {
                v.setPadding(dp(16)+insets.getSystemWindowInsetLeft(), dp(12)+insets.getSystemWindowInsetTop(),
                    dp(16)+insets.getSystemWindowInsetRight(), dp(12)+insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        setContentView(s);
        s.requestApplyInsets();
        return s;
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private TextView text(String content, int size) {
        TextView t = new TextView(this);
        t.setText(content);
        t.setTextSize(size);
        t.setTextColor(ink);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private Button button(String title, int color, Runnable action) {
        Button b = new Button(this);
        b.setText(title);
        b.setTextColor(ink);
        b.setTextSize(16);
        b.setAllCaps(false);
        b.setMinHeight(dp(45));
        b.setMinimumHeight(dp(45));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(5), dp(4), dp(5), dp(4));
        b.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(Color.argb(36, 75, 65, 60)),
            rounded(color, 14), rounded(Color.WHITE, 14)));
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private void full(LinearLayout parent, View view, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(top);
        parent.addView(view, lp);
    }

    private LinearLayout row(LinearLayout parent, int top) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        full(parent, r, top);
        return r;
    }

    private void cell(LinearLayout r, View v, float weight) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, weight);
        lp.setMargins(dp(3), 0, dp(3), 0);
        r.addView(v, lp);
    }

    private void showHome() {
        practice = false; drawing = null; dirty = false;
        LinearLayout s = screen();
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        s.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        scroll.addView(content);

        TextView title = text("自分の字キーボード", 26);
        title.setTypeface(null, Typeface.BOLD);
        full(content, title, 18);

        TextView art = text("あ  ♡  A", 50);
        art.setBackground(rounded(Color.WHITE, 24));
        art.setPadding(dp(10), dp(32), dp(10), dp(32));
        full(content, art, 24);
        full(content, text("じぶんの字を たいせつに", 19), 16);
        full(content, text("ゆびで文字を書いて、ほぞんしよう。", 15), 5);
        Button start = button("✎  もじをかいてみよう", pink, this::showPractice);
        start.setMinHeight(dp(64));
        full(content, start, 26);
        Button gallery = button("ほぞんした字を見る", yellow, this::showGallery);
        gallery.setMinHeight(dp(58));
        full(content, gallery, 14);
        full(content, text(registeredFiles().length + " 文字をほぞんしています", 14), 15);
        TextView note = text("キーボード機能は これから追加します", 13);
        note.setTextColor(muted);
        full(content, note, 12);
    }

    private void showPractice() {
        practice = true; dirty = false; erasing = false;
        LinearLayout s = screen();

        LinearLayout header = row(s, 0);
        cell(header, button("〈 ホーム", Color.WHITE, () -> discardIfNeeded(this::showHome)), 1);
        TextView title = text("もじをかこう", 22);
        title.setTypeface(null, Typeface.BOLD);
        cell(header, title, 2);
        cell(header, button("よむ ♪", yellow, this::speak), 1);

        LinearLayout choose = row(s, 8);
        Button categories = button(CATEGORIES[category] + " ▾", Color.WHITE, () ->
            new AlertDialog.Builder(this).setTitle("文字のしゅるい")
                .setSingleChoiceItems(CATEGORIES, category, (d, selected) -> {
                    d.dismiss();
                    if (selected != category) chooseLetter(selected, 0);
                }).setNegativeButton("とじる", null).show());
        cell(choose, categories, 2);
        cell(choose, button("‹", Color.WHITE, () -> moveLetter(-1)), 1);
        letterText = text(letter(), 27);
        letterText.setTypeface(null, Typeface.BOLD);
        letterText.setBackground(rounded(Color.WHITE, 12));
        letterText.setPadding(0, dp(4), 0, dp(4));
        letterText.setContentDescription("文字をえらぶ。現在は " + letter());
        letterText.setOnClickListener(v -> showLetterPicker());
        cell(choose, letterText, 1.4f);
        cell(choose, button("›", Color.WHITE, () -> moveLetter(1)), 1);

        progressText = text("", 13);
        progressText.setTextColor(muted);
        full(s, progressText, 4);

        LinearLayout guides = row(s, 4);
        traceBox = new CheckBox(this);
        traceBox.setText("なぞり");
        traceBox.setTextColor(ink);
        traceBox.setChecked(trace);
        traceBox.setOnCheckedChangeListener((b, checked) -> {
            trace = checked;
            if (drawing != null) drawing.invalidate();
        });
        cell(guides, traceBox, 1);
        orderButton = button("", Color.WHITE, () -> {
            if (!"あ".equals(letter())) {
                new AlertDialog.Builder(this).setTitle("かきじゅん")
                    .setMessage("いまは「あ」のかきじゅんが見られます。ほかの文字は順番に追加します。")
                    .setPositiveButton("とじる", null).show();
                return;
            }
            order = !order;
            updateOrderButton();
            drawing.invalidate();
        });
        cell(guides, orderButton, 1.3f);

        drawing = new DrawingView();
        LinearLayout.LayoutParams canvasParams = new LinearLayout.LayoutParams(-1, 0, 1);
        canvasParams.topMargin = dp(4);
        s.addView(drawing, canvasParams);

        eraserStatus = text("白いマスに ゆびでかいてね", 13);
        eraserStatus.setTextColor(muted);
        full(s, eraserStatus, 3);

        LinearLayout tools = row(s, 5);
        cell(tools, button("ひとつ戻す", Color.WHITE, () -> drawing.undo()), 1);
        eraseButton = button("けしごむ", Color.WHITE, () -> {
            erasing = !erasing;
            eraseButton.setText(erasing ? "ペンに戻す" : "けしごむ");
            eraserStatus.setText(erasing ? "消したい線をなぞってね（線ごとに消えます）" : "白いマスに ゆびでかいてね");
            drawing.setContentDescription(erasing ? "消しゴムのキャンバス" : "指で文字を書くキャンバス");
        });
        cell(tools, eraseButton, 1);
        cell(tools, button("ぜんぶ消す", Color.WHITE, () -> {
            if (drawing.strokes.isEmpty()) return;
            new AlertDialog.Builder(this).setMessage("かいた線を ぜんぶ消しますか？")
                .setNegativeButton("やめる", null)
                .setPositiveButton("消す", (d,w) -> drawing.clearAll()).show();
        }), 1);

        keyboardBox = new CheckBox(this);
        keyboardBox.setText("あとでキーボードに使う");
        keyboardBox.setTextSize(14);
        keyboardBox.setTextColor(ink);
        keyboardBox.setChecked(settings.getBoolean("use_" + letter(), true));
        keyboardBox.setOnCheckedChangeListener((button, checked) -> {
            if (glyphFile(letter()).isFile()) settings.edit().putBoolean("use_" + letter(), checked).apply();
        });
        full(s, keyboardBox, 0);

        LinearLayout bottom = row(s, 2);
        cell(bottom, button("ほぞんする", pink, this::saveDrawing), 1.4f);
        cell(bottom, button("ほぞんした字", yellow, this::showGallery), 1);
        refreshStatus();
        updateOrderButton();
    }

    private void updateOrderButton() {
        orderButton.setText("かきじゅん " + ("あ".equals(letter()) && order ? "ON" : "OFF"));
    }

    private void refreshStatus() {
        progressText.setText((index + 1) + " / " + CHARACTERS[category].length() +
            (glyphFile(letter()).isFile() ? "   ・ ほぞん済み" : "   ・ まだほぞんしていない文字"));
    }

    private void showLetterPicker() {
        String chars = CHARACTERS[category];
        ScrollView scroll = new ScrollView(this);
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(5);
        grid.setPadding(dp(10), dp(10), dp(10), dp(10));
        scroll.addView(grid);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("文字をえらんでね")
            .setView(scroll).setNegativeButton("とじる", null).create();
        for (int i = 0; i < chars.length(); i++) {
            final int chosen = i;
            String ch = chars.substring(i, i + 1);
            Button b = button(ch + (glyphFile(ch).exists() ? " ✓" : ""),
                i == index ? pink : Color.WHITE, () -> {
                    dialog.dismiss();
                    if (chosen != index) chooseLetter(category, chosen);
                });
            b.setTextSize(20);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.height = dp(50);
            lp.setMargins(dp(2), dp(3), dp(2), dp(3));
            grid.addView(b, lp);
        }
        dialog.show();
    }

    private void moveLetter(int delta) {
        int length = CHARACTERS[category].length();
        chooseLetter(category, (index + delta + length) % length);
    }

    private void chooseLetter(int nextCategory, int nextIndex) {
        discardIfNeeded(() -> {
            category = nextCategory;
            index = nextIndex;
            order = false;
            showPractice();
        });
    }

    private void discardIfNeeded(Runnable continuation) {
        if (!dirty) {
            continuation.run();
            return;
        }
        new AlertDialog.Builder(this).setMessage("まだほぞんしていない変更があります。消して移動しますか？")
            .setNegativeButton("かきつづける", null)
            .setPositiveButton("移動する", (d,w) -> continuation.run()).show();
    }

    private void speak() {
        if (!japaneseSpeech || tts == null) {
            Toast.makeText(this, "日本語の音声を準備できません。端末の読み上げ設定を確認してね。", Toast.LENGTH_LONG).show();
            return;
        }
        String phrase = letter();
        if ("♡".equals(phrase)) phrase = "ハート";
        if ("☆".equals(phrase)) phrase = "ほし";
        if ("♪".equals(phrase)) phrase = "おんぷ";
        if (tts.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, "letter") == TextToSpeech.ERROR) {
            Toast.makeText(this, "読み上げできませんでした", Toast.LENGTH_SHORT).show();
        }
    }

    private File drawingsDir() { return new File(getFilesDir(), "drawings"); }
    private File glyphDir() { return new File(getFilesDir(), "letters"); }
    private File glyphFile(String ch) {
        return new File(glyphDir(), Integer.toHexString(ch.codePointAt(0)) + ".png");
    }

    private File[] registeredFiles() {
        File[] files = glyphDir().listFiles((dir, name) -> name.matches("[0-9a-f]+\\.png"));
        return files == null ? new File[0] : files;
    }

    private void saveDrawing() {
        if (drawing.strokes.isEmpty()) {
            Toast.makeText(this, "文字をかいてから ほぞんしてね", Toast.LENGTH_SHORT).show();
            return;
        }
        if (glyphFile(letter()).exists()) {
            new AlertDialog.Builder(this).setTitle("文字をかきかえる？")
                .setMessage("「" + letter() + "」の前の字を、新しくかいた字にいれかえます。")
                .setNegativeButton("やめる", null)
                .setPositiveButton("いれかえる", (d,w) -> writeGlyph()).show();
        } else {
            writeGlyph();
        }
    }

    private void writeGlyph() {
        String ch = letter();
        Bitmap bitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888);
        AtomicFile atomic = new AtomicFile(glyphFile(ch));
        FileOutputStream output = null;
        try {
            if (!glyphDir().isDirectory() && !glyphDir().mkdirs()) throw new IOException("mkdir");
            // Transparent PNG: the tracing model, crosshair, and order arrows are never saved.
            drawing.paintStrokes(new Canvas(bitmap), 0, 0, 512);
            output = atomic.startWrite();
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) throw new IOException("compress");
            atomic.finishWrite(output);
            output = null;
            settings.edit().putBoolean("use_" + ch, keyboardBox.isChecked()).apply();
            dirty = false;
            refreshStatus();
            new AlertDialog.Builder(this).setTitle("かけたね！")
                .setMessage("「" + ch + "」をほぞんしたよ。")
                .setPositiveButton("つぎの文字", (d,w) -> moveLetter(1))
                .setNeutralButton("ほぞんした字を見る", (d,w) -> showGallery())
                .setNegativeButton("とじる", null).show();
        } catch (IOException e) {
            if (output != null) atomic.failWrite(output);
            Toast.makeText(this, "ほぞんできませんでした。空き容量を確認してね。", Toast.LENGTH_LONG).show();
        } finally {
            bitmap.recycle();
        }
    }

    private String glyphLabel(File file) {
        try {
            return new String(Character.toChars(Integer.parseInt(file.getName().replace(".png", ""), 16)));
        } catch (IllegalArgumentException ex) {
            return "?";
        }
    }

    private void showGallery() {
        File[] letters = registeredFiles();
        File[] old = drawingsDir().listFiles((dir,name) -> name.endsWith(".png"));
        if (old == null) old = new File[0];
        if (letters.length == 0 && old.length == 0) {
            new AlertDialog.Builder(this).setTitle("ほぞんした字")
                .setMessage("まだありません。文字をかいて ほぞんしよう！")
                .setPositiveButton("とじる", null).show();
            return;
        }
        Arrays.sort(letters, (a,b) -> a.getName().compareTo(b.getName()));
        Arrays.sort(old, (a,b) -> Long.compare(b.lastModified(), a.lastModified()));

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(10), dp(8), dp(10), dp(8));
        scroll.addView(list);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("ほぞんした字")
            .setView(scroll).setPositiveButton("とじる", null).create();

        if (letters.length != 0) {
            full(list, text("文字ごとにほぞんした字", 15), 4);
            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(3);
            full(list, grid, 8);
            for (File file : letters) {
                final String ch = glyphLabel(file);
                LinearLayout tile = new LinearLayout(this);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setGravity(Gravity.CENTER);
                tile.setBackground(rounded(Color.WHITE, 10));
                tile.setPadding(dp(3), dp(4), dp(3), dp(4));
                ImageView image = new ImageView(this);
                BitmapFactory.Options opt = new BitmapFactory.Options();
                opt.inSampleSize = 4;
                image.setImageBitmap(BitmapFactory.decodeFile(file.getAbsolutePath(), opt));
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                image.setContentDescription(ch + " の手書き文字");
                tile.addView(image, new LinearLayout.LayoutParams(-1, dp(70)));
                full(tile, text(ch, 17), 0);
                String label = settings.getBoolean("use_" + ch, true) ? "キーボード用" : "ほぞんのみ";
                full(tile, text(label, 11), 0);
                tile.setOnClickListener(v -> {
                    dialog.dismiss();
                    showPreview(file, ch, true);
                });
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
                lp.width = 0;
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                grid.addView(tile, lp);
            }
        }

        if (old.length != 0) {
            full(list, text("前のバージョンでほぞんした字", 15), 14);
            final java.text.DateFormat format = new java.text.SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.JAPAN);
            for (File file : old) {
                final String label = format.format(new Date(file.lastModified()));
                full(list, button(label, Color.WHITE, () -> {
                    dialog.dismiss();
                    showPreview(file, label, false);
                }), 5);
            }
        }
        dialog.show();
    }

    private void showPreview(File file, String label, boolean registered) {
        Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath());
        if (bitmap == null) {
            Toast.makeText(this, "画像を読み込めませんでした", Toast.LENGTH_SHORT).show();
            return;
        }
        ImageView preview = new ImageView(this);
        preview.setImageBitmap(bitmap);
        preview.setBackgroundColor(Color.WHITE);
        preview.setAdjustViewBounds(true);
        preview.setMaxHeight(dp(340));
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        AlertDialog.Builder builder = new AlertDialog.Builder(this).setTitle(label).setView(preview)
            .setPositiveButton("とじる", null).setNegativeButton("一覧にもどる", (d,w) -> showGallery());
        if (registered) builder.setNeutralButton("かきなおす", (d,w) -> {
            for (int c = 0; c < CHARACTERS.length; c++) {
                int i = CHARACTERS[c].indexOf(label);
                if (i >= 0) {
                    chooseLetter(c, i);
                    return;
                }
            }
        });
        AlertDialog dialog = builder.create();
        dialog.setOnDismissListener(d -> {
            preview.setImageDrawable(null);
            bitmap.recycle();
        });
        dialog.show();
    }

    @Override public void onBackPressed() {
        if (practice) discardIfNeeded(this::showHome);
        else super.onBackPressed();
    }

    private class DrawingView extends View {
        final ArrayList<float[]> strokes = new ArrayList<>();
        private final ArrayDeque<ArrayList<float[]>> undoHistory = new ArrayDeque<>();
        private final ArrayList<Float> points = new ArrayList<>();
        private int pointer = -1;
        private boolean erasedDuringGesture;
        private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint guide = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint guideText = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF square = new RectF();

        DrawingView() {
            super(MainActivity.this);
            setBackground(rounded(Color.WHITE, 18));
            setContentDescription("指で文字を書くキャンバス");
            setFocusable(true);
            pen.setColor(ink);
            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeCap(Paint.Cap.ROUND);
            pen.setStrokeJoin(Paint.Join.ROUND);
            guide.setColor(Color.rgb(237, 203, 213));
            guide.setStrokeWidth(dp(1));
            guideText.setTextAlign(Paint.Align.CENTER);
        }

        private RectF bounds() {
            float side = Math.max(1f, Math.min(getWidth(), getHeight()) - dp(8));
            float left = (getWidth() - side) / 2f;
            float top = (getHeight() - side) / 2f;
            square.set(left, top, left + side, top + side);
            return square;
        }

        private void drawStroke(Canvas canvas, float[] data, float left, float top, float side) {
            if (data.length < 2) return;
            pen.setStrokeWidth(Math.max(1, side * .018f));
            if (data.length == 2) {
                canvas.drawPoint(left + data[0]*side, top + data[1]*side, pen);
                return;
            }
            Path path = new Path();
            path.moveTo(left + data[0]*side, top + data[1]*side);
            boolean hasMovement = false;
            for (int i = 2; i + 1 < data.length; i += 2) {
                path.lineTo(left + data[i]*side, top + data[i+1]*side);
                if (data[i] != data[0] || data[i+1] != data[1]) hasMovement = true;
            }
            if (hasMovement) canvas.drawPath(path, pen);
            else canvas.drawPoint(left + data[0]*side, top + data[1]*side, pen);
        }

        void paintStrokes(Canvas canvas, float left, float top, float side) {
            for (float[] stroke : strokes) drawStroke(canvas, stroke, left, top, side);
        }

        private float[] active() {
            float[] result = new float[points.size()];
            for (int i = 0; i < result.length; i++) result[i] = points.get(i);
            return result;
        }

        private void drawAhModel(Canvas canvas, RectF r) {
            canvas.save();
            canvas.translate(r.left, r.top);
            canvas.scale(r.width(), r.height());
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(Color.rgb(221, 194, 203));
            p.setStrokeWidth(.036f);
            Path first = new Path();
            first.moveTo(.23f, .29f);
            first.quadTo(.46f, .29f, .70f, .24f);
            Path second = new Path();
            second.moveTo(.48f, .13f);
            second.cubicTo(.40f, .35f, .36f, .58f, .44f, .76f);
            Path third = new Path();
            third.moveTo(.64f, .36f);
            third.cubicTo(.57f, .54f, .42f, .74f, .27f, .76f);
            third.cubicTo(.13f, .77f, .16f, .59f, .33f, .48f);
            third.cubicTo(.47f, .38f, .70f, .39f, .79f, .53f);
            third.cubicTo(.88f, .68f, .75f, .81f, .65f, .85f);
            canvas.drawPath(first, p);
            canvas.drawPath(second, p);
            canvas.drawPath(third, p);
            if (order) {
                arrow(canvas, .27f, .285f, .65f, .25f);
                arrow(canvas, .47f, .16f, .40f, .40f);
                arrow(canvas, .63f, .38f, .54f, .54f);
                number(canvas, "1", .17f, .245f);
                number(canvas, "2", .43f, .09f);
                number(canvas, "3", .70f, .34f);
            }
            canvas.restore();
        }

        private void arrow(Canvas canvas, float x1, float y1, float x2, float y2) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(Color.rgb(211, 93, 137));
            p.setStrokeWidth(.009f);
            p.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawLine(x1, y1, x2, y2, p);
            double angle = Math.atan2(y2-y1, x2-x1);
            float size = .029f;
            canvas.drawLine(x2, y2, x2-size*(float)Math.cos(angle-.55),
                y2-size*(float)Math.sin(angle-.55), p);
            canvas.drawLine(x2, y2, x2-size*(float)Math.cos(angle+.55),
                y2-size*(float)Math.sin(angle+.55), p);
        }

        private void number(Canvas canvas, String value, float x, float y) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(Color.rgb(211, 93, 137));
            canvas.drawCircle(x, y, .04f, p);
            p.setColor(Color.WHITE);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(.052f);
            canvas.drawText(value, x, y-(p.ascent()+p.descent())/2, p);
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            RectF r = bounds();
            guide.setStyle(Paint.Style.STROKE);
            c.drawRoundRect(r, dp(10), dp(10), guide);
            c.drawLine(r.centerX(), r.top, r.centerX(), r.bottom, guide);
            c.drawLine(r.left, r.centerY(), r.right, r.centerY(), guide);

            if ("あ".equals(letter()) && (trace || order)) {
                drawAhModel(c, r);
            } else if (trace) {
                guideText.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
                guideText.setColor(Color.rgb(222, 199, 204));
                guideText.setTextSize(r.width() * .72f);
                Rect glyphBounds = new Rect();
                String ch = letter();
                guideText.getTextBounds(ch, 0, ch.length(), glyphBounds);
                c.drawText(ch, r.centerX(), r.centerY()-(glyphBounds.top+glyphBounds.bottom)/2f, guideText);
            }
            paintStrokes(c, r.left, r.top, r.width());
            if (!points.isEmpty()) drawStroke(c, active(), r.left, r.top, r.width());
        }

        private void rememberUndo() {
            undoHistory.addLast(new ArrayList<>(strokes));
            if (undoHistory.size() > 20) undoHistory.removeFirst();
        }

        void undo() {
            if (undoHistory.isEmpty()) return;
            strokes.clear();
            strokes.addAll(undoHistory.removeLast());
            dirty = true;
            invalidate();
        }

        void clearAll() {
            rememberUndo();
            strokes.clear();
            dirty = true;
            invalidate();
        }

        private float normalize(float value, float origin, float side) {
            return Math.max(0, Math.min(1, (value-origin)/side));
        }

        private int pointCount() {
            int count = points.size();
            for (float[] stroke : strokes) count += stroke.length;
            return count;
        }

        private void add(float x, float y) {
            if (strokes.size() >= 300 || pointCount() >= 36000) return;
            RectF r = bounds();
            float nx = normalize(x, r.left, r.width());
            float ny = normalize(y, r.top, r.height());
            if (points.size() >= 2) {
                float dx = nx-points.get(points.size()-2), dy = ny-points.get(points.size()-1);
                if (dx*dx+dy*dy < .000004f) return;
            }
            points.add(nx);
            points.add(ny);
        }

        private boolean nearSegment(float x, float y, float ax, float ay, float bx, float by) {
            float dx = bx-ax, dy = by-ay;
            float denom = dx*dx+dy*dy;
            float t = denom == 0 ? 0 : Math.max(0, Math.min(1, ((x-ax)*dx+(y-ay)*dy)/denom));
            float ex = x-(ax+t*dx), ey = y-(ay+t*dy);
            return ex*ex+ey*ey < .003f;
        }

        private void eraseAt(float x, float y) {
            RectF r = bounds();
            float nx = normalize(x, r.left, r.width()), ny = normalize(y, r.top, r.height());
            for (int j = strokes.size()-1; j >= 0; j--) {
                float[] line = strokes.get(j);
                boolean hit = false;
                for (int i = 0; i+1 < line.length; i += 2) {
                    int next = Math.min(i+2, line.length-2);
                    if (nearSegment(nx, ny, line[i], line[i+1], line[next], line[next+1])) {
                        hit = true;
                        break;
                    }
                }
                if (hit) {
                    if (!erasedDuringGesture) rememberUndo();
                    erasedDuringGesture = true;
                    strokes.remove(j);
                    dirty = true;
                }
            }
        }

        private void applyPoint(float x, float y) {
            if (erasing) eraseAt(x, y);
            else add(x, y);
        }

        private void finish(boolean keep) {
            if (!points.isEmpty() && keep) {
                rememberUndo();
                strokes.add(active());
                dirty = true;
            }
            points.clear();
            pointer = -1;
            getParent().requestDisallowInterceptTouchEvent(false);
            invalidate();
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                if (!bounds().contains(e.getX(), e.getY())) return false;
                points.clear();
                pointer = e.getPointerId(0);
                erasedDuringGesture = false;
                if (!erasing && (strokes.size() >= 300 || pointCount() >= 36000)) {
                    Toast.makeText(MainActivity.this, "線がいっぱいです。ほぞんするか、線を消してね。", Toast.LENGTH_SHORT).show();
                } else applyPoint(e.getX(), e.getY());
                getParent().requestDisallowInterceptTouchEvent(true);
            } else if (action == MotionEvent.ACTION_CANCEL) {
                finish(false);
            } else if (action == MotionEvent.ACTION_MOVE) {
                int i = e.findPointerIndex(pointer);
                if (i >= 0) {
                    for (int h = 0; h < e.getHistorySize(); h++)
                        applyPoint(e.getHistoricalX(i, h), e.getHistoricalY(i, h));
                    applyPoint(e.getX(i), e.getY(i));
                }
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
                int i = e.getActionIndex();
                if (e.getPointerId(i) == pointer) {
                    applyPoint(e.getX(i), e.getY(i));
                    finish(true);
                    performClick();
                }
            }
            invalidate();
            return true;
        }

        @Override public boolean performClick() {
            super.performClick();
            return true;
        }
    }
}
