package io.github.appprivacyprofile;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.InsetDrawable;
import android.os.Build;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Consumer;

final class ZwdUi {
    static final int MATCH = LinearLayout.LayoutParams.MATCH_PARENT;
    static final int WRAP = LinearLayout.LayoutParams.WRAP_CONTENT;

    private ZwdUi() {}

    static LinearLayout column(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    static LinearLayout row(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        return layout;
    }

    static void add(LinearLayout parent, View child, int topMarginDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH, WRAP);
        params.topMargin = ZwdDrawables.dp(parent.getContext(), topMarginDp);
        parent.addView(child, params);
    }

    static LinearLayout card(Context context, LinearLayout parent, int topMarginDp,
                             ZwdDrawables.TornFolioDrawable.Style style, String watermark,
                             boolean stitches, long seed) {
        LinearLayout card = column(context);
        int fillRes = switch (style) {
            case FUNERAL_SLIP -> R.color.talisman_paper;
            case CHARRED_PLAQUE -> R.color.charred_wood;
            case BLOOD_CLOTH -> R.color.accent_soft;
            default -> R.color.surface;
        };
        ZwdDrawables.TornFolioDrawable plate = ZwdDrawables.tornFolio(
                        context, style, fillRes, R.color.outline)
                .seed(seed)
                .watermark(watermark)
                .stitches(stitches);
        card.setBackground(plate);
        card.setPadding(
                ZwdDrawables.dp(context, 16),
                ZwdDrawables.dp(context, 17),
                ZwdDrawables.dp(context, 20),
                ZwdDrawables.dp(context, 22));
        if (parent != null) {
            add(parent, card, topMarginDp);
        }
        return card;
    }

    static TextView heading(Context context, String title, float sp, int colorRes) {
        TextView view = text(context, title, sp, colorRes, true);
        view.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        if (Build.VERSION.SDK_INT >= 28) {
            view.setAccessibilityHeading(true);
        }
        return view;
    }

    static TextView text(Context context, String value, float sp, int colorRes, boolean medium) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(context.getColor(colorRes));
        if (medium) {
            view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        return view;
    }

    static TextView skewBadge(Context context, String label, int fillRes, int textRes, int strokeRes) {
        TextView badge = new TextView(context);
        badge.setText(label);
        badge.setTextSize(11.5f);
        badge.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        badge.setSingleLine(true);
        styleSkewBadge(badge, context, fillRes, textRes, strokeRes, false);
        return badge;
    }

    static void styleSkewBadge(TextView badge, Context context, int fillRes, int textRes,
                               int strokeRes, boolean active) {
        badge.setTextColor(context.getColor(textRes));
        long seed = badge.getText() == null ? 0x5100L : badge.getText().toString().hashCode();
        badge.setBackground(ZwdDrawables.sealChip(context, fillRes, textRes, strokeRes, active, false, seed));
        badge.setPadding(
                ZwdDrawables.dp(context, 10),
                ZwdDrawables.dp(context, 4),
                ZwdDrawables.dp(context, 10),
                ZwdDrawables.dp(context, 4));
    }

