package x.h0000000000000000.inj;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

/**
 * 3x3 pattern lock. Draws the dots, tracks the finger, and reports the visited cells as a
 * digit string ("0124678") once the finger is lifted.
 */
final class PatternView extends View {

    interface Listener {
        void onPattern(String pattern);
    }

    private static final int COLS = 3;
    private static final int ROWS = 3;

    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final boolean[] used = new boolean[COLS * ROWS];
    private final StringBuilder pattern = new StringBuilder();

    private float cell;
    private float originX;
    private float originY;
    private float fingerX;
    private float fingerY;
    private boolean drawing;
    private int color = 0xFFFFFDF8;
    private int accent = 0xFFD9733B;
    private Listener listener;

    PatternView(Context context) {
        super(context);
        setFocusable(true);
        dotPaint.setStyle(Paint.Style.FILL);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(Ui.dp(context, 2));
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(Ui.dp(context, 4));
        linePaint.setStrokeCap(Paint.Cap.ROUND);
    }

    void setColors(int color, int accent) {
        this.color = color;
        this.accent = accent;
        invalidate();
    }

    void setListener(Listener listener) {
        this.listener = listener;
    }

    void reset() {
        pattern.setLength(0);
        for (int i = 0; i < used.length; i++) {
            used[i] = false;
        }
        drawing = false;
        path.reset();
        invalidate();
    }

    String pattern() {
        return pattern.toString();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int size = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        if (height > 0 && height < size) {
            size = height;
        }
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        cell = Math.min(w, h) / (float) COLS;
        originX = (w - cell * COLS) / 2f;
        originY = (h - cell * ROWS) / 2f;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        dotPaint.setColor(Ui.withAlpha(color, 0.18f));
        ringPaint.setColor(Ui.withAlpha(color, 0.28f));
        linePaint.setColor(accent);
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                float cx = originX + cell * (col + 0.5f);
                float cy = originY + cell * (row + 0.5f);
                canvas.drawCircle(cx, cy, cell * 0.30f, ringPaint);
                canvas.drawCircle(cx, cy, used[row * COLS + col] ? cell * 0.16f : cell * 0.10f, dotPaint);
                if (used[row * COLS + col]) {
                    canvas.drawCircle(cx, cy, cell * 0.30f, linePaint);
                }
            }
        }
        if (drawing) {
            canvas.drawPath(path, linePaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (cell <= 0) {
            return false;
        }
        fingerX = event.getX();
        fingerY = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                reset();
                drawing = true;
                path.moveTo(fingerX, fingerY);
                addPoint(fingerX, fingerY);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (drawing) {
                    path.lineTo(fingerX, fingerY);
                    addPoint(fingerX, fingerY);
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (drawing) {
                    drawing = false;
                    invalidate();
                    if (listener != null) {
                        listener.onPattern(pattern.toString());
                    }
                }
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void addPoint(float x, float y) {
        int col = (int) Math.floor((x - originX) / cell);
        int row = (int) Math.floor((y - originY) / cell);
        if (col < 0 || col >= COLS || row < 0 || row >= ROWS) {
            return;
        }
        int index = row * COLS + col;
        if (used[index]) {
            return;
        }
        float cx = originX + cell * (col + 0.5f);
        float cy = originY + cell * (row + 0.5f);
        float dx = x - cx;
        float dy = y - cy;
        if (Math.sqrt(dx * dx + dy * dy) > cell * 0.42f) {
            return;
        }
        used[index] = true;
        pattern.append((char) ('0' + index));
    }
}
