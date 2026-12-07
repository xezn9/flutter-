package com.luoye.dpt.manager;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;

import com.luoye.dpt.Dpt;
import com.luoye.dpt.util.FileUtils;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int PICK_APK = 1001;
    private static final int SAVE_APK = 1002;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView selected, status, log;
    private ProgressBar progress;
    private Button protectButton, saveButton;
    private Uri selectedUri;
    private File resultFile;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        prepareRuntime();
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
    private GradientDrawable bg(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke); return d;
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return t;
    }
    private void buildUi() {
        getWindow().setStatusBarColor(Color.rgb(9,11,18));
        getWindow().setNavigationBarColor(Color.rgb(9,11,18));
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(24), dp(22), dp(18)); root.setBackgroundColor(Color.rgb(9,11,18));
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true);
        LinearLayout content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);

        TextView eyebrow = text("DPT  /  ANDROID PROTECTOR", 11, 0xFF9AA6FF, true);
        content.addView(eyebrow);
        TextView title = text("حماية تطبيقاتك", 30, Color.WHITE, true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2); tp.topMargin = dp(12); content.addView(title,tp);
        TextView sub = text("محرك DPT الأصلي بواجهة أندرويد بسيطة", 14, 0xFF9AA0B2, false);
        tp = new LinearLayout.LayoutParams(-1,-2); tp.topMargin=dp(7); content.addView(sub,tp);

        LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setPadding(dp(18),dp(18),dp(18),dp(18)); card.setBackground(bg(0xFF151927,20,0xFF252D42));
        tp = new LinearLayout.LayoutParams(-1,-2); tp.topMargin=dp(28); content.addView(card,tp);
        card.addView(text("ملف التطبيق",17,Color.WHITE,true));
        selected = text("لم يتم اختيار ملف APK",13,0xFF9AA0B2,false);
        tp = new LinearLayout.LayoutParams(-1,-2); tp.topMargin=dp(12); card.addView(selected,tp);
        Button pick = button("اختيار ملف APK",0xFF242D46); tp=new LinearLayout.LayoutParams(-1,dp(50)); tp.topMargin=dp(18); card.addView(pick,tp);
        pick.setOnClickListener(v -> { Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("*/*"); i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/vnd.android.package-archive"}); i.addCategory(Intent.CATEGORY_OPENABLE); startActivityForResult(i,PICK_APK); });

        LinearLayout info = new LinearLayout(this); info.setOrientation(LinearLayout.VERTICAL); info.setPadding(dp(18),dp(16),dp(18),dp(16)); info.setBackground(bg(0xFF111724,18,0));
        tp=new LinearLayout.LayoutParams(-1,-2); tp.topMargin=dp(16); content.addView(info,tp);
        info.addView(text("إعدادات الحماية الأصلية",15,Color.WHITE,true));
        TextView infoText=text("سيتم استخدام إعدادات DPT الافتراضية، بما فيها حماية DEX وآليات الكشف المدمجة بالمحرك. الناتج يوقّع بمفتاح DPT الافتراضي.",12,0xFF9AA0B2,false);
        tp=new LinearLayout.LayoutParams(-1,-2); tp.topMargin=dp(8); info.addView(infoText,tp);

        protectButton=button("بدء الحماية",0xFF7185FF); tp=new LinearLayout.LayoutParams(-1,dp(54)); tp.topMargin=dp(22); content.addView(protectButton,tp);
        protectButton.setOnClickListener(v -> startProtection());
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal); progress.setIndeterminate(true); progress.setVisibility(View.GONE);
        tp=new LinearLayout.LayoutParams(-1,dp(4)); tp.topMargin=dp(14); content.addView(progress,tp);
        status=text("جاهز لاستقبال ملف",12,0xFF9AA0B2,false); tp=new LinearLayout.LayoutParams(-1,-2); tp.topMargin=dp(10); content.addView(status,tp);

        saveButton=button("حفظ الملف المحمي",0xFF263D36); saveButton.setEnabled(false); tp=new LinearLayout.LayoutParams(-1,dp(50)); tp.topMargin=dp(12); content.addView(saveButton,tp);
        saveButton.setOnClickListener(v -> { if(resultFile!=null){ Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT); i.setType("application/vnd.android.package-archive"); i.putExtra(Intent.EXTRA_TITLE,resultFile.getName()); startActivityForResult(i,SAVE_APK); } });

        TextView logTitle=text("سجل التنفيذ",14,Color.WHITE,true); tp=new LinearLayout.LayoutParams(-1,-2); tp.topMargin=dp(28); content.addView(logTitle,tp);
        log=text("بانتظار بدء العملية…",11,0xFFADB4C7,false); log.setTextIsSelectable(true); log.setPadding(dp(12),dp(12),dp(12),dp(12)); log.setBackground(bg(0xFF10141F,12,0xFF222A3B)); tp=new LinearLayout.LayoutParams(-1,-2); tp.topMargin=dp(10); content.addView(log,tp);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        TextView footer=text("DPT-Shell engine  •  2.22.1",10,0xFF606A80,false); footer.setGravity(Gravity.CENTER); tp=new LinearLayout.LayoutParams(-1,dp(34)); root.addView(footer,tp);
        setContentView(root);
    }
    private Button button(String label,int color) {
        Button b=new Button(this); b.setText(label); b.setTextSize(14); b.setTextColor(Color.WHITE); b.setAllCaps(false); b.setTypeface(Typeface.DEFAULT,Typeface.BOLD); b.setBackground(bg(color,15,0)); return b;
    }
    private void prepareRuntime() {
        worker.execute(() -> {
            try {
                File runtime=new File(getFilesDir(),"dpt-runtime");
                copyAssetTree("shell-files",new File(runtime,"shell-files"));
                FileUtils.setExecutablePath(runtime.getAbsolutePath());
                handler.post(() -> status.setText("محرك DPT جاهز"));
            } catch(Exception e) { append("فشل تجهيز ملفات المحرك: "+e); handler.post(() -> status.setText("تعذر تجهيز المحرك")); }
        });
    }
    private void copyAssetTree(String assetPath,File dest) throws Exception {
        String[] children=getAssets().list(assetPath);
        if(children==null || children.length==0){ dest.getParentFile().mkdirs(); try(InputStream in=getAssets().open(assetPath); OutputStream out=new FileOutputStream(dest)){ byte[] b=new byte[8192]; int n; while((n=in.read(b))>0)out.write(b,0,n); } return; }
        dest.mkdirs(); for(String child:children) copyAssetTree(assetPath+"/"+child,new File(dest,child));
    }
    private void append(String s) { handler.post(() -> log.append("\n"+s)); }
    private void startProtection() {
        if(selectedUri==null){ status.setText("اختر ملفاً أولاً"); return; }
        protectButton.setEnabled(false); saveButton.setEnabled(false); progress.setVisibility(View.VISIBLE); status.setText("جارٍ تنفيذ الحماية…"); log.setText("بدء محرك DPT…");
        worker.execute(() -> {
            try {
                File input=new File(getCacheDir(),"input_"+System.currentTimeMillis()+extensionFor(selected.getText().toString()));
                try(InputStream in=getContentResolver().openInputStream(selectedUri); OutputStream out=new FileOutputStream(input)){ if(in==null) throw new Exception("تعذر قراءة الملف"); byte[] b=new byte[16384]; int n; while((n=in.read(b))>0)out.write(b,0,n); }
                File outputDir=new File(getFilesDir(),"protected"); outputDir.mkdirs();
                String outName=input.getName().replaceAll("\\.apk$","_protected.apk");
                File expected=new File(outputDir,outName); if(expected.exists()) expected.delete();
                PrintStream old=System.out;
                try { System.setOut(new PrintStream(new java.io.OutputStream(){ @Override public void write(int b){} @Override public void write(byte[] b,int off,int len){ String line=new String(b,off,len); append(line.trim()); } },true,"UTF-8"));
                    Dpt.run(new String[]{"-f",input.getAbsolutePath(),"-o",expected.getAbsolutePath()});
                } finally { System.setOut(old); }
                if(!expected.exists()) throw new Exception("لم ينتج المحرك ملفاً. راجع السجل؛ قد يكون هناك خطأ أو صيغة غير مدعومة.");
                resultFile=expected; handler.post(() -> { status.setText("اكتملت الحماية بنجاح"); saveButton.setEnabled(true); protectButton.setEnabled(true); progress.setVisibility(View.GONE); });
            } catch(Exception e){ append("ERROR: "+e); handler.post(() -> { status.setText("فشلت عملية الحماية — راجع السجل"); protectButton.setEnabled(true); progress.setVisibility(View.GONE); }); }
        });
    }
    private String extensionFor(String name){ return ".apk"; }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){ super.onActivityResult(requestCode,resultCode,data); if(resultCode!=RESULT_OK||data==null||data.getData()==null)return;
        if(requestCode==PICK_APK){ selectedUri=data.getData(); getContentResolver().takePersistableUriPermission(selectedUri,Intent.FLAG_GRANT_READ_URI_PERMISSION); String name=selectedUri.getLastPathSegment(); selected.setText(name==null?"تم اختيار الملف":name); status.setText("تم اختيار الملف — جاهز للحماية"); }
        else if(requestCode==SAVE_APK && resultFile!=null){ try(InputStream in=new FileInputStream(resultFile); OutputStream out=getContentResolver().openOutputStream(data.getData())){ byte[] b=new byte[16384]; int n; while((n=in.read(b))>0)out.write(b,0,n); status.setText("تم حفظ الملف المحمي"); } catch(Exception e){ status.setText("تعذر حفظ الملف: "+e.getMessage()); } }
    }
    @Override protected void onDestroy(){ super.onDestroy(); worker.shutdown(); }
}
