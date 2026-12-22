package br.com.francoscorporation.loteria;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import androidx.core.content.ContextCompat;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowCanvas;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class GameCardViewTest {
    @Test
    public void cinquentaBolasSaoMedidasEDesenhadasDentroDoCartao() {
        Context context = ApplicationProvider.getApplicationContext();
        GameCardView card = new GameCardView(context, null);
        int[] numbers = new int[50];
        for (int index = 0; index < numbers.length; index++) numbers[index] = index;
        int accent = ContextCompat.getColor(context, R.color.lotomania);
        card.setGame(1, numbers, accent);
        float density = context.getResources().getDisplayMetrics().density;
        int width = Math.round(320 * density);

        card.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        card.layout(0, 0, card.getMeasuredWidth(), card.getMeasuredHeight());
        Bitmap bitmap = Bitmap.createBitmap(width, card.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        card.draw(canvas);
        ShadowCanvas shadow = shadowOf(canvas);
        ShadowCanvas.CirclePaintHistoryEvent lastBall =
                shadow.getDrawnCircle(shadow.getCirclePaintHistoryCount() - 1);

        assertTrue(card.getMeasuredHeight() > width);
        assertEquals(50, shadow.getCirclePaintHistoryCount());
        assertEquals(accent, lastBall.paint.getColor());
        assertTrue(lastBall.centerX + lastBall.radius <= width);
        assertTrue(lastBall.centerY + lastBall.radius <= card.getMeasuredHeight());
        assertEquals(50, card.getBallCountForTests());
    }
}
