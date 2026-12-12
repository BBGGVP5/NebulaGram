package app.nebulagram.ui;

import static app.nebulagram.ui.NebulaText.text;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.*;
import android.text.style.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;

/** Shared full-page/sheet conversation. Opening it never sends text. */
public final class NebulaAiChatView extends LinearLayout {
    private final NebulaTheme theme;
    private final NebulaAiConversation conversation = new NebulaAiConversation();
    private final ScrollView scroll;
    private final LinearLayout messages;
    private final EditText composer;
    private final ImageButton send;
    private final TextView status;
    private final TextView chatsButton;
    private final Runnable settings;
    private NebulaAiClient active;
    private Thread worker;
    private LinearLayout waitingRow;
    private TextView streamingAnswer;
    private TextView waitingText;
    private Runnable waitingTimer;
    private Pulse pulse;
    private boolean disposed;
    private int completed;
    private int activeProvider = -1;
    private static volatile Thread nanoInFlight;
    private TextView cancellationNotice;
    private String chatId;
    private boolean restoring;
    String origin = "AI assistant";

    public NebulaAiChatView(Context context, String initial, Runnable settings) {
        super(context);
        this.settings = settings;
        theme = NebulaTheme.of(context);
        setOrientation(VERTICAL);
        setPadding(0, dp(4), 0, dp(4));
        setBackgroundColor(theme.opaqueSurface());
        LinearLayout bar = new LinearLayout(context); bar.setOrientation(HORIZONTAL); bar.setGravity(Gravity.CENTER_VERTICAL);
        chatsButton = control(""); chatsButton.setMinHeight(dp(44)); chatsButton.setMinWidth(dp(44)); chatsButton.setPadding(dp(8), 0, dp(8), 0);
        chatsButton.setBackground(NebulaLens.control(theme.surfaceContainer(), 24));
        android.graphics.drawable.Drawable historyIcon = context.getResources().getDrawable(R.drawable.nebula_ai_chat_history).mutate();
        historyIcon.setBounds(0, 0, dp(20), dp(20)); historyIcon.setColorFilter(theme.onSurfaceVariant(), PorterDuff.Mode.SRC_IN);
        chatsButton.setCompoundDrawablesRelative(historyIcon, null, null, null); chatsButton.setCompoundDrawablePadding(dp(4));
        chatsButton.setOnClickListener(v -> showChats()); bar.addView(chatsButton, new LayoutParams(-2, dp(48)));
        status = label("", 14, theme.onSurface());
        status.setTypeface(AndroidUtilities.bold());
        status.setMaxLines(2); status.setEllipsize(TextUtils.TruncateAt.END);
        status.setMinHeight(dp(48));
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(12), dp(6), dp(10), dp(6));
        status.setBackground(NebulaLens.control(theme.surfaceContainer(), 24));
        status.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.msg_arrowright, 0);
        status.setCompoundDrawablePadding(dp(6));
        if (status.getCompoundDrawables()[2] != null) status.getCompoundDrawables()[2].mutate().setColorFilter(theme.primary(), PorterDuff.Mode.SRC_IN);
        status.setOnClickListener(v -> settings.run());
        status.setContentDescription(text("Выбранная модель. Изменить подключение", "Selected model. Change connection"));
        LayoutParams modelParams = new LayoutParams(0, -2, 1);
        modelParams.setMargins(dp(8), 0, dp(8), 0);
        bar.addView(status, modelParams);
        ImageButton reset = icon(R.drawable.nebula_ai_chat_new, text("Новый чат", "New chat"));
        reset.setOnClickListener(v -> resetConversation());
        reset.setBackground(NebulaLens.control(theme.surfaceContainer(), 24));
        bar.addView(reset, new LayoutParams(dp(44), dp(48))); addView(bar);
        scroll = new ScrollView(context); scroll.setFillViewport(true); scroll.setClipToPadding(false);
        messages = new LinearLayout(context); messages.setOrientation(VERTICAL); messages.setPadding(dp(8), dp(16), dp(8), dp(16));
        scroll.addView(messages, new ScrollView.LayoutParams(-1, -2));
        addView(scroll, new LayoutParams(-1, 0, 1));
        LinearLayout input = new LinearLayout(context); input.setGravity(Gravity.BOTTOM);
        input.setPadding(dp(12), dp(6), dp(6), dp(6));
        input.setBackground(NebulaLens.control(theme.surfaceContainer(), 28));
        composer = new EditText(context); composer.setTextSize(16); composer.setTextColor(theme.onSurface());
        composer.setHintTextColor(theme.onSurfaceVariant()); composer.setHint(text("Напишите запрос…", "Write a prompt…"));
        composer.setBackgroundColor(Color.TRANSPARENT); composer.setPadding(dp(4), dp(12), dp(4), dp(12));
        composer.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        composer.setIncludeFontPadding(false); composer.setGravity(Gravity.START | Gravity.CENTER_VERTICAL); composer.setMinHeight(dp(44));
        composer.setMaxLines(5); composer.setFilters(new InputFilter[]{new InputFilter.LengthFilter(50000)});
        composer.setImeOptions(EditorInfo.IME_ACTION_SEND | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        composer.setText(initial); composer.setSelection(composer.length());
        NebulaTypingEffect.attach(composer);
        input.addView(composer, new LayoutParams(0, -2, 1));
        send = new ImageButton(context); send.setImageResource(R.drawable.nebula_ai_chat_send); send.setColorFilter(theme.onPrimaryContainer());
        send.setPadding(dp(11), dp(11), dp(11), dp(11)); send.setScaleType(ImageView.ScaleType.FIT_CENTER);
        send.setBackground(NebulaLens.control(theme.primary(), 22)); send.setColorFilter(theme.onPrimary()); send.setContentDescription(text("Отправить", "Send"));
        send.setOnClickListener(v -> { if (active != null) stop(); else send(); });
        LayoutParams sendParams = new LayoutParams(dp(44), dp(44)); sendParams.gravity = Gravity.BOTTOM;
        input.addView(send, sendParams); addView(input, new LayoutParams(-1, -2));
        composer.setOnEditorActionListener((v, action, event) -> { if (action == EditorInfo.IME_ACTION_SEND) { if (active == null) send(); return true; } return false; });
        composer.addTextChangedListener(new TextWatcher() { public void beforeTextChanged(CharSequence s, int start, int count, int after) {} public void onTextChanged(CharSequence s, int start, int before, int count) {} public void afterTextChanged(Editable text) { updateSendState(); } });
        updateSendState();
        TextView note = label(text("ИИ может ошибаться. Важное проверяйте.", "AI can make mistakes. Check important details."), 11, theme.onSurfaceVariant());
        note.setGravity(Gravity.CENTER); note.setPadding(0, dp(8), 0, 0); addView(note);
        restoreChat(NebulaAiChats.current()); refreshStatus();
    }
    private ImageButton attach;
    private String imageData, imageTarget;
    private int imageGeneration;
    private boolean decoding;

    void enableImages(Runnable pick) {
        attach = icon(R.drawable.msg_gallery, text("Вопрос по изображению", "Ask about an image"));
        attach.setOnClickListener(v -> {
            if (imageData != null || decoding) { clearImage(); return; }
            if (active == null) pick.run();
        });
        ((LinearLayout) composer.getParent()).addView(attach, 0, new LayoutParams(dp(46), dp(46)));
    }

    private void clearImage() {
        imageGeneration++;
        imageData = imageTarget = null;
        decoding = false;
        if (attach == null) return;
        attach.setImageResource(R.drawable.msg_gallery);
        attach.setColorFilter(theme.primary());
        attach.setContentDescription(text("Вопрос по изображению", "Ask about an image"));
        attach.setPadding(dp(9), dp(9), dp(9), dp(9));
        composer.setHint(text("Напишите запрос…", "Write a prompt…"));
        updateSendState();
    }

    @android.annotation.TargetApi(28)
    void loadImage(android.net.Uri uri) {
        if (disposed || attach == null || active != null) return;
        clearImage();
        final int generation = imageGeneration;
        final String target = NebulaTranslationSettings.connectionIdentity();
        decoding = true;
        updateSendState();
        composer.setHint(text("Подготовка фото…", "Preparing image…"));
        android.content.ContentResolver resolver = getContext().getContentResolver();
        new Thread(() -> {
            try {
                Bitmap bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri), (decoder, info, source) -> {
                    int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                    if ((long) w * h > 80000000L) throw new IllegalArgumentException();
                    float factor = Math.min(1f, 1280f / Math.max(w, h));
                    decoder.setTargetSize(Math.max(1, Math.round(w * factor)), Math.max(1, Math.round(h * factor)));
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                });
                java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 85, bytes) || bytes.size() > 2000000) throw new java.io.IOException();
                String jpeg = android.util.Base64.encodeToString(bytes.toByteArray(), android.util.Base64.NO_WRAP);
                float factor = Math.min(1f, 144f / Math.max(bitmap.getWidth(), bitmap.getHeight()));
                Bitmap miniature = Bitmap.createScaledBitmap(bitmap, Math.max(1, Math.round(bitmap.getWidth() * factor)),
                        Math.max(1, Math.round(bitmap.getHeight() * factor)), true);
                if (miniature != bitmap) bitmap.recycle();
                AndroidUtilities.runOnUIThread(() -> {
                    if (disposed || generation != imageGeneration) return;
                    decoding = false;
                    imageData = jpeg;
                    imageTarget = target;
                    attach.clearColorFilter();
                    attach.setImageBitmap(miniature);
                    attach.setPadding(dp(2), dp(2), dp(2), dp(2));
                    attach.setContentDescription(text("Убрать фото", "Remove image"));
                    composer.setHint(text("Что спросить о фото?", "Ask about this image"));
                    updateSendState();
                });
            } catch (Exception e) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (disposed || generation != imageGeneration) return;
                    clearImage();
                    Toast.makeText(getContext(), text("Не удалось открыть фото", "Cannot open image"), Toast.LENGTH_SHORT).show();
                });
            }
        }, "NebulaAiImage").start();
    }

    private void resetConversation() {
        clearImage(); stop(); restoreChat(NebulaAiChats.fresh()); composer.setText("");
    }
    private void showChats() {
        java.util.ArrayList<NebulaAiChats.Chat> chats = NebulaAiChats.list();
        CharSequence[] names = new CharSequence[chats.size()];
        int selected = -1;
        for (int i = 0; i < chats.size(); i++) {
            NebulaAiChats.Chat chat = chats.get(i);
            if (chat.id.equals(chatId)) selected = i;
            names[i] = chat.title.isEmpty() ? text("Новый чат", "New chat") : chat.title;
        }
        new NebulaDialog.Builder(getContext()).setTitle(text("Чаты Nebula AI", "Nebula AI chats"))
                .setSelectedIndex(selected)
                .setItems(names, (dialog, which) -> {
                    clearImage(); stop(); restoreChat(NebulaAiChats.select(chats.get(which).id)); composer.setText("");
                }).show();
    }
    private void restoreChat(NebulaAiChats.Chat chat) {
        if (chat == null) { welcome(); return; }
        updateChatsLabel();
        chatId = chat.id; conversation.clear();
        conversation.select(chat.identity);
        completed = chat.turns.size();
        if (completed == 0) { welcome(); return; }
        messages.removeAllViews(); restoring = true;
        for (String[] turn : chat.turns) { String reply = NebulaAiChatReply.clean(turn[1], false); conversation.add(turn[0], reply); user(turn[0]); answer(reply); }
        restoring = false; bottom();
    }
    private void updateChatsLabel() {
        int count = 0;
        for (NebulaAiChats.Chat chat : NebulaAiChats.list()) if (!chat.turns.isEmpty()) count++;
        chatsButton.setText(count == 0 ? "" : count > 99 ? "99+" : Integer.toString(count));
        chatsButton.setContentDescription(text("История чатов", "Chat history") + (count == 0 ? "" : " · " + count));
    }
    public String draft() { return composer.getText().toString(); }
    public void refreshStatus() {
        NebulaAiChats.Chat selected = NebulaAiChats.current();
        if (selected != null && !selected.id.equals(chatId)) {
            if (active != null) stop();
            clearImage();
            restoreChat(selected);
        } else updateChatsLabel();
        SharedPreferences p = getContext().getSharedPreferences("nebula_ai_settings", 0);
        int provider = p.getInt("provider", 0);
        String model = p.getString("model_" + provider, "").trim();
        if (provider == NebulaAiClient.NANO) {
            NebulaNanoAi.prewarm();
            status.setText("Gemini Nano");
            status.setCompoundDrawablesWithIntrinsicBounds(R.drawable.nebula_ai_spark, 0, R.drawable.msg_arrowright, 0);
            for (android.graphics.drawable.Drawable d : status.getCompoundDrawables()) if (d != null) d.mutate().setTint(theme.primary());
        } else {
            status.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.msg_arrowright, 0);
            String name = provider == NebulaAiClient.CUSTOM && NebulaAiClient.NEURODECK.equals(p.getString("endpoint", ""))
                    ? "NeuroDeck" : NebulaAiServices.providerName(provider);
            status.setText(name + " · " + (model.isEmpty() ? text("выберите модель", "choose a model") : model));
        }
        status.setContentDescription(status.getText() + ". " + text("Изменить подключение", "Change connection"));
    }
    private void welcome() {
        cancellationNotice = null;
        messages.removeAllViews();
        messages.setGravity(Gravity.CENTER_VERTICAL);
        Context c = getContext();
        ImageView glyph = new ImageView(c);
        glyph.setImageResource(R.drawable.nebula_ai_spark);
        glyph.setColorFilter(theme.primary());
        glyph.setBackground(NebulaLens.control(theme.surfaceContainer(), 36));
        glyph.setPadding(dp(15), dp(15), dp(15), dp(15));
        LayoutParams icon = new LayoutParams(dp(72), dp(72));
        icon.gravity = Gravity.CENTER_HORIZONTAL;
        icon.bottomMargin = dp(15);
        messages.addView(glyph, icon);
        if (animations()) {
            glyph.setScaleX(.72f); glyph.setScaleY(.72f); glyph.setRotation(-12);
            glyph.animate().scaleX(1).scaleY(1).rotation(0).setDuration(380)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(.9f)).start();
        }
        TextView title = label(text("Чем помочь?", "How can I help?"), 25, theme.onSurface());
        title.setTypeface(AndroidUtilities.bold());
        title.setGravity(Gravity.CENTER);
        messages.addView(title);
        boolean nano = c.getSharedPreferences("nebula_ai_settings", 0).getInt("provider", 0) == NebulaAiClient.NANO;
        TextView hint = label(nano ? text("Gemini Nano отвечает на устройстве", "Gemini Nano runs on your device")
                : text("Выберите задачу или задайте вопрос", "Pick a task or ask a question"), 13, theme.onSurfaceVariant());
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(5), 0, dp(22)); messages.addView(hint);
        String[] names = {text("Сократить", "Summarize"), text("Объяснить", "Explain"),
                text("Улучшить текст", "Rewrite"), text("Дополнение", "Add-on")};
        String[] prompts = {text("Кратко выдели главное и выводы из текста", "Summarize the key points of this text"),
                text("Объясни простыми словами", "Explain in simple terms"),
                text("Сохрани смысл и сделай текст яснее", "Make this clearer without changing the meaning"),
                text("Создай дополнение NebulaGram для", "Create a NebulaGram add-on for")};
        int[] icons = {R.drawable.msg_list, R.drawable.msg_search, R.drawable.msg_edit, R.drawable.msg_customize};
        for (int r = 0; r < 2; r++) {
            LinearLayout pair = new LinearLayout(c);
            pair.setBaselineAligned(false);
            messages.addView(pair, new LayoutParams(-1, -2));
            for (int i = 0; i < 2; i++) {
                final int index = r * 2 + i;
                TextView chip = control(names[index]);
                chip.setTextColor(theme.onSurface());
                chip.setGravity(Gravity.CENTER);
                android.graphics.drawable.Drawable symbol = c.getResources().getDrawable(icons[index]).mutate();
                symbol.setBounds(0, 0, dp(21), dp(21));
                symbol.setTint(theme.primary());
                chip.setCompoundDrawables(null, symbol, null, null);
                chip.setCompoundDrawablePadding(dp(6));
                chip.setPadding(dp(6), dp(13), dp(6), dp(13));
                chip.setBackground(NebulaLens.control(theme.surfaceContainer(), 20));
                LayoutParams params = new LayoutParams(0, -1, 1);
                params.setMargins(dp(4), dp(4), dp(4), dp(4));
                pair.addView(chip, params);
                chip.setOnClickListener(v -> {
                    String draft = composer.getText().toString().trim();
                    composer.setText(prompts[index] + " " + draft);
                    composer.setSelection(composer.length());
                    composer.requestFocus();
                    AndroidUtilities.showKeyboard(composer);
                });
            }
        }
    }
    private TextView label(String value, int size, int color) {
        TextView view = new TextView(getContext()); view.setText(value); view.setTextSize(size); view.setTextColor(color);
        view.setLineSpacing(dp(3), 1); return view;
    }
    private TextView control(String value) {
        TextView view = label(value, 13, theme.primary()); view.setGravity(Gravity.CENTER);
        view.setPadding(dp(14), dp(12), dp(14), dp(12)); view.setMinHeight(dp(52));
        view.setSingleLine(false); view.setEllipsize(null); return view;
    }
    private GradientDrawable shape(int color, int radius) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d; }
    private android.graphics.drawable.Drawable actionBackground() {
        return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf((theme.onSurfaceVariant() & 0x00ffffff) | 0x24000000), null, shape(Color.WHITE, 14));
    }
    private ImageButton icon(int resource, String title) {
        ImageButton button = new ImageButton(getContext()); button.setImageResource(resource); button.setScaleType(ImageView.ScaleType.FIT_CENTER);
        button.setPadding(dp(12), dp(12), dp(12), dp(12)); button.setColorFilter(theme.onSurfaceVariant()); button.setBackground(actionBackground()); button.setContentDescription(title);
        if (Build.VERSION.SDK_INT >= 26) button.setTooltipText(title);
        return button;
    }
    private void updateSendState() { boolean enabled = active != null || !decoding && !composer.getText().toString().trim().isEmpty(); send.setEnabled(enabled); send.setAlpha(enabled ? 1 : 0.4f); }
    private static int dp(float value) { return AndroidUtilities.dp(value); }
    private void bottom() { scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN)); }
    private void user(String value) {
        TextView view = label(value, 16, theme.onSurface()); view.setTextIsSelectable(true);
        messages.setGravity(Gravity.TOP);
        view.setTextColor(theme.onPrimaryContainer());
        view.setPadding(dp(16), dp(12), dp(16), dp(12)); view.setBackground(NebulaLens.control(theme.primaryContainer(), 21)); view.setMaxWidth(Math.max(dp(120), (int)(AndroidUtilities.displaySize.x * 0.82f) - dp(32)));
        LayoutParams params = new LayoutParams(-2, -2); params.gravity = Gravity.END; params.leftMargin = dp(32); params.bottomMargin = dp(18);
        messages.addView(view, params);
    }
    private void answer(String raw) {
        TextView view = label("", 16, theme.onSurface()); view.setTextIsSelectable(true);
        NebulaAiMarkdown.Result parsed = NebulaAiMarkdown.parse(raw);
        SpannableStringBuilder rich = new SpannableStringBuilder(parsed.text);
        for (NebulaAiMarkdown.Mark mark : parsed.marks) {
            Object span = mark.kind == NebulaAiMarkdown.CODE ? new TypefaceSpan("monospace")
                    : new StyleSpan(mark.kind == NebulaAiMarkdown.ITALIC ? Typeface.ITALIC : Typeface.BOLD);
            rich.setSpan(span, mark.start, mark.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (mark.kind == NebulaAiMarkdown.HEADING) rich.setSpan(new RelativeSizeSpan(1.13f), mark.start, mark.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        view.setLineSpacing(dp(4), 1.03f);
        view.setText(rich); messages.addView(view, new LayoutParams(-1, -2));
        LinearLayout actions = new LinearLayout(getContext()); actions.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        ImageButton copy = icon(R.drawable.msg_copy, text("Копировать ответ", "Copy answer"));
        copy.setOnClickListener(v -> { AndroidUtilities.addToClipboard(raw); NebulaHaptics.tick(v); copy.setColorFilter(theme.primary()); copy.announceForAccessibility(text("Скопировано", "Copied")); Toast.makeText(getContext(), text("Скопировано", "Copied"), Toast.LENGTH_SHORT).show(); copy.postDelayed(() -> { copy.setColorFilter(theme.onSurfaceVariant()); }, 1500); });
        actions.addView(copy, new LayoutParams(dp(44), dp(44)));
        if (raw.contains("\"name\"") && raw.length() <= 4120) {
            try {
                org.json.JSONObject proposed = NebulaAddons.parse(raw);
                TextView review = control(text("Посмотреть дополнение", "Review add-on"));
                review.setOnClickListener(v -> NebulaAddons.review(getContext(), proposed, () -> {}));
                actions.addView(review);
            } catch (Exception ignored) {
                // Ordinary JSON responses are displayed as text.
            }
        }
        LayoutParams params = new LayoutParams(-1, -2); params.topMargin = dp(2); params.bottomMargin = dp(20); messages.addView(actions, params);
        if (!restoring && animations()) { view.setAlpha(0); view.setTranslationY(dp(8)); view.animate().alpha(1).translationY(0).setDuration(220).start(); }
        view.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        // Preserve the start of a long answer instead of jumping to its end.
        if (!restoring) scroll.post(() -> scroll.smoothScrollTo(0, view.getTop()));
    }
    private void waiting() {
        waitingRow = new LinearLayout(getContext()); waitingRow.setGravity(Gravity.CENTER_VERTICAL);
        pulse = new Pulse(getContext()); waitingRow.addView(pulse, new LayoutParams(dp(36), dp(36)));
        waitingText = label(text("Думаю…", "Thinking…"), 15, theme.onSurfaceVariant()); waitingText.setPadding(dp(12), 0, 0, 0);
        waitingText.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE); waitingRow.addView(waitingText);
        messages.addView(waitingRow); bottom();
        final long started = android.os.SystemClock.elapsedRealtime();
        waitingTimer = new Runnable() {
            @Override public void run() {
                if (waitingRow == null || waitingText == null || disposed) return;
                long seconds = (android.os.SystemClock.elapsedRealtime() - started) / 1000;
                waitingText.setText(activeProvider == NebulaAiClient.NANO
                        ? text("Обработка на устройстве · ", "On-device processing · ") + seconds + text(" с", " s")
                        : text("Ожидание ответа · ", "Waiting for response · ") + seconds + text(" с", " s"));
                waitingRow.postDelayed(this, 5000);
            }
        };
        waitingRow.postDelayed(waitingTimer, 5000);
    }
    private void failed(String value, String request) {
        LinearLayout notice = new LinearLayout(getContext()); notice.setOrientation(VERTICAL);
        notice.setPadding(dp(14), dp(12), dp(14), dp(8)); notice.setBackground(shape(theme.surfaceContainer(), 18));
        TextView detail = label(value, 15, theme.onSurfaceVariant()); detail.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        notice.addView(detail, new LayoutParams(-1, -2));
        LinearLayout actions = new LinearLayout(getContext()); actions.setBaselineAligned(false);
        TextView edit = control(text("Изменить запрос", "Edit request")); edit.setMinHeight(dp(44)); edit.setBackground(actionBackground());
        edit.setOnClickListener(v -> { composer.setText(request); composer.setSelection(composer.length()); composer.requestFocus(); AndroidUtilities.showKeyboard(composer); });
        actions.addView(edit, new LayoutParams(0, -2, 1));
        TextView connection = control(text("Подключение", "Connection")); connection.setMinHeight(dp(44)); connection.setBackground(actionBackground());
        connection.setOnClickListener(v -> settings.run());
        LayoutParams connectionParams = new LayoutParams(0, -2, 1); connectionParams.setMarginStart(dp(8)); actions.addView(connection, connectionParams);
        LayoutParams actionsParams = new LayoutParams(-1, -2); actionsParams.topMargin = dp(8); notice.addView(actions, actionsParams);
        LayoutParams params = new LayoutParams(-1, -2); params.bottomMargin = dp(18); messages.addView(notice, params);
        scroll.post(() -> { if (!disposed) scroll.smoothScrollTo(0, notice.getTop()); });
    }
    private void finish() {
        if (streamingAnswer != null) messages.removeView(streamingAnswer);
        streamingAnswer = null;
        active = null; worker = null;
        activeProvider = -1;
        if (waitingRow != null && waitingTimer != null) waitingRow.removeCallbacks(waitingTimer);
        waitingTimer = null; waitingText = null;
        if (pulse != null) pulse.stop();
        if (waitingRow != null) messages.removeView(waitingRow);
        waitingRow = null; pulse = null;
        send.setImageResource(R.drawable.nebula_ai_chat_send); send.setContentDescription(text("Отправить", "Send")); updateSendState();
    }
    private void send() {
        if (disposed || active != null || decoding) return;
        final String message = composer.getText().toString().trim(); if (message.isEmpty()) return;
        if (!NebulaAiAvailability.available()) { settings.run(); return; }
        SharedPreferences p = getContext().getSharedPreferences("nebula_ai_settings", 0);
        final int provider = p.getInt("provider", 0);
        if (provider == NebulaAiClient.NANO && nanoInFlight != null && nanoInFlight.isAlive()) {
            Toast.makeText(getContext(), text("Предыдущий запрос ещё завершается на устройстве", "The previous on-device request is still finishing"), Toast.LENGTH_SHORT).show();
            return;
        }
        final String model = p.getString("model_" + provider, ""), endpoint = p.getString("endpoint", "https://api.openai.com/v1");
        final String jpeg = imageData;
        if (jpeg != null && !NebulaTranslationSettings.connectionIdentity().equals(imageTarget)) {
            clearImage();
            Toast.makeText(getContext(), text("Сервис изменился. Прикрепите фото заново.", "Service changed. Attach the image again."), Toast.LENGTH_LONG).show();
            return;
        }
        if (jpeg != null && (provider == NebulaAiClient.NANO || provider == NebulaAiClient.PERPLEXITY)) {
            Toast.makeText(getContext(), text("Для фото выберите модель с поддержкой изображений", "Choose a vision model for images"), Toast.LENGTH_LONG).show();
            return;
        }
        String selectedRole = NebulaAiRoles.prompt();
        String userInstruction = selectedRole.isEmpty() ? p.getString("prompt", "") : selectedRole;
        boolean local = provider == NebulaAiClient.NANO;
        String context = local ? text("Ты помощник NebulaGram. Отвечай на языке запроса, кратко и точно.", "You are NebulaGram's assistant. Reply concisely in the user's language.")
                : "You are inside NebulaGram for Android, opened from " + origin
                + ". You can see only supplied text and explicitly attached images. Never claim access to other messages or to have made changes.";
        String lower = message.toLowerCase(java.util.Locale.ROOT);
        boolean addon = lower.contains("дополнени") || lower.contains("плагин") || lower.contains("add-on") || lower.contains("addon");
        final String instruction = context + "\n" + userInstruction + (addon ? "\n" + NebulaAddons.SCHEMA : "");
        final NebulaAiClient.Options options = NebulaAiOptions.capture();
        if (provider == NebulaAiClient.NANO && instruction.length() > 4000) {
            Toast.makeText(getContext(), text("Сократите инструкции до 4000 символов для Gemini Nano", "Shorten instructions to 4000 characters for Gemini Nano"), Toast.LENGTH_LONG).show(); settings.run(); return;
        }
        final String key;
        try { key = provider == NebulaAiClient.NANO ? "" : NebulaAiSecrets.read(provider); }
        catch (Exception e) { Toast.makeText(getContext(), text("Введите API-ключ заново", "Re-enter your API key"), Toast.LENGTH_SHORT).show(); settings.run(); return; }
        final String identity = NebulaTranslationSettings.connectionIdentity() + ":" + context + "\n" + userInstruction;
        NebulaAiChats.Chat selectedChat = NebulaAiChats.current();
        if (selectedChat != null && !selectedChat.id.equals(chatId)) restoreChat(selectedChat);
        if (selectedChat != null && !selectedChat.identity.isEmpty() && !selectedChat.identity.equals(identity)) restoreChat(NebulaAiChats.fresh());
        conversation.select(identity);
        final String request;
        try { request = p.getBoolean("use_context", true) ? conversation.request(message, provider == NebulaAiClient.NANO ? 4000 : 49000) : message; }
        catch (IllegalArgumentException e) { Toast.makeText(getContext(), text("Сократите сообщение для выбранной модели", "Shorten this message for the selected model"), Toast.LENGTH_LONG).show(); return; }
        if (completed == 0) messages.removeAllViews();
        cancellationNotice = null;
        while (messages.getChildCount() > 36) messages.removeViewAt(0);
        if (jpeg != null) clearImage();
        user(jpeg == null ? message : "📷 " + message); composer.setText(""); waiting();
        send.setImageResource(R.drawable.nebula_ai_chat_stop); send.setContentDescription(text("Остановить ответ", "Stop response"));
        final NebulaAiClient task = active = new NebulaAiClient();
        updateSendState();
        activeProvider = provider;
        final TextView streaming = streamingAnswer = label("", 16, theme.onSurface());
        final boolean[] streamVisible = {false};
        worker = new Thread(() -> {
            try {
                final String result = NebulaAiChatReply.clean(task.generate(provider, endpoint, key, model, instruction, request, options, jpeg, partial -> AndroidUtilities.runOnUIThread(() -> {
                    if (disposed || active != task) return;
                    if (!streamVisible[0]) { messages.addView(streaming, new LayoutParams(-1, -2)); streamVisible[0] = true; }
                    streaming.setText(NebulaAiChatReply.clean(partial, true));
                    if (waitingText != null) waitingText.setText(text("Получаем ответ…", "Receiving response…"));
                })), false);
                if (result.trim().isEmpty()) throw new IllegalStateException("EMPTY_RESPONSE");
                AndroidUtilities.runOnUIThread(() -> {
                    if (disposed || active != task) return;
                    messages.removeView(streaming); finish(); completed++; conversation.add(message, result); answer(result);
                    NebulaAiChats.append(chatId, identity, message, result);
                    updateChatsLabel();
                    NebulaAiHistory.add(provider == NebulaAiClient.NANO ? "Gemini Nano" : model, message, result);
                });
            } catch (Exception e) {
                final String failure = failure(provider, e);
                AndroidUtilities.runOnUIThread(() -> {
                    if (disposed || active != task) return;
                    messages.removeView(streaming); finish(); completed++; failed(failure, message);
                });
            } finally {
                if (nanoInFlight == Thread.currentThread()) {
                    nanoInFlight = null;
                    AndroidUtilities.runOnUIThread(() -> {
                        if (!disposed && cancellationNotice != null) {
                            cancellationNotice.setText(text("Ответ остановлен. Можно отправить новый запрос.", "Response stopped. You can send another request."));
                            cancellationNotice = null;
                        }
                    });
                }
            }
        }, "NebulaAiChat");
        if (provider == NebulaAiClient.NANO) nanoInFlight = worker;
        worker.start();
    }
    private String failure(int provider, Exception e) {
        String value = e.getMessage() == null ? "" : e.getMessage();
        if (value.startsWith("GEMINI_NANO_DOWNLOAD_REQUIRED")) return text("Скачайте модель в настройках подключения.", "Download the model in connection settings.");
        if (value.startsWith("GEMINI_NANO_DOWNLOADING")) return text("Модель ещё скачивается. Статус — в настройках подключения.", "The model is downloading. Check connection settings for progress.");
        if ("EMPTY_RESPONSE".equals(value)) return text("Модель вернула пустой ответ. Попробуйте изменить запрос.", "The model returned an empty response. Try rephrasing your request.");
        if (provider == NebulaAiClient.NANO) return NebulaNanoAi.responseErrorText(e);
        return text("Не удалось получить ответ. Проверьте подключение, модель и лимиты провайдера.", "Could not get a response. Check the connection, model and provider limits.")
                + (value.matches("HTTP [0-9]{3}") ? " " + value : "");
    }
    private void stop() {
        if (active == null) return;
        NebulaAiClient cancelled = active;
        Thread running = worker;
        int provider = activeProvider;
        finish();
        cancelled.cancel();
        // AICore owns the in-flight inference. Interrupting Future.get and
        // closing its session immediately can tear it down while native work runs.
        if (provider != NebulaAiClient.NANO && running != null) running.interrupt();
        composer.requestFocus();
        boolean draining = provider == NebulaAiClient.NANO && running != null && running.isAlive();
        TextView stopped = label(draining
                ? text("Ответ скрыт. Модель завершает обработку; затем можно отправить новый запрос.", "Response hidden. The model is finishing; you can send a new request afterward.")
                : text("Ответ остановлен. Можно отправить новый запрос.", "Response stopped. You can send another request."), 14, theme.onSurfaceVariant());
        LayoutParams params = new LayoutParams(-1, -2); params.bottomMargin = dp(14); messages.addView(stopped, params);
        cancellationNotice = draining ? stopped : null;
    }
    public void dispose() { disposed = true; clearImage(); if (active != null) active.cancel(); if (worker != null && activeProvider != NebulaAiClient.NANO) worker.interrupt(); finish(); }
    private boolean animations() { return Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled(); }
    private final class Pulse extends View {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        ValueAnimator animation; float phase;
        Pulse(Context c) { super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); update(); }
        @Override protected void onDetachedFromWindow() { stop(); super.onDetachedFromWindow(); }
        @Override public void onWindowFocusChanged(boolean focused) { super.onWindowFocusChanged(focused); if (focused) update(); else stop(); }
        @Override protected void onVisibilityChanged(View view, int visibility) { super.onVisibilityChanged(view, visibility); if (isShown()) update(); else stop(); }
        void update() {
            if (!isAttachedToWindow() || !isShown() || !animations() || animation != null) return;
            animation = ValueAnimator.ofFloat(0, 1); animation.setDuration(1600); animation.setRepeatCount(ValueAnimator.INFINITE);
            animation.addUpdateListener(a -> { phase = (float) a.getAnimatedValue(); invalidate(); }); animation.start();
        }
        void stop() { ValueAnimator running = animation; animation = null; if (running != null) running.cancel(); }
        @Override protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            paint.setShader(new LinearGradient(0, 0, getWidth(), getHeight(), theme.primary(), 0xffbca5ff, Shader.TileMode.CLAMP));
            canvas.save(); canvas.rotate(phase * 90, cx, cy);
            float r = dp(11) * (1 + .14f * (float) Math.sin(phase * Math.PI * 2));
            Path path = new Path(); path.moveTo(cx, cy-r); path.quadTo(cx+2,cy-2,cx+r,cy); path.quadTo(cx+2,cy+2,cx,cy+r);
            path.quadTo(cx-2,cy+2,cx-r,cy); path.quadTo(cx-2,cy-2,cx,cy-r); path.close(); canvas.drawPath(path,paint); canvas.restore();
        }
    }
}
