package app.nebulagram.ui;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;

public final class NebulaGlassSettings {
    private NebulaGlassSettings() { }
    public static void add(LinearLayout parent) {
        Context c=parent.getContext();
        parent.addView(NebulaCard.header(c, NebulaText.text("Превью", "Preview")));
        NebulaCard card=new NebulaCard(c);
        NebulaExpand details=new NebulaExpand(c, false);
        NebulaExpand customValues=new NebulaExpand(c, NebulaGlass.custom());
        final boolean[] showDetails = {false};
        NebulaGlassPreview preview=new NebulaGlassPreview(c);
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(-1, dp(176));
        previewParams.setMargins(dp(12), dp(12), dp(12), dp(4));
        parent.addView(preview, previewParams);
        TextView previewHint = new TextView(c);
        previewHint.setText(NebulaText.text("Двигайте стекло по превью.", "Drag the glass across the preview."));
        previewHint.setTextSize(13); previewHint.setTextColor(NebulaTheme.of(c).onSurfaceVariant());
        previewHint.setPadding(dp(18),dp(8),dp(18),dp(12));parent.addView(previewHint);
        SeekBar transparency = slider(customValues,NebulaText.text("Прозрачность", "Transparency"),Math.round(75-NebulaGlass.value("opacity",63)*.75f),75,n->{NebulaGlass.setValue("opacity",Math.round((75-n)/.75f));preview.invalidate();});
        SeekBar blurAmount = slider(customValues,NebulaText.text("Размытие", "Blur"),NebulaGlass.value("blur",40),n->{NebulaGlass.setValue("blur",n);preview.invalidate();});
        SeekBar refraction = slider(customValues,NebulaText.text("Преломление", "Refraction"),NebulaGlass.value("refraction",68),n->{NebulaGlass.setValue("refraction",n);preview.invalidate();});
        SeekBar[] depthControl = new SeekBar[1];
        NebulaRow depthToggle = NebulaExtras.toggle(c,R.drawable.msg_customize,
                NebulaText.text("Объём и тень", "Depth and shadow"),null,
                NebulaGlass.depthEnabled(),v->{NebulaGlass.depthEnabled(v);if(depthControl[0]!=null)depthControl[0].setEnabled(v);preview.invalidate();});
        customValues.addView(depthToggle);
        SeekBar depth = slider(customValues,NebulaText.text("Глубина", "Depth"),NebulaGlass.value("depth",35),n->{NebulaGlass.setValue("depth",n);preview.invalidate();});
        depthControl[0] = depth;
        depth.setEnabled(NebulaGlass.depthEnabled());
        TextView refractionHint = new TextView(c);
        refractionHint.setText(NebulaText.text("0% — без искажения текста у краёв.", "0% turns off edge refraction."));
        refractionHint.setTextSize(13); refractionHint.setTextColor(NebulaTheme.of(c).onSurfaceVariant());
        refractionHint.setPadding(dp(18),0,dp(18),dp(12));customValues.addView(refractionHint);
        NebulaRow highlights = NebulaExtras.toggle(c,R.drawable.msg_customize,NebulaText.text("Блики", "Highlights"),null,
            NebulaAppearance.glassHighlights(),v->{NebulaAppearance.setGlassHighlights(v);preview.invalidate();});
        customValues.addView(highlights);
        NebulaRow customize = NebulaExtras.toggle(c,R.drawable.msg_customize,NebulaText.text("Настроить стекло", "Customize glass"),null,
            NebulaGlass.custom(),v->{NebulaGlass.custom(v);customValues.expand(v);preview.invalidate();});
        details.addView(customize);
        details.addView(customValues);
        card.add(new NebulaRow(c).icon(R.drawable.msg_customize)
            .title(NebulaText.text("Стиль стекла", "Glass style"))
            .subtitle(NebulaText.text("Сбалансированный, прозрачный, матовый", "Balanced, clear, frosted"), false)
            .trailing(NebulaRow.TRAIL_CHEVRON)
            .withClick(v -> new NebulaDialog.Builder(c)
                .setTitle(NebulaText.text("Стиль стекла", "Glass style"))
                .setItems(new String[]{NebulaText.text("Сбалансированный", "Balanced"),
                    NebulaText.text("Прозрачный", "Clear"), NebulaText.text("Матовый", "Frosted")}, (dialog, which) -> {
                    NebulaGlass.preset(which);
                    customize.checked(true); highlights.checked(true); depthToggle.checked(true);
                    depth.setEnabled(true); customValues.expand(true);
                    transparency.setProgress(Math.round(75 - NebulaGlass.value("opacity", 63) * .75f));
                    blurAmount.setProgress(NebulaGlass.value("blur", 40));
                    refraction.setProgress(NebulaGlass.value("refraction", 0));
                    depth.setProgress(NebulaGlass.value("depth", 35));
                    preview.invalidate();
                }).setNegativeButton(NebulaText.text("Отмена", "Cancel"), null).show()));
        NebulaRow quality = new NebulaRow(c).icon(R.drawable.msg_photo_settings);
        String[] modes = {NebulaText.text("Автоматически", "Automatic"), NebulaText.text("Полное", "Full"), NebulaText.text("Облегчённое", "Light")};
        quality.title(NebulaText.text("Качество", "Quality")).value(modes[NebulaGlass.quality()]);
        quality.trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> new NebulaDialog.Builder(c)
            .setTitle(NebulaText.text("Адаптивное стекло", "Adaptive glass"))
            .setSelectedIndex(NebulaGlass.quality()).setItems(modes, (dialog, which) -> {
                NebulaGlass.quality(which);
                quality.value(modes[which]);
                preview.invalidate();
            }).show());
        card.add(quality);
        String[] motionNames = {NebulaText.text("Капля", "Droplet"), NebulaText.text("Плавно", "Smooth"),
                NebulaText.text("По очереди", "Staggered"), NebulaText.text("Классика", "Classic")};
        NebulaRow motion = new NebulaRow(c).icon(R.drawable.nebula_cupertino_sliders);
        motion.title(NebulaText.text("Раскрытие меню", "Menu motion"))
                .value(motionNames[Math.min(3, NebulaGlass.value("flow", 0))]);
        motion.trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> new NebulaDialog.Builder(c)
                .setTitle(NebulaText.text("Раскрытие меню", "Menu motion"))
                .setSelectedIndex(Math.min(3, NebulaGlass.value("flow", 0)))
                .setItems(motionNames, (dialog, which) -> {
                    NebulaGlass.setValue("flow", which);
                    motion.value(motionNames[which]);
                }).show());
        card.add(motion);
        card.add(NebulaExtras.toggle(c, R.drawable.nebula_cupertino_sliders,
                NebulaText.text("Анимации стекла", "Glass animations"), null,
                NebulaAppearance.liquidAnimations(), value -> { NebulaAppearance.setLiquidAnimations(value); preview.invalidate(); }));
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            final int blurFlag = org.telegram.messenger.LiteMode.FLAG_CHAT_BLUR;
            final int glassFlag = org.telegram.messenger.LiteMode.FLAG_LIQUID_GLASS;
            final int flags = blurFlag | (android.os.Build.VERSION.SDK_INT >= 33 ? glassFlag : 0);
            boolean active = org.telegram.messenger.LiteMode.isEnabledSetting(blurFlag)
                    && (android.os.Build.VERSION.SDK_INT < 33 || org.telegram.messenger.LiteMode.isEnabledSetting(glassFlag));
            NebulaGlassEnableWave wave = new NebulaGlassEnableWave(parent);
            NebulaRow glassControl = new NebulaRow(c).icon(R.drawable.msg_customize)
                    .title(NebulaText.text("Стекло Telegram", "Telegram glass"))
                    .subtitle(NebulaText.text("Размытие и преломление на панелях и кнопках", "Blur and refraction on controls"), false)
                    .trailing(NebulaRow.TRAIL_SWITCH).checked(active);
            glassControl.withClick(view -> {
                boolean wasEnabled = glassControl.isChecked();
                boolean value = glassControl.toggleChecked();
                org.telegram.messenger.LiteMode.toggleFlag(flags, value);
                org.telegram.utils.glass.GlassEngine.getCurrentGlassSettings();
                NebulaGlassRuntime.invalidateWindows();
                preview.invalidate();
                boolean available = android.os.Build.VERSION.SDK_INT >= 33
                        && org.telegram.messenger.LiteMode.isEnabled(blurFlag)
                        && org.telegram.messenger.LiteMode.isEnabled(glassFlag);
                wave.onToggle(glassControl.switchTrackView(), !wasEnabled && value, available);
            });
            card.add(glassControl);
        }
        parent.addView(NebulaCard.header(c, NebulaText.text("Стиль и движение", "Style and motion")));
        parent.addView(card);
        NebulaCard tuning = new NebulaCard(c);
        NebulaRow tuningRow = new NebulaRow(c).icon(R.drawable.nebula_cupertino_sliders)
                .title(NebulaText.text("Параметры материала", "Material controls"))
                .subtitle(NebulaText.text("Прозрачность, размытие и глубина", "Transparency, blur and depth"), false)
                .settingsLandingSize().trailing(NebulaRow.TRAIL_CHEVRON);
        androidx.core.view.ViewCompat.setStateDescription(tuningRow, NebulaText.text("Свёрнуто", "Collapsed"));
        tuningRow.withClick(v -> {
            showDetails[0] = !showDetails[0];
            androidx.core.view.ViewCompat.setStateDescription(tuningRow, NebulaText.text(showDetails[0] ? "Развёрнуто" : "Свёрнуто",
                    showDetails[0] ? "Expanded" : "Collapsed"));
            details.expand(showDetails[0]);
        });
        tuning.add(tuningRow);
        TextView hint = new TextView(c);
        Runnable updateStatus = () -> {
            boolean blur = org.telegram.messenger.LiteMode.isEnabled(org.telegram.messenger.LiteMode.FLAG_CHAT_BLUR);
            boolean liquid = android.os.Build.VERSION.SDK_INT >= 33 && org.telegram.messenger.LiteMode.isEnabled(org.telegram.messenger.LiteMode.FLAG_LIQUID_GLASS);
            refraction.setEnabled(blur && liquid && !NebulaGlass.reduced());
            String status = !blur ? NebulaText.text("Размытие отключено в энергосбережении Telegram: сейчас используется сплошная заливка.", "Blur is disabled in Telegram power saving: an opaque background is used.")
                    : NebulaGlass.reduced() ? NebulaText.text("Облегчённый режим: меньше эффектов и нагрузки.", "Light mode: fewer effects, lower load.")
                    : !liquid ? NebulaText.text("Размытие активно. Для преломления нужны Android 13+ и включённые эффекты Liquid Glass.", "Blur is active. Refraction needs Android 13+ and enabled Liquid Glass effects.")
                    : NebulaText.text("Полный эффект активен. Преломление: ", "Full effect active. Refraction: ") + Math.round(NebulaGlass.refraction()*200) + "%";
            hint.setText(status);
        };
        preview.setStatusChanged(updateStatus); updateStatus.run();
        hint.setTextColor(NebulaTheme.of(c).onSurfaceVariant()); hint.setTextSize(14); hint.setPadding(dp(18), dp(8), dp(18), dp(12));
        details.addView(hint);
        tuning.add(details);
        parent.addView(NebulaCard.header(c, NebulaText.text("Тонкая настройка", "Fine tuning")));
        parent.addView(tuning);
        NebulaCard haptics=new NebulaCard(c);
        NebulaExpand hapticDetails=new NebulaExpand(c,NebulaHaptics.enabled());
        slider(hapticDetails,NebulaText.text("Сила отклика", "Feedback strength"),NebulaHaptics.strength(),NebulaHaptics::strength);
        hapticDetails.addView(new NebulaRow(c).title(NebulaText.text("Попробовать отклик", "Try feedback")).withClick(NebulaHaptics::tick));
        haptics.add(NebulaExtras.toggle(c,R.drawable.msg_customize,NebulaText.text("Виброотклик стекла", "Glass haptics"),null,
            NebulaHaptics.enabled(),v->{NebulaHaptics.enabled(v);hapticDetails.expand(v);if(v)NebulaHaptics.tick(haptics);}));
        haptics.add(hapticDetails);parent.addView(NebulaCard.header(c,NebulaText.text("Отклик", "Feedback")));parent.addView(haptics);
    }
    public interface Change { void set(int value); }
    public static SeekBar slider(LinearLayout parent,String title,int value,Change change) {
        return slider(parent, title, value, 100, change);
    }
    public static SeekBar slider(LinearLayout parent,String title,int value,int maximum,Change change) {
        Context c=parent.getContext();TextView label=new TextView(c);
        label.setTextColor(NebulaTheme.of(c).onSurface());label.setTextSize(17);
        label.setPadding(dp(18),dp(12),dp(18),0);parent.addView(label);
        SeekBar bar=new NebulaMaterialSlider(c, step -> step + "%");bar.setMax(maximum);bar.setProgress(value);bar.setContentDescription(title);bar.setPadding(dp(18),dp(6),dp(18),dp(12));
        label.setText(title+" · "+value+"%");parent.addView(bar,new LinearLayout.LayoutParams(-1,dp(46)));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int n,boolean user){label.setText(title+" · "+n+"%");if(user)change.set(n);}
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){NebulaHaptics.tick(s);}
        });
        return bar;
    }
    private static int dp(float n){return AndroidUtilities.dp(n);}
}
