package app.nebulagram.ui;

import android.content.Context;
import android.widget.LinearLayout;
import org.telegram.ui.ActionBar.BaseFragment;

/** Music player and document viewer. Each network lookup is a separate opt-in naming its service. */
public final class NebulaMediaFeaturesFragment extends BaseFragment {
    private static String t(String ru, String en) { return NebulaText.text(ru, en); }

    @Override public android.view.View createView(Context c) {
        NebulaFormUi.bar(this, actionBar, c, t("Музыка и документы", "Music and documents"));
        LinearLayout column = NebulaFormUi.column(c);

        NebulaCard player = new NebulaCard(c);
        player.add(toggle(c, t("Плеер Material 3 Expressive", "Material 3 Expressive player"),
            t("Большая обложка, цвета из обложки, волновая шкала", "Large cover, colours from the artwork, wavy seek bar"),
            "expressive_player", NebulaMediaPreferences.expressivePlayer()));
        String[] styles = {"Material 3 Expressive", "Apple Music"};
        NebulaRow style = new NebulaRow(c).title(t("Вид плеера", "Player style"))
            .value(styles[Math.max(0, Math.min(1, NebulaMediaPreferences.playerStyle()))]).trailing(NebulaRow.TRAIL_CHEVRON);
        style.setOnClickListener(v -> new NebulaDialog.Builder(c).setTitle(t("Вид плеера", "Player style"))
            .setSelectedIndex(NebulaMediaPreferences.playerStyle()).setItems(styles, (d, which) -> {
                NebulaMediaPreferences.setPlayerStyle(which); style.value(styles[which]);
            }).show());
        player.add(style);
        NebulaWaveSeekBar sample = new NebulaWaveSeekBar(c);
        sample.setColors(NebulaTheme.of(c).primary(), NebulaTheme.stateLayer(NebulaTheme.of(c).onSurface(), .2f));
        sample.setProgress(.62f);
        sample.setPlaying(true);
        player.add(sample);
        android.content.SharedPreferences prefs = NebulaMediaPreferences.prefs();
        String[] tracks = {t("Прямая", "Straight"), t("Волна", "Wave"), t("Тонкая", "Thin"), t("Тонкая волна", "Thin wave")};
        int selected = Math.max(0, Math.min(3, prefs.getInt("seek_style", 1)));
        NebulaRow track = new NebulaRow(c).title(t("Полоса перемотки", "Seek bar"))
                .value(tracks[selected]).trailing(NebulaRow.TRAIL_CHEVRON);
        track.withClick(v -> new NebulaDialog.Builder(c).setTitle(t("Полоса перемотки", "Seek bar"))
                .setSelectedIndex(prefs.getInt("seek_style", 1)).setItems(tracks, (dialog, index) -> {
                    prefs.edit().putInt("seek_style", index).apply();
                    track.value(tracks[index]);
                    sample.configure(index, prefs.getInt("seek_speed", 22));
                }).show());
        player.add(track);
        android.widget.SeekBar speed = new android.widget.SeekBar(c);
        speed.setMax(55);
        speed.setProgress(prefs.getInt("seek_speed", 22) - 5);
        speed.setMinHeight(org.telegram.messenger.AndroidUtilities.dp(44));
        String waveTitle = t("Скорость волны", "Wave speed");
        speed.setContentDescription(waveTitle);
        NebulaRow wave = new NebulaRow(c).title(waveTitle).value((speed.getProgress() + 5) + " dp/s");
        player.add(wave);
        speed.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar bar, int value, boolean fromUser) {
                if (!fromUser) return;
                prefs.edit().putInt("seek_speed", value + 5).apply();
                wave.value((value + 5) + " dp/s");
                sample.configure(prefs.getInt("seek_style", 1), value + 5);
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar bar) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar bar) {}
        });
        player.add(speed);
        player.add(toggle(c, t("Текст песен", "Lyrics"),
            t("Синхронный текст с lrclib.net", "Synced lyrics from lrclib.net"),
            "player_lyrics", NebulaMediaPreferences.lyrics()));
        player.add(toggle(c, t("Обложки Apple Music", "Apple Music covers"),
            t("Обложки высокого качества из iTunes", "High-resolution artwork from iTunes"),
            "player_apple_covers", NebulaMediaPreferences.appleCovers()));
        player.add(toggle(c, t("Пословная синхронизация", "Word-by-word sync"),
            t("Подсветка по словам, бэк-вокал в скобках и дуэты, если в тексте есть разметка", "Word highlight, background vocals in brackets and duets when the lyrics carry them"),
            "player_word_sync", NebulaMediaPreferences.wordSync()));
        if (android.os.Build.VERSION.SDK_INT >= 29) player.add(toggle(c, t("Транслитерация", "Transliteration"),
            t("Латиница под строками на других алфавитах", "A Latin reading under lines in other scripts"),
            "player_transliteration", NebulaMediaPreferences.transliteration()));
        player.add(toggle(c, t("Живой фон", "Live background"),
            t("Размытая обложка медленно движется за плеером во время воспроизведения", "The blurred cover drifts behind the player while music plays"),
            "player_live_background", NebulaMediaPreferences.liveBackground()));
        player.add(toggle(c, t("Перевод текстов", "Lyrics translation"),
            t("Перевод под строками через переводчик, выбранный для чатов (по умолчанию Google)", "A translation under each line through the translator chosen for chats (Google by default)"),
            "player_translation", NebulaMediaPreferences.lyricsTranslation()));
        String[] sources = NebulaLyricsSources.titles();
        NebulaRow source = new NebulaRow(c).title(t("Источники текстов", "Lyrics sources"))
            .subtitle(sources[NebulaLyricsSources.clamp(NebulaMediaPreferences.lyricsSource())], true).trailing(NebulaRow.TRAIL_CHEVRON);
        source.withClick(v -> showDialog(new NebulaDialog.Builder(c).setTitle(t("Источники текстов", "Lyrics sources"))
            .setSelectedIndex(NebulaLyricsSources.clamp(NebulaMediaPreferences.lyricsSource()))
            .setItems(sources, (dialog, which) -> {
                NebulaMediaPreferences.setLyricsSource(which);
                source.subtitle(sources[which], true);
            }).create()));
        player.add(source);
        player.add(new NebulaRow(c).title(t("Очистить кэш текстов и обложек", "Clear lyrics and cover cache"))
            .trailing(NebulaRow.TRAIL_CHEVRON).withClick(v -> {
                NebulaMusicService.clearCache();
                android.widget.Toast.makeText(c, t("Кэш очищен", "Cache cleared"), android.widget.Toast.LENGTH_SHORT).show();
            }));
        NebulaFormUi.group(column, t("Музыкальный плеер", "Music player"), player);
        column.addView(NebulaFormUi.note(c, t(
            "Текст песен и обложки выключены по умолчанию. Если включить их, исполнитель, название и длительность трека отправляются на lrclib.net (тексты) и itunes.apple.com (обложки). Ответы хранятся в кэше на устройстве. Живые (анимированные) обложки Apple Music требуют ключа разработчика Apple, поэтому показывается статичная обложка в высоком качестве.",
            "Lyrics and covers are off by default. When enabled, the track's artist, title and length are sent to lrclib.net (lyrics) and itunes.apple.com (covers). Replies are cached on the device. Animated Apple Music artwork needs an Apple developer key, so the high-resolution static cover is shown instead.")));

        NebulaCard documents = new NebulaCard(c);
        documents.add(toggle(c, t("Встроенный просмотр PDF", "Built-in PDF viewer"),
            t("Открывать PDF из чатов в Nebula · выключите, чтобы открывать в другом приложении", "Open PDFs from chats in Nebula · turn off to use another app"),
            "pdf_viewer", NebulaMediaPreferences.pdfViewer()));
        documents.add(toggle(c, t("Просмотр SVG", "SVG preview"),
            t("Открывать векторные рисунки из чатов и медиа в Nebula, с масштабированием", "Open vector drawings from chats and media in Nebula, with zoom"),
            "svg_viewer", NebulaMediaPreferences.svgViewer()));
        NebulaFormUi.group(column, t("Документы", "Documents"), documents);
        column.addView(NebulaFormUi.note(c, t(
            "PDF и SVG открываются без интернета: скрипты и внешние ссылки внутри SVG не выполняются. Кнопки в шапке просмотра позволяют поделиться файлом или открыть его в другом приложении. В чатах с запретом пересылки эти кнопки скрыты.",
            "PDFs and SVGs open offline: scripts and external links inside an SVG never run. Buttons in the viewer's header share the file or open it in another app. In chats that restrict forwarding these buttons are hidden.")));
        return fragmentView = NebulaSettingsLayout.wrap(c, actionBar, NebulaFormUi.scroll(c, column));
    }

    private NebulaRow toggle(Context c, String title, String subtitle, String key, boolean value) {
        return new NebulaRow(c).title(title).subtitle(subtitle, false).trailing(NebulaRow.TRAIL_SWITCH).checked(value)
            .withClick(v -> NebulaMediaPreferences.set(key, ((NebulaRow) v).toggleChecked()));
    }
}
