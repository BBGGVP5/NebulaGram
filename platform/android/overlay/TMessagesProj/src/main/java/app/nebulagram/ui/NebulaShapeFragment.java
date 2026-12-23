package app.nebulagram.ui;

import static app.nebulagram.ui.NebulaText.text;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;

/**
 * Форма: единые скругления, форма фото профиля, хвосты у сообщений.
 *
 * <p>Превью стоит над настройками и перерисовывается на каждом движении
 * ползунка: иначе выбирать скругление приходилось бы выходом с экрана и
 * возвратом обратно.
 */
public final class NebulaShapeFragment extends BaseFragment {
    private LinearLayout content;
    private NebulaShapePreview preview;

    @Override
    public View createView(Context context) {
        NebulaTheme theme = NebulaTheme.of(context);
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setTitle(text("Форма", "Shape"));
        actionBar.setBackgroundColor(NebulaSettingsStyle.topPageColor(context));
        actionBar.setTitleColor(theme.onSurface());
        actionBar.setItemsColor(theme.onSurface(), false);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });

        ScrollView scroll = new ScrollView(context);
        NebulaSettingsStyle.applyPageBackground(scroll);
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(12), 0, dp(28));
        scroll.addView(content);
        build(context);
        // Без номера раздела: экран ещё не заведён в поиске настроек, а чужой
        // номер увёл бы длинное нажатие на ссылку не туда.
        return fragmentView = NebulaSettingsLayout.wrap(context, actionBar, scroll);
    }

    private int dp(float value) { return AndroidUtilities.dp(value); }

    private void build(Context context) {
        content.removeAllViews();
        preview = new NebulaShapePreview(context);
        content.addView(preview, new LinearLayout.LayoutParams(-1, -2));

        content.addView(NebulaCard.header(context, text("Единые скругления", "Uniform corners")));
        NebulaCard corners = new NebulaCard(context);
        NebulaExpand details = new NebulaExpand(context, NebulaShape.uniform());
        corners.add(NebulaExtras.toggle(context, R.drawable.msg_customize,
                text("Единые скругления", "Uniform corners"),
                text("Одна форма у карточек, полей и кнопок", "One shape for cards, fields and buttons"),
                NebulaShape.uniform(), enabled -> {
                    NebulaShape.setUniform(enabled);
                    details.expand(enabled);
                    details.invalidate();
                    preview.invalidate();
                }));
        corners.add(details);

        TextView value = new TextView(context);
        value.setTextSize(15);
        value.setTextColor(NebulaTheme.of(context).primary());
        value.setPadding(dp(20), dp(14), dp(20), dp(2));
        details.addView(value);

        SeekBar slider = new NebulaMaterialSlider(context);
        slider.setMax(100);
        slider.setProgress(NebulaShape.roundness());
        slider.setPadding(dp(20), dp(8), dp(20), dp(4));
        details.addView(slider);
        details.addView(stops(context));

        Runnable refresh = () -> {
            value.setText(NebulaShape.roundnessTitle() + "  ·  " + NebulaShape.roundness() + "%");
            preview.invalidate();
        };
        refresh.run();
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) { NebulaShape.setRoundness(progress); refresh.run(); }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        content.addView(corners);

        content.addView(NebulaCard.header(context, text("Шрифт", "Font")));
        NebulaCard font = new NebulaCard(context);
        NebulaRow fontRow = new NebulaRow(context).icon(R.drawable.msg_edit)
                .title(text("Шрифт", "Font")).subtitle(NebulaFont.title(), true)
                .trailing(NebulaRow.TRAIL_CHEVRON);
        fontRow.withClick(v -> presentFragment(new NebulaFontFragment()));
        font.add(fontRow);
        content.addView(font);

        content.addView(NebulaCard.header(context, text("Контейнеры", "Containers")));
        NebulaCard containers = new NebulaCard(context);
        containers.add(NebulaExtras.toggle(context, R.drawable.msg_list,
                text("Своя карточка у каждой строки", "A card for every row"),
                text("Вместо одной карточки на группу", "Instead of one card per group"),
                NebulaShape.separateRows(), enabled -> {
                    NebulaShape.setSeparateRows(enabled);
                    // Карточки создаются при сборке экрана, поэтому его нужно
                    // собрать заново: иначе выбор виден только при следующем входе.
                    build(context);
                }));
        content.addView(containers);

        content.addView(NebulaCard.header(context, text("Плотность", "Density")));
        NebulaCard density = new NebulaCard(context);
        TextView gapValue = new TextView(context);
        gapValue.setTextSize(15);
        gapValue.setTextColor(NebulaTheme.of(context).primary());
        gapValue.setPadding(dp(20), dp(14), dp(20), dp(2));
        density.add(gapValue);
        SeekBar gap = new NebulaMaterialSlider(context);
        gap.setMax(6);
        gap.setProgress(NebulaShape.sectionGap());
        gap.setPadding(dp(20), dp(8), dp(20), dp(14));
        density.add(gap);
        Runnable gapLabel = () -> gapValue.setText(text("Отступы между секциями", "Space between groups")
                + "  ·  " + NebulaShape.sectionGap());
        gapLabel.run();
        gap.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser) return;
                NebulaShape.setSectionGap(progress);
                gapLabel.run();
                // Отступ меняет вёрстку уже открытого экрана: перестроить его
                // на месте честнее, чем показать результат только при возврате.
                content.requestLayout();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        content.addView(density);

        content.addView(NebulaCard.header(context, text("Фото профиля", "Profile photo")));
        NebulaCard shapes = new NebulaCard(context);
        shapes.add(shapePicker(context));
        shapes.add(new NebulaRow(context).title(text("12-гранное печенье (аватары)", "12-Sided Cookie avatars"))
                .subtitle(text("Выразительный волнистый контур Material 3 Expressive",
                        "Expressive scalloped Material 3 silhouette for avatars"), false)
                .trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaShape.cookieAvatars())
                .withClick(v -> {
                    NebulaShape.setCookieAvatars(((NebulaRow) v).toggleChecked());
                    preview.invalidate();
                }));
        shapes.add(new NebulaRow(context).title(text("Хвосты у сообщений", "Message tails"))
                .subtitle(text("Уголок пузыря у последнего сообщения подряд",
                        "The bubble corner on the last message in a row"), false)
                .trailing(NebulaRow.TRAIL_SWITCH).checked(NebulaShape.tails())
                .withClick(v -> NebulaShape.setTails(((NebulaRow) v).toggleChecked())));
        content.addView(shapes);

        content.addView(NebulaFormUi.note(context, text(
                "Форма фото профиля задаётся радиусами углов, поэтому в списке нет срезанных углов — их радиусом не нарисовать. Проценты закругления из «Оформления» остаются главными: форма подчиняется им.",
                "Profile photo shapes are corner radii, so cut corners are not offered — a radius cannot draw them. The corner percentage in Appearance stays in charge; the shape follows it.")));
    }

    /** Подписи ступеней под ползунком — тех же, по которым названа текущая. */
    private View stops(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(22), 0, dp(22), dp(12));
        String[] names = {text("Прямые", "Straight"), text("Мягкие", "Soft"),
                text("Сквиркл", "Squircle"), text("Круглые", "Round")};
        for (int i = 0; i < names.length; i++) {
            TextView label = new TextView(context);
            label.setText(names[i]);
            label.setTextSize(11);
            label.setTextColor(NebulaTheme.of(context).onSurfaceVariant());
            label.setGravity(i == 0 ? Gravity.LEFT : i == names.length - 1 ? Gravity.RIGHT : Gravity.CENTER);
            row.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        return row;
    }

    private View shapePicker(Context context) {
        LinearLayout grid = new LinearLayout(context);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(6), dp(8), dp(6), dp(8));
        final int columns = 3;
        final ShapeOption[] options = new ShapeOption[NebulaShape.shapeCount()];
        final int current = NebulaShape.avatarShape();
        for (int first = 0; first < options.length; first += columns) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setBaselineAligned(false);
            row.setWeightSum(columns);
            for (int index = first; index < Math.min(first + columns, options.length); index++) {
                final int shape = index;
                ShapeOption option = new ShapeOption(context, shape);
                options[shape] = option;
                option.setActive(shape == current);
                option.setOnClickListener(v -> {
                    int previous = NebulaShape.avatarShape();
                    if (shape == previous) return;
                    NebulaShape.setAvatarShape(shape);
                    options[previous].setActive(false);
                    options[shape].setActive(true);
                    preview.invalidate();
                });
                row.addView(option, new LinearLayout.LayoutParams(0, -1, 1f));
            }
            grid.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        return grid;
    }

    /** One focus target for both the shape and its always visible, wrapping name. */
    private final class ShapeOption extends LinearLayout {
        private final ShapeSample sample;
        private final TextView label;

        ShapeOption(Context context, int shape) {
            super(context);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            setPadding(0, dp(4), 0, dp(6));
            setFocusable(true);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);

            GradientDrawable mask = new GradientDrawable();
            mask.setColor(0xFFFFFFFF);
            mask.setCornerRadius(NebulaShape.radius(14));
            setBackground(new RippleDrawable(ColorStateList.valueOf(
                    NebulaTheme.stateLayer(NebulaTheme.of(context).primary(), .18f)), null, mask));

            sample = new ShapeSample(context, shape);
            sample.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(sample, new LinearLayout.LayoutParams(dp(54), dp(54)));

            label = new TextView(context);
            label.setText(NebulaShape.shapeTitle(shape));
            label.setTextSize(12);
            label.setPadding(dp(3), 0, dp(3), 0);
            label.setGravity(Gravity.CENTER);
            label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(label, new LinearLayout.LayoutParams(-1, -2));
        }

        void setActive(boolean active) {
            NebulaTheme theme = NebulaTheme.of(getContext());
            setSelected(active);
            setContentDescription(label.getText() + (active ? text(", выбрано", ", selected") : ""));
            label.setTextColor(active ? theme.primary() : theme.onSurfaceVariant());
            sample.invalidate();
        }
    }

    /** Одна плитка выбора: сама форма плюс рамка, когда она выбрана. */
    private final class ShapeSample extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private final Path path = new Path();
        private final float[] radii = new float[8];
        private final int shape;

        ShapeSample(Context context, int shape) {
            super(context);
            this.shape = shape;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            NebulaTheme theme = NebulaTheme.of(getContext());
            boolean active = NebulaShape.avatarShape() == shape;
            if (active) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2));
                paint.setColor(theme.primary());
                bounds.set(dp(1), dp(1), getWidth() - dp(1), getHeight() - dp(1));
                float frame = NebulaShape.radius(16);
                canvas.drawRoundRect(bounds, frame, frame, paint);
                paint.setStyle(Paint.Style.FILL);
            }
            float side = Math.min(getWidth(), getHeight()) - dp(20);
            float[] factors = NebulaShape.cornerFactors(shape);
            for (int i = 0; i < 4; i++) {
                float corner = side * .5f * factors[i];
                radii[i * 2] = corner;
                radii[i * 2 + 1] = corner;
            }
            float left = (getWidth() - side) / 2f, top = (getHeight() - side) / 2f;
            bounds.set(left, top, left + side, top + side);
            path.reset();
            path.addRoundRect(bounds, radii, Path.Direction.CW);
            paint.setColor(active ? theme.primary() : NebulaTheme.stateLayer(theme.onSurface(), .20f));
            canvas.drawPath(path, paint);
        }
    }
}
