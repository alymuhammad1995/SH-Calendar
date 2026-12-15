import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * The app's adaptive icon the way a launcher draws it: 108dp canvas, the inner 72dp seen through a
 * mask, downsized to 48dp. Two rows: the icon as 2.16.18 shipped it, and as the fix draws it.
 * Also prints where the painted content sits, in dp, so the margins are measured, not judged.
 */
public final class MaskProbe {
    static final int SCALE = 8;
    static final int CANVAS_DP = 108;
    static final int PX = CANVAS_DP * SCALE;
    static final String[] NAMES = {"circle", "squircle", "rounded", "teardrop"};

    public static void main(String[] args) throws Exception {
        BufferedImage before = sheet("res-old");
        BufferedImage after = sheet("res");
        BufferedImage out = new BufferedImage(after.getWidth(), after.getHeight() * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(0x30, 0x30, 0x34));
        g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.drawImage(before, 0, 0, null);
        g.drawImage(after, 0, after.getHeight(), null);
        g.dispose();
        ImageIO.write(out, "png", new File("/downloads/icon-48-before-after.png"));
        System.out.println("wrote /downloads/icon-48-before-after.png (top row: 2.16.18, bottom row: fixed)");
    }

    static BufferedImage sheet(String resDir) throws Exception {
        BufferedImage fg = new BufferedImage(PX, PX, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = fg.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        VectorRender.draw(g, resDir + "/drawable/ic_vword_sat.xml", PX / 2.0, PX / 2.0, PX);
        VectorRender.draw(g, resDir + "/drawable/ic_vnum_01.xml", PX / 2.0, PX / 2.0, PX);
        g.dispose();

        int minX = PX, minY = PX, maxX = -1, maxY = -1;
        for (int y = 0; y < PX; y++) {
            for (int x = 0; x < PX; x++) {
                if ((fg.getRGB(x, y) >>> 24) > 8) {
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }
        System.out.printf("%s content dp: x %.1f..%.1f  y %.1f..%.1f   margin above the word at the mask: %.1f dp%n",
                resDir, minX / (double) SCALE, maxX / (double) SCALE,
                minY / (double) SCALE, maxY / (double) SCALE,
                minY / (double) SCALE - 18.0);

        BufferedImage icon = new BufferedImage(PX, PX, BufferedImage.TYPE_INT_ARGB);
        Graphics2D ig = icon.createGraphics();
        ig.setColor(Color.WHITE);
        ig.fillRect(0, 0, PX, PX);
        ig.drawImage(fg, 0, 0, null);
        ig.dispose();

        BufferedImage sheet = new BufferedImage(NAMES.length * 208, 208, BufferedImage.TYPE_INT_RGB);
        Graphics2D sg = sheet.createGraphics();
        sg.setColor(new Color(0x30, 0x30, 0x34));
        sg.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        for (int i = 0; i < NAMES.length; i++) {
            BufferedImage masked = applyMask(icon, NAMES[i]);
            BufferedImage small = downscale(masked, 48 * 4);
            ImageIO.write(small, "png", new File("/downloads/icon-48-" + NAMES[i] + ".png"));
            sg.drawImage(small, i * 208 + 8, 8, null);
        }
        sg.dispose();
        return sheet;
    }

    static BufferedImage applyMask(BufferedImage icon, String shape) {
        BufferedImage out = new BufferedImage(PX, PX, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setClip(mask(shape));
        g.drawImage(icon, 0, 0, null);
        g.dispose();
        return out;
    }

    static Shape mask(String shape) {
        double c = 54 * SCALE;
        double r = 36 * SCALE;
        if ("circle".equals(shape)) {
            return new Ellipse2D.Double(c - r, c - r, 2 * r, 2 * r);
        }
        if ("rounded".equals(shape)) {
            double corner = 16.2 * SCALE;
            return new RoundRectangle2D.Double(c - r, c - r, 2 * r, 2 * r, 2 * corner, 2 * corner);
        }
        if ("teardrop".equals(shape)) {
            Path2D.Double p = new Path2D.Double();
            p.append(new Ellipse2D.Double(c - r, c - r, 2 * r, 2 * r), false);
            p.append(new Rectangle2D.Double(c - r, c, r, r), false);
            return new Area(p);
        }
        Path2D.Double p = new Path2D.Double();
        for (int i = 0; i <= 720; i++) {
            double t = i * Math.PI / 360.0;
            double ct = Math.cos(t), st = Math.sin(t);
            double x = c + r * Math.signum(ct) * Math.pow(Math.abs(ct), 0.5);
            double y = c + r * Math.signum(st) * Math.pow(Math.abs(st), 0.5);
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.closePath();
        return p;
    }

    static BufferedImage downscale(BufferedImage src, int size) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setColor(new Color(0x30, 0x30, 0x34));
        g.fillRect(0, 0, size, size);
        g.drawImage(src, 0, 0, size, size, null);
        g.dispose();
        return out;
    }
}
