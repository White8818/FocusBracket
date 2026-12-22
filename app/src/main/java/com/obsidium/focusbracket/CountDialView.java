package com.obsidium.focusbracket;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import java.util.List;

/**
 * 拍摄张数「转盘」：
 * 把可选的张数排在一个圆盘上，当前选中的张数永远停在正上方指针处并高亮，
 * 中央大字显示当前张数；转动拨轮切换时转盘平滑旋转，旧的选中项顺着圆盘转走。
 */
public class CountDialView extends View
{
    private static final long ANIM_DURATION = 180;

    private final Paint           m_paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint.FontMetrics m_fm = new Paint.FontMetrics();
    private final Path            m_path  = new Path();
    private final RectF           m_rect  = new RectF();
    private final float           m_dp;

    private List<Integer> m_values;
    private int           m_index;
    private float         m_cur;                       // 动画中的当前下标，可能是小数
    private float         m_animFrom;
    private long          m_animStart = -ANIM_DURATION;

    public CountDialView(Context context, AttributeSet attrs)
    {
        super(context, attrs);
        m_dp = context.getResources().getDisplayMetrics().density;
    }

    /** 设置候选张数列表和当前选中下标；只有下标变化时才播放旋转动画。 */
    public void setItems(List<Integer> values, int index)
    {
        if (values == null || values.isEmpty() || index < 0 || index >= values.size())
            return;
        final boolean first = m_values == null || m_values.isEmpty();
        if (first)
        {
            m_cur = index;                             // 首次显示直接定位，不播放旋转
        }
        else if (index != m_index)
        {
            m_animFrom = m_cur;
            m_animStart = SystemClock.uptimeMillis();
        }
        m_values = values;
        m_index = index;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas)
    {
        final List<Integer> values = m_values;
        if (values == null || values.isEmpty())
            return;
        final int n = values.size();

        // 旋转动画（三次缓出），每帧重新计算 m_cur
        final long now = SystemClock.uptimeMillis();
        final float t = (now - m_animStart) / (float) ANIM_DURATION;
        if (t < 1f && m_cur != m_index)
        {
            final float u = 1f - t;
            m_cur = m_animFrom + (m_index - m_animFrom) * (1f - u * u * u);
            postInvalidateDelayed(33);
        }
        else
        {
            m_cur = m_index;
        }

        final float w = getWidth();
        final float h = getHeight();
        final float cx = w / 2f;
        final float cy = h / 2f;
        final float R = Math.min(w, h) / 2f - 2f * m_dp;
        final float ringR = R * 0.755f;                // 数字所在圆半径
        final float step = n <= 12 ? 360f / n : 30f;   // 相邻项的夹角

        // 半透明深色底盘
        m_paint.setStyle(Paint.Style.FILL);
        m_paint.setColor(0xB3000000);
        canvas.drawCircle(cx, cy, R, m_paint);

        // 外圈描边
        m_paint.setStyle(Paint.Style.STROKE);
        m_paint.setStrokeWidth(2f * m_dp);
        m_paint.setColor(0x99FFFFFF);
        canvas.drawCircle(cx, cy, R - 1f * m_dp, m_paint);

        // 外圈刻度（每 10° 一条细刻度，每 30° 一条粗刻度）
        for (int k = 0; k < 36; ++k)
        {
            final double a = Math.toRadians(k * 10 - 90);
            final boolean major = k % 3 == 0;
            final float r0 = R - (major ? 12f : 8f) * m_dp;
            final float r1 = R - 4f * m_dp;
            m_paint.setStrokeWidth((major ? 1.8f : 1.2f) * m_dp);
            m_paint.setColor(major ? 0x99FFFFFF : 0x55FFFFFF);
            canvas.drawLine(cx + (float)Math.cos(a) * r0, cy + (float)Math.sin(a) * r0,
                            cx + (float)Math.cos(a) * r1, cy + (float)Math.sin(a) * r1, m_paint);
        }

        // 内圈（中央数值区）
        m_paint.setStrokeWidth(1.5f * m_dp);
        m_paint.setColor(0x40FFFFFF);
        canvas.drawCircle(cx, cy, R * 0.60f, m_paint);

        // 正上方选中项的圆角高亮弧
        final float capW = 19f * m_dp;
        final float halfSweep = Math.min(step * 0.40f, 24f);
        m_rect.set(cx - ringR, cy - ringR, cx + ringR, cy + ringR);
        m_paint.setStrokeWidth(capW);
        m_paint.setStrokeCap(Paint.Cap.ROUND);
        m_paint.setColor(0x40FFD166);
        canvas.drawArc(m_rect, -90f - halfSweep, halfSweep * 2f, false, m_paint);
        m_paint.setStrokeCap(Paint.Cap.BUTT);

        // 顶部指针（尖端指向高亮弧）
        m_path.reset();
        m_path.moveTo(cx, cy - R * 0.865f);
        m_path.lineTo(cx - 6f * m_dp, cy - R + 4f * m_dp);
        m_path.lineTo(cx + 6f * m_dp, cy - R + 4f * m_dp);
        m_path.close();
        m_paint.setStyle(Paint.Style.FILL);
        m_paint.setColor(0xFFFFD166);
        canvas.drawPath(m_path, m_paint);

        // 圆周上的候选张数（多于 12 项时只画当前项附近的 ±5 项）
        m_paint.setTextAlign(Paint.Align.CENTER);
        final int nearest = Math.round(m_cur);
        for (int i = 0; i < n; ++i)
        {
            final float d = Math.abs(i - m_cur);
            if (n > 12 && d > 5f)
                continue;
            final boolean sel = i == nearest;
            final double a = Math.toRadians(-90 + (i - m_cur) * step);
            final float x = cx + (float)Math.cos(a) * ringR;
            final float y = cy + (float)Math.sin(a) * ringR;

            m_paint.setTextSize((sel ? 23f : Math.max(11f, 17f - d * 1.4f)) * m_dp);
            m_paint.setFakeBoldText(sel);
            if (sel)
            {
                m_paint.setColor(0xFFFFD166);
            }
            else
            {
                final int alpha = Math.max(70, Math.round(210 - d * 42f));
                m_paint.setColor((alpha << 24) | 0xFFFFFF);
            }
            m_paint.getFontMetrics(m_fm);
            canvas.drawText(String.valueOf(values.get(i)), x, y - (m_fm.ascent + m_fm.descent) / 2f, m_paint);
        }

        // 中央大号当前张数
        m_paint.setFakeBoldText(true);
        m_paint.setColor(0xFFFFFFFF);
        m_paint.setTextSize(44f * m_dp);
        m_paint.getFontMetrics(m_fm);
        canvas.drawText(String.valueOf(values.get(m_index)), cx,
                cy - 6f * m_dp - (m_fm.ascent + m_fm.descent) / 2f, m_paint);

        m_paint.setFakeBoldText(false);
        m_paint.setColor(0x99FFFFFF);
        m_paint.setTextSize(13f * m_dp);
        m_paint.getFontMetrics(m_fm);
        canvas.drawText("张", cx, cy + 30f * m_dp - (m_fm.ascent + m_fm.descent) / 2f, m_paint);
    }
}