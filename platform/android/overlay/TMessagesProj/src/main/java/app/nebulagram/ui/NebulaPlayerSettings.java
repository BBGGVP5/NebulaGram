package app.nebulagram.ui;

import android.content.Context;
import android.graphics.*;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.audioinfo.AudioInfo;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import static org.telegram.messenger.AndroidUtilities.dp;
import static app.nebulagram.ui.NebulaText.text;
import static app.nebulagram.ui.NebulaPlayerOption.*;

final class NebulaPlayerSettings extends BaseFragment {
    static final int MINI_PAGE = 0, FULL_PAGE = 1, GESTURES = 2;
    private final int page;
    private Preview preview;
    private NebulaRow enable;
    NebulaPlayerSettings(int page) { this.page = page; }

    @Override public View createView(Context c) {
        String title = page == MINI_PAGE ? text("Мини-плеер","Mini player")
            : page == FULL_PAGE ? text("Плеер","Player") : text("Жесты","Gestures");
        NebulaFormUi.bar(this, actionBar, c, title);
        LinearLayout column = NebulaFormUi.column(c);
        if (page == MINI_PAGE) {
            NebulaCard card = new NebulaCard(c);
            enable = toggle(c, text("Мини-плеер в чатах","Chat mini player"), "mini_enabled", miniEnabled());
            card.add(enable);
            card.addView(NebulaMiniPlayer.preview(c,null,0), new LinearLayout.LayoutParams(-1, dp(64)));
            column.addView(card);
            column.addView(NebulaCard.header(c, MINI.title()));
            column.addView(new NebulaChoiceGrid(c, MINI.choices(), MINI.get(), 2, 98,
                i -> NebulaMiniPlayer.preview(c, MINI, i), i -> {
                    MINI.set(i);
                    NebulaMediaPreferences.set("mini_enabled", true); enable.checked(true);
                }));
            NebulaCard options = new NebulaCard(c);
            for (NebulaPlayerOption key : new NebulaPlayerOption[]{BACK,ART,EDGE,PROGRESS}) {
                NebulaRow row = new NebulaRow(c).title(key.title()).value(key.choices()[key.get()]).trailing(NebulaRow.TRAIL_CHEVRON);
                row.withClick(v -> sheet(c, key, row));
                options.add(row);
            }
            NebulaFormUi.group(column, text("Параметры","Options"), options);
        } else if (page == FULL_PAGE) {
            preview = new Preview(c, null, 0);
            column.addView(preview, new LinearLayout.LayoutParams(-1,dp(181)));
            enable = new NebulaRow(c).title(text("Сейчас играет","Now playing"))
                .subtitle(text("Полноэкранный плеер NebulaGram","Full-screen NebulaGram player"), false)
                .trailing(NebulaRow.TRAIL_SWITCH)
                .checked(NebulaMediaPreferences.expressivePlayer() && NebulaMediaPreferences.playerStyle()==3);
            enable.withClick(v -> {
                boolean on = enable.toggleChecked();
                if (on) NebulaMediaPreferences.setPlayerStyle(3);
                NebulaMediaPreferences.set("expressive_player", on);
            });
            column.addView(new NebulaCard(c).add(enable));
            for (NebulaPlayerOption key : new NebulaPlayerOption[]{COVER, WALL, TITLE, QUEUE, PLAY}) {
                column.addView(NebulaCard.header(c,key.title()));
                column.addView(new NebulaChoiceGrid(c,key.choices(),key.get(),key.choices().length,82,
                    i -> new Preview(c,key,i), i -> { key.set(i); activate(); }));
            }
            String[] seek = {text("Прямая","Classic"),text("Волна","Wave"),text("Тонкая","Thin"),text("Зыбь","Ripple")};
            column.addView(NebulaCard.header(c,text("Ползунок","Seek bar")));
            column.addView(new NebulaChoiceGrid(c, seek, NebulaMediaPreferences.prefs().getInt("seek_style",1), 2, 58, i -> {
                NebulaWaveSeekBar bar = new NebulaWaveSeekBar(c);
                bar.configure(i,22); bar.setColors(NebulaSettingsStyle.accent(c),NebulaTheme.stateLayer(NebulaTheme.of(c).onSurface(),.18f));
                bar.setProgress(.52f); bar.setEnabled(false); return bar;
            }, i -> { NebulaMediaPreferences.prefs().edit().putInt("seek_style",i).apply(); activate(); }));
            column.addView(new NebulaCard(c).add(toggle(c, text("Обложка в обложке","Inset artwork"),"cover_in_cover",
                NebulaMediaPreferences.prefs().getBoolean("cover_in_cover",false))));
        } else {
            gestureGroup(column, text("Мини-плеер","Mini player"), MINI_LEFT, MINI_RIGHT);
            gestureGroup(column, text("Полноэкранный плеер","Full-screen player"), FULL_LEFT, FULL_RIGHT);
            gestureGroup(column, text("Обложка","Artwork"), DOUBLE);
            column.addView(NebulaFormUi.note(c,text("Лайки сохраняются только на этом устройстве.","Likes are saved on this device.")));
        }
        return fragmentView = NebulaSettingsLayout.wrap(c,actionBar,NebulaFormUi.scroll(c,column));
    }
    private void activate() {
        NebulaMediaPreferences.setPlayerStyle(3);
        NebulaMediaPreferences.set("expressive_player",true);
        enable.checked(true); preview.invalidate();
    }
    private NebulaRow toggle(Context c,String title,String key,boolean checked) {
        return new NebulaRow(c).title(title).trailing(NebulaRow.TRAIL_SWITCH).checked(checked).withClick(v -> {
            NebulaMediaPreferences.set(key,((NebulaRow)v).toggleChecked());
            if (page == FULL_PAGE) activate();
        });
    }
    private void gestureGroup(LinearLayout column,String title,NebulaPlayerOption... keys) {
        Context c = column.getContext();
        NebulaCard card = new NebulaCard(c);
        for (int i=0;i<keys.length;i++) {
            NebulaPlayerOption key = keys[i];
            String label = key == DOUBLE ? text("Двойное касание","Double tap")
                : i==0 ? text("Свайп влево","Swipe left") : text("Свайп вправо","Swipe right");
            String[] labels = key.choices();
            NebulaRow row = new NebulaRow(c).title(label).value(labels[key.get()]).trailing(NebulaRow.TRAIL_CHEVRON);
            row.withClick(v -> showDialog(new NebulaDialog.Builder(c).setTitle(label).setSelectedIndex(key.get())
                .setItems(labels, (dialog, index) -> { key.set(index); row.value(labels[index]); }).create()));
            card.add(row);
        }
        NebulaFormUi.group(column,title,card);
    }

