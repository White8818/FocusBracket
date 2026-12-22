import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import java.util.List;

/** 在桌面上用与 CountDialView 相同的几何参数模拟张数转盘，用于核对排版（非应用代码）。 */
public class DialPreview {
    static void draw(Graphics2D g, int ox, int oy, int sizePx, double dp, List<Integer> values, int index) {
        Graphics2D c = (Graphics2D) g.create();
        c.translate(ox, oy);
        double cx = sizePx / 2.0, cy = sizePx / 2.0, R = sizePx / 2.0 - 2 * dp;
        double ringR = R * 0.755;
        int n = values.size();
        double step = n <= 12 ? 360.0 / n : 30.0;
        c.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        c.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        // 底盘
        c.setColor(new Color(0, 0, 0, 0xB3));
        c.fill(new Ellipse2D.Double(cx - R, cy - R, 2 * R, 2 * R));
        // 外圈
        c.setColor(new Color(255, 255, 255, 0x99));
        c.setStroke(new BasicStroke((float) (2 * dp)));
        c.draw(new Ellipse2D.Double(cx - (R - dp), cy - (R - dp), 2 * (R - dp), 2 * (R - dp)));
        // 刻度
        for (int k = 0; k < 36; k++) {
            double a = Math.toRadians(k * 10 - 90);
            boolean major = k % 3 == 0;
            double r0 = R - (major ? 12 : 8) * dp, r1 = R - 4 * dp;
            c.setColor(major ? new Color(255, 255, 255, 0x99) : new Color(255, 255, 255, 0x55));
            c.setStroke(new BasicStroke((float) ((major ? 1.8 : 1.2) * dp), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
            c.draw(new Line2D.Double(cx + Math.cos(a) * r0, cy + Math.sin(a) * r0, cx + Math.cos(a) * r1, cy + Math.sin(a) * r1));
        }
        // 内圈
        c.setColor(new Color(255, 255, 255, 0x40));
        c.setStroke(new BasicStroke((float) (1.5 * dp)));
        c.draw(new Ellipse2D.Double(cx - R * 0.6, cy - R * 0.6, R * 1.2, R * 1.2));
        // 高亮弧
        double halfSweep = Math.min(step * 0.40, 24);
        Path2D p = new Path2D.Double();
        for (int i = 0; i <= 16; i++) {
            double a = Math.toRadians(-90 - halfSweep + 2 * halfSweep * i / 16.0);
            double x = cx + Math.cos(a) * ringR, y = cy + Math.sin(a) * ringR;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        c.setColor(new Color(0xFF, 0xD1, 0x66, 0x40));
        c.setStroke(new BasicStroke((float) (19 * dp), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        c.draw(p);
        // 指针
        Path2D t = new Path2D.Double();
        t.moveTo(cx, cy - R * 0.865);
        t.lineTo(cx - 6 * dp, cy - R + 4 * dp);
        t.lineTo(cx + 6 * dp, cy - R + 4 * dp);
        t.closePath();
        c.setColor(new Color(0xFFD166));
        c.fill(t);
        // 圆周数字
        Font base = new Font("PingFang SC", Font.PLAIN, 12);
        for (int i = 0; i < n; i++) {
            double d = Math.abs(i - index);
            if (n > 12 && d > 5) continue;
            boolean sel = i == index;
            double a = Math.toRadians(-90 + (i - index) * step);
            double x = cx + Math.cos(a) * ringR, y = cy + Math.sin(a) * ringR;
            float fs = (float) ((sel ? 23 : Math.max(11, 17 - d * 1.4)) * dp);
            c.setFont(base.deriveFont(sel ? Font.BOLD : Font.PLAIN, fs));
            int alpha = sel ? 255 : (int) Math.max(70, Math.round(210 - d * 42));
            c.setColor(sel ? new Color(0xFFD166) : new Color(255, 255, 255, alpha));
            FontMetrics fm = c.getFontMetrics();
            String s = String.valueOf(values.get(i));
            c.drawString(s, (float) (x - fm.stringWidth(s) / 2.0), (float) (y + (fm.getAscent() - fm.getDescent()) / 2.0));
        }
        // 中央
        Font bold = base.deriveFont(Font.BOLD, (float) (44 * dp));
        c.setFont(bold);
        FontMetrics fm = c.getFontMetrics();
        String s = String.valueOf(values.get(index));
        c.setColor(Color.WHITE);
        c.drawString(s, (float) (cx - fm.stringWidth(s) / 2.0), (float) (cy - 6 * dp + (fm.getAscent() - fm.getDescent()) / 2.0));
        c.setFont(base.deriveFont(Font.PLAIN, (float) (13 * dp)));
        fm = c.getFontMetrics();
        c.setColor(new Color(255, 255, 255, 0x99));
        c.drawString("张", (float) (cx - fm.stringWidth("张") / 2.0), (float) (cy + 30 * dp + (fm.getAscent() - fm.getDescent()) / 2.0));
        c.dispose();
    }

    public static void main(String[] args) throws Exception {
        int size = 460;
        BufferedImage img = new BufferedImage(size * 2 + 30, size + 20, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        // 模拟相机取景画面背景（偏暗的户外场景色）
        g.setPaint(new GradientPaint(0, 0, new Color(90, 120, 90), 0, size, new Color(40, 50, 45)));
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        double dp = 1.3;
        List<Integer> small = Arrays.asList(3, 4, 5, 7, 9, 12, 17, 25, 40, 80);
        List<Integer> dense = new ArrayList<Integer>();
        for (int i = 0; i < 46; i++) dense.add(3 + i * 2 + (i > 20 ? i : 0)); // 近似真实的长列表
        draw(g, 10, 10, size, dp, small, 2);
        draw(g, size + 20, 10, size, dp, dense, 1);
        g.dispose();
        ImageIO.write(img, "png", new File(args[0]));
        System.out.println("ok");
    }
}
