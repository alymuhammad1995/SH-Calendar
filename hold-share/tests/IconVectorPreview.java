import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/**
 * Renders the launcher icon's adaptive foreground from the vector files themselves, at a given
 * pixel size. Not a mock-up of the drawing: it parses the same path data Android will parse, so a
 * broken outline or a wrong position would show up here.
 */
public final class IconVectorPreview {

    public static void main(String[] args) throws Exception {
        int size = Integer.parseInt(args[0]);
        String out = args[1];
        String word = args.length > 2 ? args[2] : "ic_vword_mon";
        String num = args.length > 3 ? args[3] : "ic_vnum_14";

        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        // the adaptive icon's background layer is a plain white rectangle
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, size, size);
        draw(g, "res/drawable/" + word + ".xml", size);
        draw(g, "res/drawable/" + num + ".xml", size);
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out + " (" + size + "x" + size + ")");
    }

    static void draw(Graphics2D g, String file, int size) throws Exception {
        String xml = new String(Files.readAllBytes(new File(file).toPath()), StandardCharsets.UTF_8);
        String path = attr(xml, "pathData");
        String color = attr(xml, "fillColor");
        Path2D.Float shape = parse(path);
        double scale = size / 108.0;   // the viewport the vectors are authored in
        g.setColor(new Color((int) Long.parseLong(color.substring(1), 16), true));
        g.fill(shape.createTransformedShape(
                java.awt.geom.AffineTransform.getScaleInstance(scale, scale)));
    }

    static String attr(String xml, String name) {
        Matcher m = Pattern.compile("android:" + name + "=\"([^\"]*)\"").matcher(xml);
        if (!m.find()) throw new IllegalArgumentException("no " + name);
        return m.group(1);
    }

    /** The subset of SVG path syntax the generated vectors use. */
    static Path2D.Float parse(String d) {
        Path2D.Float p = new Path2D.Float(Path2D.WIND_NON_ZERO);
        Matcher m = Pattern.compile("([MmLlHhVvQqCcZz])|(-?[0-9]*\\.?[0-9]+)").matcher(d);
        char cmd = 0;
        double cx = 0, cy = 0, sx = 0, sy = 0;
        java.util.List<Double> nums = new java.util.ArrayList<Double>();
        while (m.find()) {
            if (m.group(1) != null) {
                cmd = m.group(1).charAt(0);
                if (cmd == 'Z' || cmd == 'z') {
                    p.closePath();
                    cx = sx; cy = sy;
                }
                continue;
            }
            nums.add(Double.parseDouble(m.group(2)));
            int need = (cmd == 'H' || cmd == 'h' || cmd == 'V' || cmd == 'v') ? 1
                    : (cmd == 'Q' || cmd == 'q') ? 4
                    : (cmd == 'C' || cmd == 'c') ? 6 : 2;
            if (nums.size() < need) continue;
            boolean rel = Character.isLowerCase(cmd);
            char up = Character.toUpperCase(cmd);
            if (up == 'M') {
                double x = nums.get(0), y = nums.get(1);
                if (rel) { x += cx; y += cy; }
                p.moveTo(x, y);
                cx = sx = x; cy = sy = y;
                cmd = rel ? 'l' : 'L';
            } else if (up == 'L') {
                double x = nums.get(0), y = nums.get(1);
                if (rel) { x += cx; y += cy; }
                p.lineTo(x, y);
                cx = x; cy = y;
            } else if (up == 'H') {
                double x = nums.get(0);
                if (rel) x += cx;
                p.lineTo(x, cy);
                cx = x;
            } else if (up == 'V') {
                double y = nums.get(0);
                if (rel) y += cy;
                p.lineTo(cx, y);
                cy = y;
            } else if (up == 'Q') {
                double x1 = nums.get(0), y1 = nums.get(1), x = nums.get(2), y = nums.get(3);
                if (rel) { x1 += cx; y1 += cy; x += cx; y += cy; }
                p.quadTo(x1, y1, x, y);
                cx = x; cy = y;
            } else if (up == 'C') {
                double x1 = nums.get(0), y1 = nums.get(1), x2 = nums.get(2), y2 = nums.get(3);
                double x = nums.get(4), y = nums.get(5);
                if (rel) { x1 += cx; y1 += cy; x2 += cx; y2 += cy; x += cx; y += cy; }
                p.curveTo(x1, y1, x2, y2, x, y);
                cx = x; cy = y;
            }
            nums.clear();
        }
        return p;
    }
}
