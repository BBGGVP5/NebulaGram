package app.nebulagram.ui;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.os.*;
import android.view.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.telegram.messenger.AndroidUtilities.dp;
import static app.nebulagram.ui.NebulaText.text;

/** Select contiguous timed lines, audition locally, then share only on explicit action. */
final class NebulaSongClip extends Dialog {
    private final MessageObject song;
    private final File source;
    private final NebulaLrc lyrics;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final AtomicBoolean cancelled = new AtomicBoolean();
    private final TextView header, subtitle, listen, export;
    private final VideoView video;
    private final ListView list;
    private final Stars stars;
    private final Bitmap artwork;
    private MediaPlayer preview;
    private File result;
    private int first = -1, last;
    private long start, end;
    private boolean rendering;

    private static boolean restricted(MessageObject m) {
        return m == null || m.messageOwner == null || m.messageOwner.noforwards || m.isSecretMedia()
            || m.isEphemeralAndNotWelcome() || DialogObject.isEncryptedDialog(m.getDialogId())
            || MessagesController.getInstance(m.currentAccount).isPeerNoForwards(m.getDialogId());
    }

    static void open(Context c, MessageObject m, NebulaLrc lyrics, Bitmap cover) {
        if (Build.VERSION.SDK_INT < 23 || restricted(m)) {
            Toast.makeText(c,text("Экспорт недоступен для этого трека", "Export unavailable for this track"),Toast.LENGTH_LONG).show();
            return;
        }
        if (lyrics == null || !lyrics.synced || lyrics.lines.isEmpty()) {
            Toast.makeText(c,text("Для клипа нужен текст с таймкодами", "Clips require timed lyrics"),Toast.LENGTH_LONG).show();
            return;
        }
        File file = new File(m.messageOwner.attachPath == null ? "" : m.messageOwner.attachPath);
        if (!file.isFile()) file = FileLoader.getInstance(m.currentAccount).getPathToMessage(m.messageOwner);
        if (file == null || !file.isFile() || !file.canRead()) {
            Toast.makeText(c,text("Сначала скачайте трек", "Download this track first"),Toast.LENGTH_LONG).show();
            return;
        }
        new NebulaSongClip(c,m,file,lyrics,cover).show();
    }

