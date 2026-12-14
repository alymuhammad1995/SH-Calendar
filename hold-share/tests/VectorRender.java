import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/** Renders a vector drawable at a given pixel size, straight from its path data. */
public final class VectorRender {
    public static void main(String[] args) throws Exception {
        String file = args[0];
        int size = Integer.parseInt(args[1]);
        String out = args[2];
        String xml = new String(Files.readAllBytes(new File(file).toPath()), StandardCharsets.UTF_8);
        double vw = Double.parseDouble(attr(xml, "viewportWidth"));
        double vh = Double.parseDouble(attr(xml, "viewportHeight"));
        int w = size, h = (int) Math.round(size * vh / vw);

        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(args.length > 3 ? new Color((int) Long.parseLong(args[3], 16), true) : Color.WHITE);
        g.fillRect(0, 0, w, h);

        Matcher m = Pattern.compile("<path([^>]*)/>").matcher(xml);
        while (m.find()) {
            String tag = m.group(1);
            String color = attr(tag, "fillColor");
            Path2D.Float shape = parse(attr(tag, "pathData"));
            double scale = w / vw;
            g.setColor(new Color((int) Long.parseLong(color.substring(1), 16), true));
            g.fill(shape.createTransformedShape(java.awt.geom.AffineTransform.getScaleInstance(scale, scale)));
        }
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
    }

    static String attr(String xml, String name) {
        Matcher m = Pattern.compile("android:" + name + "=\"([^\"]*)\"").matcher(xml);
        if (!m.find()) throw new IllegalArgumentException("no " + name);
        return m.group(1);
    }

    static Path2D.Float parse(String d) {
        Path2D.Float p = new Path2D.Float(Path2D.WIND_NON_ZERO);
        Matcher m = Pattern.compile("([MmLlHhVvQqCcZz])|(-?[0-9]*\\.?[0-9]+)").matcher(d);
        char cmd = 0;
        double cx = 0, cy = 0, sx = 0, sy = 0;
        java.util.List<Double> nums = new java.util.ArrayList<Double>();
        while (m.find()) {
            if (m.group(1) != null) {
                cmd = m.group(1).charAt(0);
                if (cmd == 'Z' || cmd == 'z') { p.closePath(); cx = sx; cy = sy; }
                continue;
            }
            nums.add(Double.parseDouble(m.group(2)));
            int need = (cmd == 'H' || cmd == 'h' || cmd == 'V' || cmd == 'v') ? 1
                    : (cmd == 'Q' || cmd == 'q') ? 4 : (cmd == 'C' || cmd == 'c') ? 6 : 2;
            if (nums.size() < need) continue;
            boolean rel = Character.isLowerCase(cmd);
            char up = Character.toUpperCase(cmd);
            if (up == 'M') {
                double x = nums.get(0), y = nums.get(1);
                if (rel) { x += cx; y += cy; }
                p.moveTo(x, y); cx = sx = x; cy = sy = y;
                cmd = rel ? 'l' : 'L';
            } else if (up == 'L') {
                double x = nums.get(0), y = nums.get(1);
                if (rel) { x += cx; y += cy; }
                p.lineTo(x, y); cx = x; cy = y;
            } else if (up == 'H') {
                double x = nums.get(0);
                if (rel) x += cx;
                p.lineTo(x, cy); cx = x;
            } else if (up == 'V') {
                double y = nums.get(0);
                if (rel) y += cy;
                p.lineTo(cx, y); cy = y;
            } else if (up == 'Q') {
                double x1 = nums.get(0), y1 = nums.get(1), x = nums.get(2), y = nums.get(3);
                if (rel) { x1 += cx; y1 += cy; x += cx; y += cy; }
                p.quadTo(x1, y1, x, y); cx = x; cy = y;
            } else if (up == 'C') {
                double x1 = nums.get(0), y1 = nums.get(1), x2 = nums.get(2), y2 = nums.get(3);
                double x = nums.get(4), y = nums.get(5);
                if (rel) { x1 += cx; y1 += cy; x2 += cx; y2 += cy; x += cx; y += cy; }
                p.curveTo(x1, y1, x2, y2, x, y); cx = x; cy = y;
            }
            nums.clear();
        }
        return p;
    }
}
