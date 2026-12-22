package br.com.francoscorporation.loteria;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.Locale;

/** Cartão nativo com dezenas desenhadas em bolas e leitura completa por acessibilidade. */
public final class GameCardView extends View {
    private static final Locale PORTUGUESE = new Locale("pt", "BR");

    private final float density = getResources().getDisplayMetrics().density;
    private final float scaledDensity = getResources().getDisplayMetrics().scaledDensity;
    private final float horizontalPadding = dp(18);
    private final float verticalPadding = dp(18);
    private final float ballSize = dp(40) * Math.max(1, scaledDensity / density);
    private final float ballGap = dp(7);
    private final float titleGap = dp(14);
    private final float cornerRadius = dp(20);
    private final Paint cardPaint = paint(Paint.Style.FILL);
    private final Paint borderPaint = paint(Paint.Style.STROKE);
    private final Paint accentPaint = paint(Paint.Style.FILL);
    private final Paint focusPaint = paint(Paint.Style.STROKE);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint numberPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private int[] numbers = new int[0];
    private String title = "";
    private int accentColor = Color.TRANSPARENT;

    public GameCardView(Context context, AttributeSet attributes) {
        super(context, attributes);
        cardPaint.setColor(Color.WHITE);
        borderPaint.setColor(0xFFE4DDE9);
        borderPaint.setStrokeWidth(dp(1));
        focusPaint.setColor(0xFF35243F);
        focusPaint.setStrokeWidth(dp(2));
        titlePaint.setColor(0xFF2B2231);
        titlePaint.setTextSize(17 * scaledDensity);
        titlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        numberPaint.setColor(Color.WHITE);
        numberPaint.setTextAlign(Paint.Align.CENTER);
        numberPaint.setTextSize(14 * scaledDensity);
        numberPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        setFocusable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setElevation(dp(2));
        setClipToOutline(true);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), cornerRadius);
            }
        });
    }

    public void setGame(int gameNumber, int[] game, int color) {
        title = getContext().getString(R.string.game_label, gameNumber);
        numbers = game.clone();
        accentColor = color;
        accentPaint.setColor(color);
        StringBuilder description = new StringBuilder(title).append(": ");
        for (int index = 0; index < numbers.length; index++) {
            if (index > 0) description.append(", ");
            description.append(String.format(PORTUGUESE, "%02d", numbers[index]));
        }
        setContentDescription(description);
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desiredWidth = (int) dp(320);
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int width = widthMode == MeasureSpec.EXACTLY ? widthSize
                : widthMode == MeasureSpec.AT_MOST ? Math.min(desiredWidth, widthSize) : desiredWidth;
        float available = Math.max(ballSize, width - 2 * horizontalPadding);
        int columns = Math.max(1, (int) ((available + ballGap) / (ballSize + ballGap)));
        int rows = Math.max(1, (numbers.length + columns - 1) / columns);
        Paint.FontMetrics titleMetrics = titlePaint.getFontMetrics();
        float titleHeight = titleMetrics.descent - titleMetrics.top;
        int desiredHeight = (int) Math.ceil(2 * verticalPadding + titleHeight + titleGap
                + rows * ballSize + (rows - 1) * ballGap);
        setMeasuredDimension(resolveSize(width, widthMeasureSpec),
                resolveSize(desiredHeight, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float halfBorder = borderPaint.getStrokeWidth() / 2;
        bounds.set(halfBorder, halfBorder, getWidth() - halfBorder, getHeight() - halfBorder);
        canvas.drawRoundRect(bounds, cornerRadius, cornerRadius, cardPaint);
        canvas.drawRoundRect(bounds, cornerRadius, cornerRadius, borderPaint);
        canvas.drawRoundRect(0, 0, getWidth(), dp(5), dp(3), dp(3), accentPaint);

        float titleX = horizontalPadding;
        float titleBaseline = verticalPadding - titlePaint.getFontMetrics().top;
        canvas.drawText(title, titleX, titleBaseline, titlePaint);

        float available = Math.max(ballSize, getWidth() - 2 * horizontalPadding);
        int columns = Math.max(1, (int) ((available + ballGap) / (ballSize + ballGap)));
        float usedWidth = columns * ballSize + (columns - 1) * ballGap;
        float startX = horizontalPadding + Math.max(0, (available - usedWidth) / 2);
        float titleHeight = titlePaint.getFontMetrics().descent - titlePaint.getFontMetrics().top;
        float startY = verticalPadding + titleHeight + titleGap;
        Paint.FontMetrics numberMetrics = numberPaint.getFontMetrics();
        for (int index = 0; index < numbers.length; index++) {
            int column = index % columns;
            int row = index / columns;
            float left = startX + column * (ballSize + ballGap);
            float top = startY + row * (ballSize + ballGap);
            float centerX = left + ballSize / 2;
            float centerY = top + ballSize / 2;
            canvas.drawCircle(centerX, centerY, ballSize / 2, accentPaint);
            canvas.drawText(String.format(PORTUGUESE, "%02d", numbers[index]), centerX,
                    centerY - (numberMetrics.ascent + numberMetrics.descent) / 2, numberPaint);
        }
        if (isFocused()) {
            bounds.set(dp(3), dp(3), getWidth() - dp(3), getHeight() - dp(3));
            canvas.drawRoundRect(bounds, cornerRadius - dp(2), cornerRadius - dp(2), focusPaint);
        }
    }

    @Override
    protected void onFocusChanged(boolean focused, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(focused, direction, previouslyFocusedRect);
        invalidate();
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.TextView");
    }

    int getBallCountForTests() {
        return numbers.length;
    }

    int[] getNumbersForTests() {
        return numbers.clone();
    }

    int getAccentColorForTests() {
        return accentColor;
    }

    private float dp(float value) {
        return value * density;
    }

    private static Paint paint(Paint.Style style) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(style);
        return paint;
    }
}