    private void sheet(Context c, NebulaPlayerOption key, NebulaRow row) {
        LinearLayout list = NebulaFormUi.column(c);
        ScrollView scroll = NebulaFormUi.scroll(c,list);
        BottomSheet sheet = new BottomSheet.Builder(c).setCustomView(scroll).create();
        LinearLayout heading = new LinearLayout(c);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(NebulaCard.header(c,key.title()),new LinearLayout.LayoutParams(0,-2,1));
        TextView close = new TextView(c);
        close.setText("×"); close.setGravity(Gravity.CENTER); close.setTextSize(25);
        close.setTextColor(NebulaTheme.of(c).onSurfaceVariant());
        close.setContentDescription(text("Закрыть","Close")); close.setOnClickListener(v -> sheet.dismiss());
        heading.addView(close,dp(44),dp(44));
        list.addView(heading);
        String[] names = key.choices();
        for (int i=0;i<names.length;i++) {
            final int index=i;
            boolean selected = i==key.get();
            LinearLayout panel = new LinearLayout(c);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setBackground(NebulaChoiceGrid.panel(c,selected,16));
            panel.setPadding(dp(9),dp(10),dp(9),dp(8));
            panel.setFocusable(true); panel.setSelected(selected); panel.setContentDescription(names[i]);
            TextView label = new TextView(c);
            label.setTypeface(AndroidUtilities.bold()); label.setTextSize(15);
            label.setText((selected ? "✓  " : "")+names[i]);
            label.setTextColor(selected ? NebulaSettingsStyle.accent(c) : NebulaTheme.of(c).onSurface());
            label.setPadding(dp(5),0,dp(5),dp(6)); panel.addView(label);
            NebulaMiniPlayer player = NebulaMiniPlayer.preview(c, key, i);
            player.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            panel.addView(player,new LinearLayout.LayoutParams(-1,dp(54)));
            panel.setOnClickListener(v -> {
                key.set(index); row.value(names[index]); NebulaHaptics.tick(v); sheet.dismiss();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2); lp.topMargin=dp(9);
            list.addView(panel,lp);
        }
        showDialog(sheet);
    }

    private static final class Preview extends View {
        private final NebulaPlayerOption option;
        private final int value;
        private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Path path = new Path();
        Preview(Context c,NebulaPlayerOption key,int i) {
            super(c); option=key; value=i;
        }
        private void box(Canvas c,float x,float y,float w,float h,float r,int color) {
            paint.setColor(color); c.drawRoundRect(x,y,x+w,y+h,r,r,paint);
        }
        private void play(Canvas c,float x,float y,float r,int style,int color,int bg) {
            if (style!=2) box(c,x-r,y-r,2*r,2*r,style==0?r:r*.44f,color);
            paint.setColor(style==2?color:bg); r*=.52f;
            path.rewind(); path.moveTo(x-r*.65f,y-r); path.lineTo(x+r,y); path.lineTo(x-r*.65f,y+r); path.close();
            c.drawPath(path,paint);
        }
        @Override protected void onDraw(Canvas c) {
            float w=getWidth(), h=getHeight();
            int color=NebulaSettingsStyle.accent(getContext()), fg=NebulaTheme.of(getContext()).onSurface();
            int bg=NebulaSettingsStyle.cardFillColor(getContext());
            if (option!=null) {
                c.translate(w*.5f,h*.58f); float scale=Math.min(w/82f,h/88f); c.scale(scale,scale);
                if (option==PLAY) { play(c,0,0,17,value,color,bg); return; }
                if (option==TITLE) {
                    for (int i=0;i<2;i++) {
                        int width=i==0?46:27;
                        box(c,-23+(46-width)*value*.5f,i*9-6,width,4,2,i==0?color:fg);
                    }
                    return;
                }
                if (option==QUEUE) {
                    for(int i=0;i<=value;i++) {
                        int y=15*i-6-8*value;
                        box(c,-27,y,54,12,6,NebulaTheme.stateLayer(fg,.14f));
                        box(c,-24,y+2,8,8,3,color); box(c,-12,y+4,32,3,2,fg);
                    }
                    return;
                }
                int tint=option==WALL && value==2?bg:NebulaExpressive.blendOpaque(bg,color,.22f);
                box(c,-19,-25,38,50,8,tint);
                if (option==WALL && value!=2) {
                    paint.setShader(new LinearGradient(-19,-24,value==3?19:-19,24,
                        value==1?0xffbe8059:color,0xff15202d,Shader.TileMode.CLAMP));
                    box(c,-19,-25,38,50,8,tint);paint.setShader(null);
                }
                float side=option==COVER && value==2?36:24;
                box(c,-side/2,-21,side,side,option==COVER && value==1?12:5,color);
                if (option==COVER && value==1) box(c,-4,-13,8,8,4,bg);
                box(c,-10,16,20,2,1,fg);
                return;
            }
            int style=COVER.get(), wall=WALL.get(), align=TITLE.get();
            AudioInfo info=MediaController.getInstance().getAudioInfo();
            Bitmap b=info==null?null:info.getCover();
            MessageObject current=MediaController.getInstance().getPlayingMessageObject();
            boolean live=current!=null && current.isMusic();
            if (!live || b!=null && b.isRecycled()) b=null;
            int base=wall==2 ? 0xff29343c : NebulaExpressive.blendOpaque(0xff182537,color,.39f);
            paint.setShader(new LinearGradient(0,0,wall==3?w:0,h,base,0xff101924,Shader.TileMode.CLAMP));
            box(c,0,0,w,h,dp(18),base); paint.setShader(null);
            if(wall==1 && b!=null) {
                path.rewind(); path.addRoundRect(0,0,w,h,dp(18),dp(18),Path.Direction.CW);
                int save=c.save(); c.clipPath(path); paint.setAlpha(72);
                c.drawBitmap(b,null,new RectF(0,0,w,h),paint);c.restoreToCount(save);
            }
            float side=dp(style==2?58:46), y=dp(7);
            RectF art=new RectF((w-side)/2,y,(w+side)/2,y+side);
            float r=style==1?side/2:dp(8);
            path.rewind(); path.addRoundRect(art,r,r,Path.Direction.CW);
            paint.setColor(color); c.drawPath(path,paint);
            if (b!=null) { int save=c.save();c.clipPath(path);c.drawBitmap(b,null,art,paint);c.restoreToCount(save); }
            if (style==1) box(c,w/2-dp(4),art.centerY()-dp(4),dp(8),dp(8),dp(4),Color.BLACK);
            paint.setColor(Color.WHITE);
            paint.setTextAlign(align==1?Paint.Align.CENTER:align==0?Paint.Align.LEFT:Paint.Align.RIGHT);
            float x=align==1?w/2:align==0?dp(15):w-dp(15);
            paint.setTextSize(dp(14)); paint.setTypeface(AndroidUtilities.bold());
            c.drawText(TextUtils.ellipsize(live?current.getMusicTitle():text("Название трека","Track title"),paint,w-dp(32),TextUtils.TruncateAt.END).toString(),x,dp(82),paint);
            paint.setTextSize(dp(11)); paint.setTypeface(Typeface.DEFAULT);
            c.drawText(TextUtils.ellipsize(live?current.getMusicAuthor():text("Исполнитель","Artist"),paint,w-dp(32),TextUtils.TruncateAt.END).toString(),x,dp(97),paint);
            box(c,dp(24),dp(108),w-dp(48),dp(4),dp(2),0x38ffffff);
            box(c,dp(24),dp(108),(w-dp(48))*(live?current.audioProgress:.5f),dp(4),dp(2),color);
            for (int i=0;i<=QUEUE.get();i++) box(c,w/2-dp(24),dp(119+6*i),dp(48),dp(5),dp(3),0x65ffffff);
            play(c,w/2,dp(152),dp(17),PLAY.get(),Color.WHITE,0xff101924);
            play(c,w/2+dp(42),dp(152),dp(11),2,Color.WHITE,bg);
            c.scale(-1,1,w*.5f,0); play(c,w/2+dp(42),dp(152),dp(11),2,Color.WHITE,bg);
        }
    }
}