    static LinearLayout sectionRibbon(Context context, String sealChar, String title,
                                      View trailing, Runnable onInfoClick) {
        LinearLayout header = row(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setClipChildren(false);
        header.setClipToPadding(false);

        WoodblockSealView sealView = new WoodblockSealView(context, sealChar);
        sealView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams sealLp = new LinearLayout.LayoutParams(
                ZwdDrawables.dp(context, 28), ZwdDrawables.dp(context, 28));
        sealLp.setMarginEnd(ZwdDrawables.dp(context, 10));
        header.addView(sealView, sealLp);

        TextView titleView = heading(context, title, 16.5f, R.color.text_main);
        titleView.setLetterSpacing(0.06f);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        header.addView(titleView, new LinearLayout.LayoutParams(0, WRAP, 1f));

        if (onInfoClick != null) {
            Button tip = new Button(context);
            tip.setText("?");
            tip.setContentDescription("查看「" + title + "」说明");
            tip.setAllCaps(false);
            tip.setStateListAnimator(null);
            tip.setMinWidth(0);
            tip.setMinimumWidth(0);
            tip.setMinHeight(0);
            tip.setMinimumHeight(0);
            tip.setTextSize(12);
            tip.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
            tip.setTextColor(context.getColor(R.color.text_muted));
            tip.setBackground(ZwdDrawables.sealChip(context, R.color.field, R.color.accent,
                    R.color.outline, false, true, title.hashCode()));
            tip.setPadding(0, 0, 0, 0);
            tip.setOnClickListener(v -> onInfoClick.run());
            attachRitualPress(tip);
            LinearLayout.LayoutParams tipLp = new LinearLayout.LayoutParams(
                    ZwdDrawables.dp(context, 34), ZwdDrawables.dp(context, 30));
            tipLp.setMarginStart(ZwdDrawables.dp(context, 6));
            header.addView(tip, tipLp);
        }

        if (trailing != null) {
            LinearLayout.LayoutParams trailParams = new LinearLayout.LayoutParams(WRAP, WRAP);
            trailParams.setMarginStart(ZwdDrawables.dp(context, 8));
            header.addView(trailing, trailParams);
        }
        return header;
    }

    static Button infoTipButton(Context context, String dialogTitle, String dialogDetail) {
        Button tip = new Button(context);
        tip.setText("?");
        tip.setContentDescription("查看说明：" + dialogTitle);
        tip.setAllCaps(false);
        tip.setStateListAnimator(null);
        tip.setMinWidth(0);
        tip.setMinimumWidth(0);
        tip.setMinHeight(0);
        tip.setMinimumHeight(0);
        tip.setTextSize(12);
        tip.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        tip.setTextColor(context.getColor(R.color.text_muted));
        tip.setBackground(ZwdDrawables.sealChip(context, R.color.field, R.color.accent,
                R.color.outline, false, true, dialogTitle.hashCode()));
        tip.setPadding(0, 0, 0, 0);
        tip.setOnClickListener(v -> styleDialog(context,
                dialogBuilder(context, dialogTitle, dialogDetail)
                        .setPositiveButton("知道了", null)
                        .show()));
        attachRitualPress(tip);
        return tip;
    }

    @SuppressLint("ClickableViewAccessibility")
    static void attachRitualPress(View view) {
        final float origRot = view.getRotation();
        final float shiftY = ZwdDrawables.dpF(view.getContext(), 2.0f);
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN -> {
                    if (v.isEnabled()) {
                        v.animate().translationY(shiftY).rotation(origRot + (origRot >= 0 ? -0.9f : 0.9f))
                                .scaleX(0.972f).scaleY(0.972f).setDuration(60).start();
                    }
                }
                case MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        v.animate().translationY(0f).rotation(origRot)
                                .scaleX(1f).scaleY(1f).setDuration(120).start();
            }
            return false;
        });
    }

    static Button button(Context context, String title, Runnable action) {
        Button view = new Button(context);
        view.setText(title);
        view.setAllCaps(false);
        view.setMinHeight(ZwdDrawables.dp(context, 48));
        view.setMinimumHeight(ZwdDrawables.dp(context, 48));
        view.setStateListAnimator(null);
        view.setOnClickListener(v -> action.run());
        attachRitualPress(view);
        return view;
    }

    static void stylePrimary(Button view, Context context) {
        styleBrushButton(view, context, ZwdDrawables.BrushButtonDrawable.Variant.PRIMARY,
                R.color.accent, R.color.on_accent, R.color.ink_hard);
    }

    static void styleSecondary(Button view, Context context) {
        styleBrushButton(view, context, ZwdDrawables.BrushButtonDrawable.Variant.SECONDARY,
                R.color.charred_wood, R.color.text_main, R.color.outline);
    }

    static void styleGhost(Button view, Context context) {
        styleBrushButton(view, context, ZwdDrawables.BrushButtonDrawable.Variant.GHOST,
                0, R.color.text_main, R.color.outline_subtle);
    }

    static void styleDanger(Button view, Context context) {
        styleBrushButton(view, context, ZwdDrawables.BrushButtonDrawable.Variant.DANGER,
                R.color.danger_soft, R.color.danger, R.color.blood_fresh);
    }

    static void styleBrushButton(Button view, Context context, ZwdDrawables.BrushButtonDrawable.Variant variant,
                                 int fillRes, int inkRes, int strokeRes) {
        view.setTextSize(14);
        view.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        view.setTextColor(context.getColor(inkRes));
        long seed = view.getText() == null ? 0x3301L : view.getText().toString().hashCode();
        view.setBackground(ZwdDrawables.brushButton(context, variant, fillRes, inkRes, strokeRes, seed));
        boolean sweep = variant == ZwdDrawables.BrushButtonDrawable.Variant.PRIMARY;
        view.setPadding(
                ZwdDrawables.dp(context, sweep ? 22 : 18),
                ZwdDrawables.dp(context, 10),
                ZwdDrawables.dp(context, sweep ? 22 : 18),
                ZwdDrawables.dp(context, 10));
    }

    static void styleChip(Button chip, Context context, boolean active) {
        chip.setMinHeight(ZwdDrawables.dp(context, 40));
        chip.setMinimumHeight(ZwdDrawables.dp(context, 40));
        chip.setMinWidth(0);
        chip.setMinimumWidth(0);
        chip.setTextSize(12.5f);
        chip.setTypeface(Typeface.create(Typeface.SERIF, active ? Typeface.BOLD : Typeface.NORMAL));
        int fillRes = active ? R.color.accent_deep : R.color.field;
        int textRes = active ? R.color.hero_text : R.color.text_muted;
        int strokeRes = active ? R.color.blood_fresh : R.color.outline;
        chip.setTextColor(context.getColor(textRes));
        long seed = chip.getText() == null ? 0x6601L : chip.getText().toString().hashCode();
        chip.setBackground(ZwdDrawables.sealChip(context, fillRes, active ? R.color.on_accent : R.color.accent,
                strokeRes, active, true, seed));
        chip.setPadding(
                ZwdDrawables.dp(context, 14),
                ZwdDrawables.dp(context, 6),
                ZwdDrawables.dp(context, 14),
                ZwdDrawables.dp(context, 6));
    }

    static EditText inputField(Context context, LinearLayout parent, String label, String hint, int topMarginDp) {
        EditText view = new EditText(context);
        view.setId(View.generateViewId());
        view.setSingleLine(true);
        view.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        view.setTextSize(14.5f);
        view.setTextColor(context.getColor(R.color.text_main));
        view.setHintTextColor(context.getColor(R.color.text_muted));
        view.setHint(hint);
        view.setSelectAllOnFocus(true);
        view.setMinHeight(ZwdDrawables.dp(context, 48));
        long seed = label == null ? 0x1901L : label.hashCode();
        view.setBackground(ZwdDrawables.inkTroughDrawable(context, false, seed));
        view.setPadding(ZwdDrawables.dp(context, 14), ZwdDrawables.dp(context, 8),
                ZwdDrawables.dp(context, 14), ZwdDrawables.dp(context, 10));
        view.setOnFocusChangeListener((field, focused) ->
                field.setBackground(ZwdDrawables.inkTroughDrawable(context, focused, seed)));
        TextView caption = text(context, label, 13f, R.color.text_main, true);
        caption.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        caption.setLabelFor(view.getId());
        add(parent, caption, topMarginDp);
        add(parent, view, 5);
        return view;
    }

    static SearchBoxHolder searchBox(Context context, String hint, Consumer<String> onQueryChanged) {
        return new SearchBoxHolder(context, hint, onQueryChanged);
    }

    static TopBar topBar(Context context, String backLabel, String title, Runnable onBack) {
        return new TopBar(context, backLabel, title, onBack);
    }

    static AlertDialog.Builder dialogBuilder(Context context, String title, String message) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        if (title != null && !title.isEmpty()) {
            LinearLayout titleBox = column(context);
            int h = ZwdDrawables.dp(context, 18);
            int top = ZwdDrawables.dp(context, 16);
            titleBox.setPadding(h, top, h, ZwdDrawables.dp(context, 6));

            LinearLayout titleRow = row(context);
            titleRow.setGravity(Gravity.CENTER_VERTICAL);

            WoodblockSealView seal = new WoodblockSealView(context, title.substring(0, 1));
            LinearLayout.LayoutParams sealParams = new LinearLayout.LayoutParams(
                    ZwdDrawables.dp(context, 24), ZwdDrawables.dp(context, 24));
            sealParams.setMarginEnd(ZwdDrawables.dp(context, 10));
            titleRow.addView(seal, sealParams);

            TextView titleView = heading(context, title, 18, R.color.text_main);
            titleRow.addView(titleView, new LinearLayout.LayoutParams(0, WRAP, 1f));
            titleBox.addView(titleRow);

            add(titleBox, ZwdDrawables.scarDivider(context, title.hashCode()), 4);
            builder.setCustomTitle(titleBox);
        }
        if (message != null) {
            builder.setMessage(message);
        }
        return builder;
    }

    static AlertDialog styleDialog(Context context, AlertDialog dialog) {
        return styleDialog(context, dialog, false);
    }

    static AlertDialog styleDialog(Context context, AlertDialog dialog, boolean danger) {
        Window window = dialog.getWindow();
        if (window != null) {
            window.setDimAmount(0.84f);
            int insetH = ZwdDrawables.dp(context, 12);
            int insetV = ZwdDrawables.dp(context, 16);
            ZwdDrawables.TornFolioDrawable bg = ZwdDrawables.tornFolio(
                            context,
                            danger ? ZwdDrawables.TornFolioDrawable.Style.BLOOD_CLOTH
                                    : ZwdDrawables.TornFolioDrawable.Style.CHARRED_PLAQUE,
                            danger ? R.color.accent_soft : R.color.charred_wood,
                            danger ? R.color.blood_fresh : R.color.outline)
                    .seed(danger ? 0x7799L : 0x7788L)
                    .shadowColor(danger ? R.color.accent_deep : R.color.ink_hard)
                    .shadowOffset(5, 6)
                    .misregistered(danger)
                    .stitches(true)
                    .drips(danger)
                    .bloodSeep(danger ? 0.9f : 0.28f)
                    .crackLevel(danger ? 0.85f : 0.25f)
                    .contentPadding(8, 8, 12, 16);
            window.setBackgroundDrawable(new InsetDrawable(bg, insetH, insetV, insetH, insetV));
        }
        View msgView = dialog.findViewById(android.R.id.message);
        if (msgView instanceof TextView textView) {
            textView.setTextColor(context.getColor(R.color.text_main));
            textView.setTextSize(14.5f);
            textView.setLineSpacing(ZwdDrawables.dpF(context, 3.5f), 1f);
        }
        styleDialogButton(dialog.getButton(AlertDialog.BUTTON_POSITIVE), context,
                danger ? R.color.danger : R.color.blood_fresh, true);
        styleDialogButton(dialog.getButton(AlertDialog.BUTTON_NEGATIVE), context, R.color.text_muted, false);
        styleDialogButton(dialog.getButton(AlertDialog.BUTTON_NEUTRAL), context, R.color.gold, true);
        return dialog;
    }

    private static void styleDialogButton(Button button, Context context, int colorRes, boolean bold) {
        if (button == null) return;
        button.setAllCaps(false);
        button.setTextColor(context.getColor(colorRes));
        button.setTextSize(14.5f);
        button.setTypeface(Typeface.create(Typeface.SERIF, bold ? Typeface.BOLD : Typeface.NORMAL));
    }

    static final class WoodblockSealView extends View {
        private final String glyph;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path sealPath = new Path();
        private final Rect textBounds = new Rect();

        WoodblockSealView(Context context, String glyph) {
            super(context);
            this.glyph = (glyph == null || glyph.isEmpty()) ? "妄" : glyph;
            setRotation(-4.5f);

            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(context.getColor(R.color.accent_deep));

            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeCap(Paint.Cap.ROUND);
            borderPaint.setColor(context.getColor(R.color.blood_fresh));

            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
            textPaint.setTextSize(ZwdDrawables.dpF(context, 13.5f));
            textPaint.setColor(context.getColor(R.color.hero_text));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0f || h <= 0f) return;

            float pad = ZwdDrawables.dpF(getContext(), 1.5f);
            long seed = glyph.hashCode() + 0x5101L;
            ZwdInkEngine.buildTornPaperPath(pad, pad, w - pad, h - pad, seed,
                    ZwdDrawables.dpF(getContext(), 1.2f), 0f, false, sealPath);
            canvas.drawPath(sealPath, fillPaint);
            ZwdInkEngine.drawBrokenInkOutline(canvas, sealPath, seed + 7, borderPaint,
                    ZwdDrawables.dpF(getContext(), 1.2f));

            textPaint.setTextSize(Math.min(w, h) * (glyph.length() > 1 ? 0.38f : 0.56f));
            textPaint.getTextBounds(glyph, 0, glyph.length(), textBounds);
            canvas.drawText(glyph, w * 0.5f, h * 0.5f - textBounds.exactCenterY(), textPaint);
        }
    }

    static final class TopBar {
        final LinearLayout root;
        private final Context context;
        private final Button backButton;
        private final TextView titleView;
        private final TextView badgeView;

        TopBar(Context context, String backLabel, String title, Runnable onBack) {
            this.context = context;
            root = column(context);
            root.setBackground(ZwdDrawables.tornDockDrawable(context, true));

            LinearLayout bar = row(context);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.setMinimumHeight(ZwdDrawables.dp(context, 58));
            bar.setPadding(
                    ZwdDrawables.dp(context, 12),
                    ZwdDrawables.dp(context, 8),
                    ZwdDrawables.dp(context, 14),
                    ZwdDrawables.dp(context, 14));

            backButton = new Button(context);
            backButton.setAllCaps(false);
            backButton.setStateListAnimator(null);
            backButton.setMinHeight(ZwdDrawables.dp(context, 42));
            backButton.setMinimumHeight(ZwdDrawables.dp(context, 42));
            backButton.setMinWidth(0);
            backButton.setMinimumWidth(0);
            backButton.setTextSize(13f);
            backButton.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
            backButton.setTextColor(context.getColor(R.color.text_main));
            backButton.setBackground(ZwdDrawables.sealChip(context, R.color.charred_wood, R.color.blood_fresh,
                    R.color.outline, false, true, 0x1011L));
            backButton.setPadding(ZwdDrawables.dp(context, 12), ZwdDrawables.dp(context, 4),
                    ZwdDrawables.dp(context, 13), ZwdDrawables.dp(context, 5));
            backButton.setOnClickListener(v -> onBack.run());
            attachRitualPress(backButton);
            bar.addView(backButton, new LinearLayout.LayoutParams(WRAP, WRAP));

            titleView = heading(context, title, 16.5f, R.color.text_main);
            titleView.setLetterSpacing(0.05f);
            titleView.setSingleLine(true);
            titleView.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, WRAP, 1f);
            titleParams.setMarginStart(ZwdDrawables.dp(context, 10));
            titleParams.setMarginEnd(ZwdDrawables.dp(context, 8));
            bar.addView(titleView, titleParams);

            badgeView = skewBadge(context, "", R.color.field, R.color.text_muted, R.color.outline);
            badgeView.setVisibility(View.GONE);
            bar.addView(badgeView, new LinearLayout.LayoutParams(WRAP, WRAP));

            root.addView(bar, new LinearLayout.LayoutParams(MATCH, WRAP));
            setBack(backLabel, backLabel);
        }

        void setBack(String label, String contentDescription) {
            backButton.setText(label);
            backButton.setContentDescription(contentDescription);
        }

        void setTitle(String title) {
            titleView.setText(title == null ? "" : title);
        }

        void setBadge(String label, int fillRes, int textRes, int strokeRes) {
            if (label == null || label.isEmpty()) {
                badgeView.setVisibility(View.GONE);
                return;
            }
            badgeView.setText(label);
            styleSkewBadge(badgeView, context, fillRes, textRes, strokeRes, false);
            badgeView.setVisibility(View.VISIBLE);
        }
    }

    static final class SearchBoxHolder {
        final LinearLayout container;
        final EditText input;
        private final Button clearButton;

        SearchBoxHolder(Context context, String hint, Consumer<String> onQueryChanged) {
            container = row(context);
            container.setGravity(Gravity.CENTER_VERTICAL);
            long seed = hint == null ? 0x2201L : hint.hashCode();
            container.setBackground(ZwdDrawables.inkTroughDrawable(context, false, seed));
            container.setMinimumHeight(ZwdDrawables.dp(context, 48));
            container.setPadding(ZwdDrawables.dp(context, 14), 0, ZwdDrawables.dp(context, 6), 0);

            TextView icon = new TextView(context);
            icon.setText("⌕");
            icon.setTextSize(18);
            icon.setTextColor(context.getColor(R.color.blood_fresh));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(WRAP, WRAP);
            iconParams.setMarginEnd(ZwdDrawables.dp(context, 8));
            container.addView(icon, iconParams);

            input = new EditText(context);
            input.setSingleLine(true);
            input.setBackground(null);
            input.setTextSize(14.5f);
            input.setTextColor(context.getColor(R.color.text_main));
            input.setHintTextColor(context.getColor(R.color.text_muted));
            input.setHint(hint);
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
            input.setPadding(0, ZwdDrawables.dp(context, 10), 0, ZwdDrawables.dp(context, 10));
            input.setOnFocusChangeListener((v, focused) ->
                    container.setBackground(ZwdDrawables.inkTroughDrawable(context, focused, seed)));
            container.addView(input, new LinearLayout.LayoutParams(0, WRAP, 1f));

            clearButton = new Button(context);
            clearButton.setText("✕");
            clearButton.setContentDescription("清空搜索");
            clearButton.setAllCaps(false);
            clearButton.setStateListAnimator(null);
            clearButton.setMinHeight(ZwdDrawables.dp(context, 40));
            clearButton.setMinimumHeight(ZwdDrawables.dp(context, 40));
            clearButton.setMinWidth(ZwdDrawables.dp(context, 40));
            clearButton.setMinimumWidth(ZwdDrawables.dp(context, 40));
            clearButton.setTextSize(13);
            clearButton.setTextColor(context.getColor(R.color.text_muted));
            clearButton.setBackground(ZwdDrawables.sealChip(context, 0, R.color.accent, 0, false, true, 0x2202L));
            clearButton.setPadding(0, 0, 0, 0);
            clearButton.setVisibility(View.GONE);
            clearButton.setOnClickListener(v -> input.setText(""));
            container.addView(clearButton, new LinearLayout.LayoutParams(
                    ZwdDrawables.dp(context, 40), ZwdDrawables.dp(context, 40)));

            input.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    String query = s == null ? "" : s.toString();
                    clearButton.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
                    if (onQueryChanged != null) {
                        onQueryChanged.accept(query);
                    }
                }

                @Override public void afterTextChanged(Editable s) {}
            });
        }

        String query() {
            return input.getText().toString();
        }

        void setQuery(String query) {
            input.setText(query == null ? "" : query);
        }
    }
}
