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
        NebulaRow enabledPlayer = toggle(c, t("Плеер NebulaGram", "NebulaGram player"),
            t("Большая обложка, цвета из обложки, волновая шкала", "Large cover, colours from the artwork, wavy seek bar"),
            "expressive_player", NebulaMediaPreferences.expressivePlayer());
        player.add(enabledPlayer);
        String[] styles = {"Material 3 Expressive", "Apple Music", t("Студия · текст и клипы", "Studio · lyrics and clips"), t("Сейчас играет","Now playing")};
        NebulaRow style = new NebulaRow(c).title(t("Вид плеера", "Player style"))
            .value(styles[Math.max(0, Math.min(3, NebulaMediaPreferences.playerStyle()))]).trailing(NebulaRow.TRAIL_CHEVRON);
        style.setOnClickListener(v -> new NebulaDialog.Builder(c).setTitle(t("Вид плеера", "Player style"))
            .setSelectedIndex(NebulaMediaPreferences.playerStyle()).setItems(styles, (d, which) -> {
                NebulaMediaPreferences.setPlayerStyle(which); style.value(styles[which]);
                NebulaMediaPreferences.set("expressive_player", true);
                enabledPlayer.checked(true);
            }).show());
        player.add(style);
        player.add(choice(c, t("Фон плеера", "Player background"), "player_background",
                NebulaMediaPreferences.playerBackground(), t("Цвет обложки", "Cover colors"),
                t("Размытая обложка", "Blurred cover"), t("Без обложки", "Plain"), t("Градиент", "Gradient")));
        player.add(toggle(c, t("Переход к очереди", "Queue transition"),
                t("Плавное переключение списка и плеера", "Animate switching between the player and queue"),
                "queue_motion", NebulaMediaPreferences.queueMotion()));
        NebulaFormUi.group(column, t("Музыкальный плеер", "Music player"), player);
        player = new NebulaCard(c);
        NebulaWaveSeekBar sample = new NebulaWaveSeekBar(c);
        sample.setColors(NebulaTheme.of(c).primary(), NebulaTheme.stateLayer(NebulaTheme.of(c).onSurface(), .2f));
        sample.setProgress(.62f);
        sample.setPlaying(true);
        player.add(sample);
        android.content.SharedPreferences prefs = NebulaMediaPreferences.prefs();
        String[] tracks = {t("Прямая", "Straight"), t("Волна", "Wave"), t("Тонкая", "Thin"), t("Тонкая волна", "Thin wave")};
        LinearLayout stylesGrid = new LinearLayout(c);
        stylesGrid.setOrientation(LinearLayout.VERTICAL);
        int inset = org.telegram.messenger.AndroidUtilities.dp(5);
        stylesGrid.setPadding(inset, 0, inset, inset);
        NebulaTheme theme = NebulaTheme.of(c);
        NebulaWaveSeekBar[] samples = new NebulaWaveSeekBar[tracks.length];
        LinearLayout[] tiles = new LinearLayout[tracks.length];
        Runnable selectTrack = () -> {
            int chosen = Math.max(0, Math.min(3, prefs.getInt("seek_style", 1)));
            int rate = prefs.getInt("seek_speed", 22);
            sample.configure(chosen, rate);
            for (int i = 0; i < tiles.length; i++) {
                tiles[i].setSelected(i == chosen);
                tiles[i].setBackground(NebulaSettingsStyle.control(i == chosen ? theme.primaryContainer() : theme.surfaceContainer(), 17));
                samples[i].configure(i, rate);
                samples[i].setColors(i == chosen ? theme.onPrimaryContainer() : theme.primary(), NebulaTheme.stateLayer(theme.onSurface(), .23f));
            }
        };
        for (int r = 0; r < 2; r++) {
            LinearLayout pair = new LinearLayout(c);
            pair.setBaselineAligned(false);
            stylesGrid.addView(pair, new LinearLayout.LayoutParams(-1, -2));
            for (int i = 0; i < 2; i++) {
                int index = r * 2 + i;
                LinearLayout tile = tiles[index] = new LinearLayout(c);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setPadding(inset, inset, inset, 2 * inset);
                tile.setContentDescription(tracks[index]);
                NebulaWaveSeekBar mini = samples[index] = new NebulaWaveSeekBar(c);
                mini.setEnabled(false);
                mini.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                mini.setProgress(.61f);
                mini.setPlaying(true);
                tile.addView(mini);
                android.widget.TextView label = new android.widget.TextView(c);
                label.setText(tracks[index]); label.setTextSize(13); label.setTextColor(theme.onSurface());
                label.setGravity(android.view.Gravity.CENTER);
                tile.addView(label);
                tile.setOnClickListener(v -> {
                    prefs.edit().putInt("seek_style", index).apply();
                    NebulaHaptics.tick(v);
                    selectTrack.run();
                });
                LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, -1, 1);
                size.setMargins(inset, inset, inset, inset);
                pair.addView(tile, size);
            }
        }
        player.add(stylesGrid);
        selectTrack.run();
        android.widget.SeekBar speed = new NebulaMaterialSlider(c, step -> Integer.toString(step + 5));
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
                for (int i = 0; i < samples.length; i++) samples[i].configure(i, value + 5);
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar bar) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar bar) {}
        });
        player.add(speed);
        NebulaFormUi.group(column, t("Полоса перемотки", "Seek bar"), player);
        player = new NebulaCard(c);
        player.add(choice(c, t("Анимация строки", "Lyric line animation"), "lyric_motion",
                NebulaMediaPreferences.lyricMotion(), t("Без анимации", "Off"), t("Плавно", "Smooth"),
                t("Каскад", "Cascade"), t("Только цвет", "Fade")));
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
        NebulaFormUi.group(column, t("Текст песен", "Lyrics"), player);
        column.addView(NebulaFormUi.note(c, t(
            "При включении текстов и обложек исполнитель, название и длительность трека отправляются на lrclib.net (тексты) и itunes.apple.com (обложки). Ответы хранятся в кэше на устройстве. Живые (анимированные) обложки Apple Music требуют ключа разработчика Apple, поэтому показывается статичная обложка в высоком качестве.",
            "When lyrics and cover lookups are enabled, the track's artist, title and length are sent to lrclib.net (lyrics) and itunes.apple.com (covers). Replies are cached on the device. Animated Apple Music artwork needs an Apple developer key, so the high-resolution static cover is shown instead.")));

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

    private NebulaRow choice(Context c, String title, String key, int initial, String... options) {
        NebulaRow row = new NebulaRow(c).title(title).value(options[initial]).trailing(NebulaRow.TRAIL_CHEVRON);
        row.withClick(v -> showDialog(new NebulaDialog.Builder(c).setTitle(title)
                .setSelectedIndex(Math.max(0, Math.min(options.length - 1, NebulaMediaPreferences.prefs().getInt(key, initial))))
                .setItems(options, (dialog, index) -> {
                    NebulaMediaPreferences.prefs().edit().putInt(key, index).apply();
                    row.value(options[index]);
                }).create()));
        return row;
    }

    private NebulaRow toggle(Context c, String title, String subtitle, String key, boolean value) {
        return new NebulaRow(c).title(title).subtitle(subtitle, false).trailing(NebulaRow.TRAIL_SWITCH).checked(value)
            .withClick(v -> NebulaMediaPreferences.set(key, ((NebulaRow) v).toggleChecked()));
    }
}