    private NebulaSongClip(Context c, MessageObject m, File file, NebulaLrc lrc, Bitmap cover) {
        super(c,android.R.style.Theme_Material_NoActionBar);
        song=m; source=file; lyrics=lrc;
        Bitmap tiny = null;
        if (cover != null && !cover.isRecycled()) {
            try {
                tiny=Bitmap.createBitmap(12,21,Bitmap.Config.ARGB_8888);
                new Canvas(tiny).drawBitmap(cover,null,new Rect(-5,0,16,21),new Paint(Paint.FILTER_BITMAP_FLAG));
            } catch (RuntimeException ignored) { tiny=null; }
        }
        artwork=tiny;
        LinearLayout body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff241f37,0xff0f1018,0xff131d31}));
        body.setPadding(dp(20),dp(12),dp(20),dp(18));
        header = label(text("Выберите строки","Choose lines"),24);
        header.setOnClickListener(v -> dismiss());
        header.setText("‹   "+header.getText());
        body.addView(header,-1,dp(54));
        subtitle = label(text("Начало и конец фрагмента  ·  до 30 с","Start and end lines  ·  up to 30 s"),15);
        subtitle.setTextColor(0xffc7bee0);
        body.addView(subtitle,-1,dp(48));
        list = new ListView(c);
        list.setDivider(null);
        list.setAdapter(new BaseAdapter(){
            public int getCount(){ return lyrics.lines.size(); }
            public Object getItem(int i){ return lyrics.lines.get(i); }
            public long getItemId(int i){ return i; }
            public View getView(int i,View recycled,ViewGroup parent){
                TextView row=recycled == null ? label("",21) : (TextView)recycled;
                row.setPadding(dp(14),dp(13),dp(14),dp(13));
                row.setText(lyrics.lines.get(i).text);
                row.setMinHeight(dp(52));
                boolean selected=first>=0 && i>=first && i<=last;
                row.setTextColor(selected?Color.WHITE:0xffb3afbf);
                row.setBackground(selected?pill(0x444c9cff,14):null);
                row.setSelected(selected);
                return row;
            }
        });
        list.setOnItemClickListener((parent,v,i,id) -> select(i));
        list.setSelection(Math.max(0,lyrics.index(m.audioProgressSec*1000L)-1));
        body.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        stars=new Stars(c);
        stars.setVisibility(View.GONE);
        body.addView(stars,new LinearLayout.LayoutParams(-1,0,1));
        video=new VideoView(c);
        video.setVisibility(View.GONE);
        body.addView(video,new LinearLayout.LayoutParams(-1,0,1));
        listen=button(body,text("Послушать","Listen"),0x33ffffff);
        listen.setOnClickListener(v -> { if(preview!=null) stopPreview(); else play(); });
        export=button(body,text("Создать клип","Create clip"),0xff537ee4);
        export.setOnClickListener(v -> {
            if(rendering) dismiss();
            else if(result!=null) share();
            else render();
        });
        listen.setEnabled(false); export.setEnabled(false);
        listen.setAlpha(.45f); export.setAlpha(.45f);
        setContentView(body);
    }

    private TextView label(String name, int size) {
        TextView v=new TextView(getContext());
        v.setText(name); v.setTextSize(size); v.setTextColor(Color.WHITE);
        v.setGravity(Gravity.CENTER_VERTICAL); v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }
    private GradientDrawable pill(int color,int radius) {
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(color); bg.setCornerRadius(dp(radius)); return bg;
    }
    private TextView button(LinearLayout body,String name,int color) {
        TextView v=label(name,17);
        v.setBackground(pill(color,26)); v.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(52));
        lp.topMargin=dp(10); body.addView(v,lp); return v;
    }
    private void select(int i) {
        stopPreview();
        int a=first<0 || first!=last ? i : Math.min(i,first);
        int b=first<0 || first!=last ? i : Math.max(i,last);
        long from=Math.max(0,lyrics.lines.get(a).time);
        long until=Math.min((long)(song.getDuration()*1000),b+1<lyrics.lines.size()?lyrics.lines.get(b+1).time:lyrics.lines.get(b).time+6000);
        if(until-from>30000 || until-from<300) {
            Toast.makeText(getContext(),text("Выберите от 0,3 до 30 секунд","Choose 0.3 to 30 seconds"),Toast.LENGTH_SHORT).show();
            return;
        }
        first=a; last=b; start=from; end=until;
        list.invalidateViews();
        subtitle.setText(String.format(java.util.Locale.getDefault(),"%.1f – %.1f   ·   %.1f %s",start/1000f,end/1000f,(end-start)/1000f,text("с","s")));
        listen.setEnabled(true); export.setEnabled(true);
        listen.setAlpha(1); export.setAlpha(1);
    }
    private final Runnable halt=this::stopPreview;
    private void stopPreview() {
        ui.removeCallbacks(halt);
        if(preview!=null) { preview.release(); preview=null; }
        listen.setText(text("Послушать","Listen"));
    }
    private void play() {
        try {
            MediaController media=MediaController.getInstance();
            if (media.getPlayingMessageObject()!=null && !media.isMessagePaused()) media.pauseMessage(media.getPlayingMessageObject());
            preview=new MediaPlayer();
            preview.setDataSource(source.getAbsolutePath());
            preview.setOnPreparedListener(p->{ if(preview==p) p.seekTo((int)start); });
            preview.setOnSeekCompleteListener(p->{
                if(preview!=p) return;
                p.start(); ui.postDelayed(halt,end-start);
            });
            preview.setOnCompletionListener(p->{ if(preview==p) stopPreview(); });
            preview.setOnErrorListener((p,what,extra)->{ if(preview==p) stopPreview(); return true; });
            preview.prepareAsync();
            listen.setText(text("Остановить","Stop"));
        } catch(Exception error) { stopPreview(); }
    }
    private void render() {
        stopPreview();
        if (restricted(song)) { dismiss(); return; }
        rendering=true;
        header.setText(text("‹   Создание клипа","‹   Rendering clip"));
        listen.setVisibility(View.GONE); list.setVisibility(View.GONE);
        stars.setVisibility(View.VISIBLE);
        subtitle.setText(text("Создаём клип  ·  0%","Rendering  ·  0%"));
        export.setText(text("Отменить","Cancel"));
        new Thread(()->{
            File target=null;
            try {
                target=File.createTempFile("nebula_clip_",".mp4",AndroidUtilities.getCacheDir());
                new NebulaClipEncoder(cancelled,p->ui.post(()->{
                    if(!cancelled.get()) subtitle.setText(text("Создаём клип  ·  ","Rendering  ·  ")+p+"%");
                })).render(source,target,lyrics,start,end,artwork);
                File complete=target;
                ui.post(()->{
                    if(cancelled.get()) { complete.delete(); return; }
                    result=complete;
                    header.setText(text("‹   Просмотр","‹   Preview"));
                    video.setVisibility(View.VISIBLE);
                    video.setOnPreparedListener(p->{ p.setLooping(true); video.start(); });
                    video.setOnClickListener(v->{ if(video.isPlaying()) video.pause(); else video.start(); });
                    MediaController media=MediaController.getInstance();
                    if(media.getPlayingMessageObject()!=null && !media.isMessagePaused()) media.pauseMessage(media.getPlayingMessageObject());
                    video.setVideoPath(complete.getAbsolutePath());
                    rendering=false;
                    stars.setVisibility(View.GONE);
                    subtitle.setText(text("Клип готов","Clip ready"));
                    export.setText(text("Поделиться","Share"));
                });
            } catch(Exception ex) {
                if(target!=null) target.delete();
                if(cancelled.get()) return;
                ui.post(()->{
                    if(cancelled.get()) return;
                    rendering=false;
                    header.setText(text("‹   Выберите строки","‹   Choose lines"));
                    stars.setVisibility(View.GONE); list.setVisibility(View.VISIBLE); listen.setVisibility(View.VISIBLE);
                    subtitle.setText(text("Не удалось создать клип. Попробуйте другой трек.","Could not export. Try a different track."));
                    export.setText(text("Повторить","Retry"));
                });
            }
        },"NebulaClip").start();
    }
    private void share() {
        if(restricted(song)) { dismiss(); return; }
        try {
            Intent intent=new Intent(Intent.ACTION_SEND).setType("video/mp4")
                .putExtra(Intent.EXTRA_STREAM,FileProvider.getUriForFile(getContext(),ApplicationLoader.getApplicationId()+".provider",result))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            getContext().startActivity(Intent.createChooser(intent,null));
            result=null;
            dismiss();
        } catch(RuntimeException e) {
            subtitle.setText(text("Не удалось открыть меню отправки","Unable to open share menu"));
        }
    }
    @Override protected void onStop() {
        cancelled.set(true);
        video.stopPlayback();
        stopPreview();
        if(result!=null) result.delete();
        super.onStop();
    }

    private static final class Stars extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final java.util.Random random=new java.util.Random();
        private int score;
        private float x,y;
        Stars(Context c){
            super(c);
            paint.setTextAlign(Paint.Align.CENTER);
            setContentDescription(text("Ловите звёзды","Catch the stars"));
            setOnClickListener(v->{ score++; move(); });
        }
        private void move() {
            x=getWidth()*(.13f+random.nextFloat()*.74f);
            y=getHeight()*(.3f+random.nextFloat()*.55f);
            invalidate();
        }
        @Override protected void onSizeChanged(int w,int h,int ow,int oh){ move(); }
        @Override protected void onDraw(Canvas c) {
            paint.setColor(Color.WHITE); paint.setTextSize(dp(17));
            c.drawText(text("Ловите звёзды  ·  ","Catch stars  ·  ")+score,getWidth()/2f,dp(36),paint);
            paint.setTextSize(dp(48)); paint.setColor(0xffffdf93);
            c.drawText("✦",x,y+dp(16),paint);
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            if(event.getAction()==MotionEvent.ACTION_DOWN && Math.hypot(event.getX()-x,event.getY()-y)>dp(38)) return false;
            return super.onTouchEvent(event);
        }
    }
}
