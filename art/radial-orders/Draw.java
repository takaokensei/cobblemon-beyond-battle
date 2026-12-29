import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

// java -Djava.awt.headless=true art/radial-orders/Draw.java radial.png
// 2x transparent UI sheet. Columns: ink, tint mask, focus. Rows: 45°, 67.5°, 90°, hub and glyphs.
public class Draw {
    static final BufferedImage image = new BufferedImage(1296, 896, BufferedImage.TYPE_INT_ARGB);
    static Graphics2D g;
    static void line(float width) {
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }

    static Shape slice(double degrees, int outer, int inner) {
        double half = degrees / 2 - 1.05;
        Path2D ring = new Path2D.Double();
        ring.append(new Arc2D.Double(-outer, -outer, outer*2, outer*2, 90-half, 2*half, Arc2D.OPEN), false);
        ring.append(new Arc2D.Double(-inner, -inner, inner*2, inner*2, 90+half, -2*half, Arc2D.OPEN), true);
        ring.closePath();
        return ring;
    }

    static void sector(int span) {
        double arc = 22.5 * span;
        Shape wedge = slice(arc, 105, 49);
        g.setPaint(new GradientPaint(0,-105,new Color(0x21334b),0,-48,new Color(0x0d1727)));
        g.fill(wedge);
        line(1);
        g.setColor(new Color(0x42536a));
        g.draw(wedge);
        g.translate(216,0);
        g.setPaint(new GradientPaint(0,-104,new Color(255,255,255,64),0,-58,new Color(255,255,255,0)));
        g.fill(wedge);
        g.setColor(Color.WHITE);
        g.fill(slice(arc - 4, 105, 102));
        g.translate(216,0);
        g.setColor(new Color(255,255,255,110));
        g.fill(wedge);
        g.setColor(Color.WHITE);
        line(2);
        g.draw(wedge);
        g.fillPolygon(new int[]{-5,0,5},new int[]{-49,-54,-49},3);
    }

    static void glyph(int i) {
        g.setColor(new Color(0x99fff1));
        line(2);
        switch (i) {
            case 0 -> {
                g.drawPolyline(new int[]{-8,-7,7,8},new int[]{3,8,8,3},4);
                g.drawLine(0,-8,0,3);
                g.drawPolyline(new int[]{-5,0,5},new int[]{-2,3,-2},3);
            }
            case 1 -> {
                g.fillRoundRect(-8,2,16,7,7,7);
                g.fillOval(-9,-5,5,6);
                g.fillOval(-3,-9,6,8);
                g.fillOval(4,-5,5,6);
            }
            case 2 -> {
                g.drawOval(-9,-9,18,18);
                line(3);
                g.drawLine(-3,-3,-3,3);
                g.drawLine(3,-3,3,3);
            }
            case 3 -> {
                g.drawPolyline(new int[]{-9,0,9},new int[]{0,-8,0},3);
                g.drawPolyline(new int[]{-6,-6,-2,-2,2,2,6,6},new int[]{0,8,8,3,3,8,8,0},8);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        g = image.createGraphics();
        g.scale(2,2);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        for (int i=0;i<3;i++) {
            g.translate(108,112*i+108);
            sector(i+2);
            g.translate(-540,-112*i-108);
        }
        g.translate(56,392);
        g.setPaint(new RadialGradientPaint(0,-7,48,new float[]{0,.72f,1},
            new Color[]{new Color(0x36546c),new Color(0x18283d),new Color(0x0d1728)}));
        g.fillOval(-46,-46,92,92);
        line(1);
        g.setColor(new Color(0x699daa));
        g.drawOval(-46,-46,92,92);
        g.translate(72,0);
        for (int i=0;i<4;i++) {
            glyph(i);
            g.translate(32,0);
        }
        g.dispose();
        ImageIO.write(image,"PNG",new File(args[0]));
    }
}
