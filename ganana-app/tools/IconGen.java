import javax.imageio.ImageIO; import java.awt.*; import java.awt.geom.*; import java.awt.image.BufferedImage; import java.io.File;

/** Draws the Ganana icon (same design as res/drawable/ic_launcher_*.xml) as PNGs for the website.
 *  Run from ganana-app/: java -Djava.awt.headless=true tools/IconGen.java ../ganana */
public class IconGen {
    public static void main(String[] a) throws Exception {
        for (int size : new int[]{192, 512}) {
            BufferedImage im = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = im.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double s = size / 72.0; // show the 72-unit visible part of the 108 canvas
            g.setClip(new RoundRectangle2D.Double(0, 0, size, size, size * 0.44, size * 0.44));
            g.setPaint(new GradientPaint(0, 0, new Color(0x137279), size, size, new Color(0x073236)));
            g.fillRect(0, 0, size, size);
            g.scale(s, s); g.translate(-18, -18);
            g.setColor(new Color(0xF2B654)); g.fill(new Ellipse2D.Double(59, 22, 22, 22));
            g.setColor(new Color(0xFFF6E6)); g.fill(new RoundRectangle2D.Double(30, 36, 50, 46, 16, 16));
            Area band = new Area(new RoundRectangle2D.Double(30, 36, 50, 46, 16, 16)); band.intersect(new Area(new Rectangle2D.Double(30, 36, 50, 12)));
            g.setColor(new Color(0xE3962A)); g.fill(band);
            g.setColor(new Color(0x08393D)); g.fill(new RoundRectangle2D.Double(38.5, 31, 7, 10, 3, 3)); g.fill(new RoundRectangle2D.Double(64.5, 31, 7, 10, 3, 3));
            int[][] dots = {{40,56},{50,56},{60,56},{40,65},{50,65},{70,65},{40,74},{50,74},{60,74}};
            g.setColor(new Color(0x0E5C61)); for (int[] d : dots) g.fill(new Ellipse2D.Double(d[0]-3, d[1]-3, 6, 6));
            g.setColor(new Color(0xC4362C)); g.fill(new Ellipse2D.Double(67, 53, 6, 6));
            g.setColor(new Color(0xE3962A)); g.fill(new Ellipse2D.Double(55.8, 60.8, 8.4, 8.4));
            ImageIO.write(im, "png", new File(a[0], "icon-" + size + ".png"));
        }
    }
}
