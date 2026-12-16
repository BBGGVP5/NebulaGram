package app.nebulagram.ui;

import android.app.Activity;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BottomSheet;
import static org.telegram.messenger.AndroidUtilities.dp;
import static app.nebulagram.ui.NebulaText.text;

/** Explains the actual request. Only the affirmative action invokes Android's permission UI. */
public final class NebulaAccess {
    private NebulaAccess() {}
    public static void gallery(Activity activity, Runnable request) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        BottomSheet panel = new BottomSheet(activity, false);
        panel.setBackgroundColor(Color.BLACK);
        panel.setCustomView(content(activity,true,false,()->{
            panel.dismiss();
            if (!activity.isFinishing() && !activity.isDestroyed()) request.run();
        },panel::dismiss));
        panel.show();
    }

    private static TextView label(Context c,CharSequence value,int size,int color,boolean bold) {
        TextView t = new TextView(c);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if(bold)t.setTypeface(org.telegram.messenger.AndroidUtilities.bold());
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(6),dp(6),dp(6),dp(6));
        return t;
    }
    public static View content(Context c, boolean photos, boolean settings, Runnable allow, Runnable later) {
        int accent = photos ? 0xfff82775 : 0xffff2447;
        ScrollView scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackgroundColor(Color.BLACK);
        scroll.setFillViewport(true);
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(20),dp(6),dp(20),dp(12));
        scroll.addView(box);
        FrameLayout hero = new FrameLayout(c);
        TextView skip=label(c,text("Пропустить","Skip"),15,0xffdddde3,false);
        skip.setOnClickListener(v -> later.run());
        View halo = new View(c);
        GradientDrawable light = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{accent,accent & 0x55ffffff,accent & 0x00ffffff});
        light.setGradientType(GradientDrawable.RADIAL_GRADIENT);light.setGradientRadius(dp(86));
        halo.setBackground(light);
        hero.addView(halo,new FrameLayout.LayoutParams(dp(176),dp(176),Gravity.CENTER));
        ImageView mark = new ImageView(c);
        mark.setImageResource(photos?R.drawable.msg_photos:R.drawable.msg_notifications);
        mark.setColorFilter(0xffffebf1);mark.setPadding(dp(23),dp(23),dp(23),dp(23));
        mark.setBackground(NebulaLens.control((accent & 0xffffff)|0x80000000,44));
        hero.addView(mark,new FrameLayout.LayoutParams(dp(88),dp(88),Gravity.CENTER));
        hero.addView(skip,new FrameLayout.LayoutParams(-2,dp(48),Gravity.TOP|Gravity.END));
        box.addView(hero,new LinearLayout.LayoutParams(-1,dp(172)));
        if (!NebulaShapeProgress.reducedMotion()) {
            mark.setScaleX(.64f);mark.setScaleY(.64f);mark.animate().scaleX(1).scaleY(1).setDuration(460)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.3f)).start();
            halo.setAlpha(0f);halo.animate().alpha(.8f).setDuration(540).start();
        }
        box.addView(label(c,photos?text("Ваши фото под рукой","Your photos at hand"):text("Не пропускайте сообщения","Stay up to date"),26,Color.WHITE,true));
        LinearLayout notes = new LinearLayout(c);notes.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable card=new GradientDrawable();card.setColor(0xff19191b);card.setCornerRadius(dp(20));notes.setBackground(card);
        notes.setPadding(dp(15),dp(12),dp(15),dp(12));
        String[] headings={text("Зачем","Why"),text("Когда используется","When"),text("Вы управляете доступом","Your choice")};
        String[] copy=photos?new String[]{text("Выбирайте фото и видео прямо в меню вложений.","Pick photos and videos in the attachment menu."),
            text("При открытии галереи и подготовке вложений.","When opening the gallery and preparing attachments."),
            text("Вы сами выбираете, что отправить. Изменить доступ можно в настройках Android.","You choose what to send. Change access in Android settings.")}
            :new String[]{text("Узнавайте о сообщениях и звонках, когда чат закрыт.","Get notified about messages and calls outside the chat."),
            text("Когда приходит сообщение или вам звонят.","When you receive a message or a call."),
            text("Звуки, предпросмотр и уведомления для каждого чата можно настроить отдельно.","Change sounds, previews and notifications for each chat.")};
        for(int i=0;i<3;i++) {
            TextView h=label(c,headings[i],12,0xffbcbcc4,false);h.setGravity(Gravity.START);
            notes.addView(h);
            TextView line=label(c,copy[i],15,Color.WHITE,false);line.setGravity(Gravity.START);
            line.setPadding(dp(6),0,dp(6),dp(8));notes.addView(line);
        }
        box.addView(notes,new LinearLayout.LayoutParams(-1,-2));
        box.addView(new View(c),new LinearLayout.LayoutParams(-1,0,1f));
        TextView yes=label(c,settings?text("Открыть настройки","Open settings"):text("Разрешить","Allow"),17,Color.WHITE,true);
        GradientDrawable capsule=new GradientDrawable();capsule.setColor(photos?0xffd41458:0xffdc1239);capsule.setCornerRadius(dp(30));
        yes.setBackground(capsule);yes.setMinHeight(dp(54));
        yes.setOnClickListener(v->{v.setEnabled(false);allow.run();});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(24);
        box.addView(yes,lp);
        TextView no=label(c,text("Не сейчас","Not now"),15,0xffc7c7cb,false);
        no.setMinHeight(dp(48));no.setOnClickListener(v->later.run());
        box.addView(no,new LinearLayout.LayoutParams(-1,-2));
        return scroll;
    }
}
