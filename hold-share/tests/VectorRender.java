import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/**
 * Renders a vector drawable at a given pixel size, straight from its path data, fills and strokes
 * included - the same numbers Android will parse.
 *
 * Usage: VectorRender <file.xml> <size> <out.png> [backgroundRRGGBB]
 */
public final class VectorRender {

    /** When non-zero, every icon is drawn in this colour instead of the one baked into the file. */
    public static int TINT = 0;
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
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(args.length > 3 ? new Color((int) Long.parseLong(args[3], 16), true) : Color.WHITE);
        g.fillRect(0, 0, w, h);

        double scale = w / vw;
        Matcher m = Pattern.compile("<path([^>]*?)/>", Pattern.DOTALL).matcher(xml);
        while (m.find()) {
            String tag = m.group(1);
            Path2D.Float shape = parse(attr(tag, "pathData"));
            shape.transform(java.awt.geom.AffineTransform.getScaleInstance(scale, scale));
            String stroke = optional(tag, "strokeColor");
            String fill = optional(tag, "fillColor");
            if (fill != null && !fill.startsWith("@")) {
                g.setColor(TINT != 0 ? new Color(TINT, true)
                        : new Color((int) Long.parseLong(fill.substring(1), 16), true));
                g.fill(shape);
            }
            if (stroke != null && !stroke.startsWith("@")) {
                float width = Float.parseFloat(optional(tag, "strokeWidth"));
                g.setColor(TINT != 0 ? new Color(TINT, true)
                        : new Color((int) Long.parseLong(stroke.substring(1), 16), true));
                g.setStroke(new BasicStroke((float) (width * scale), BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND));
                g.draw(shape);
            }
        }
        g.dispose();
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
    }

    /** Draws a vector drawable into a box, centred, at the given size in pixels. */
    public static void draw(Graphics2D g, String file, double centreX, double centreY, double sizePx) {
        try {
            String xml = new String(Files.readAllBytes(new File(file).toPath()), StandardCharsets.UTF_8);
            double vw = Double.parseDouble(attr(xml, "viewportWidth"));
            double vh = Double.parseDouble(attr(xml, "viewportHeight"));
            double scale = sizePx / Math.max(vw, vh);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.translate(centreX - vw * scale / 2.0, centreY - vh * scale / 2.0);
            g2.scale(scale, scale);
            paint(g2, xml, 1.0);
            g2.dispose();
        } catch (Exception error) {
            System.out.println("could not draw " + file + ": " + error);
        }
    }

    static void paint(Graphics2D g, String xml, double scale) {
        Matcher m = Pattern.compile("<path([^>]*?)/>", Pattern.DOTALL).matcher(xml);
        while (m.find()) {
            String tag = m.group(1);
            Path2D.Float shape = parse(attr(tag, "pathData"));
            shape.transform(java.awt.geom.AffineTransform.getScaleInstance(scale, scale));
            String stroke = optional(tag, "strokeColor");
            String fill = optional(tag, "fillColor");
            if (fill != null && !fill.startsWith("@")) {
                g.setColor(TINT != 0 ? new Color(TINT, true)
                        : new Color((int) Long.parseLong(fill.substring(1), 16), true));
                g.fill(shape);
            }
            if (stroke != null && !stroke.startsWith("@")) {
                float width = Float.parseFloat(optional(tag, "strokeWidth"));
                g.setColor(TINT != 0 ? new Color(TINT, true)
                        : new Color((int) Long.parseLong(stroke.substring(1), 16), true));
                g.setStroke(new BasicStroke((float) (width * scale), BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND));
                g.draw(shape);
            }
        }
    }

    static String attr(String xml, String name) {
        String value = optional(xml, name);
        if (value == null) throw new IllegalArgumentException("no " + name);
        return value;
    }

    static String optional(String xml, String name) {
        Matcher m = Pattern.compile("android:" + name + "=\"([^\"]*)\"").matcher(xml);
        return m.find() ? m.group(1) : null;
    }

    static Path2D.Float parse(String d) {
        Path2D.Float p = new Path2D.Float(Path2D.WIND_NON_ZERO);
        Matcher m = Pattern.compile("([MmLlHhVvQqCcAaSsZz])|(-?[0-9]*\\.?[0-9]+)").matcher(d);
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
                    : (cmd == 'Q' || cmd == 'q') ? 4
                    : (cmd == 'C' || cmd == 'c') ? 6
                    : (cmd == 'A' || cmd == 'a') ? 7 : 2;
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
            } else if (up == 'A') {
                double rx = nums.get(0), ry = nums.get(1), rot = nums.get(2);
                boolean large = nums.get(3) != 0, sweep = nums.get(4) != 0;
                double x = nums.get(5), y = nums.get(6);
                if (rel) { x += cx; y += cy; }
                arcTo(p, cx, cy, rx, ry, rot, large, sweep, x, y);
                cx = x; cy = y;
            }
            nums.clear();
        }
        return p;
    }

    /** One elliptical arc, flattened into short line segments. */
    static void arcTo(Path2D.Float p, double x0, double y0, double rx, double ry, double rot,
                      boolean large, boolean sweep, double x1, double y1) {
        double phi = Math.toRadians(rot);
        double dx2 = (x0 - x1) / 2, dy2 = (y0 - y1) / 2;
        double x1p = Math.cos(phi) * dx2 + Math.sin(phi) * dy2;
        double y1p = -Math.sin(phi) * dx2 + Math.cos(phi) * dy2;
        double lambda = (x1p * x1p) / (rx * rx) + (y1p * y1p) / (ry * ry);
        if (lambda > 1) { rx *= Math.sqrt(lambda); ry *= Math.sqrt(lambda); }
        double sign = large == sweep ? -1 : 1;
        double num = rx * rx * ry * ry - rx * rx * y1p * y1p - ry * ry * x1p * x1p;
        double den = rx * rx * y1p * y1p + ry * ry * x1p * x1p;
        double co = sign * Math.sqrt(Math.max(0, num / den));
        double cxp = co * rx * y1p / ry;
        double cyp = -co * ry * x1p / rx;
        double cx = Math.cos(phi) * cxp - Math.sin(phi) * cyp + (x0 + x1) / 2;
        double cy = Math.sin(phi) * cxp + Math.cos(phi) * cyp + (y0 + y1) / 2;
        double theta0 = angle(1, 0, (x1p - cxp) / rx, (y1p - cyp) / ry);
        double theta1 = angle((x1p - cxp) / rx, (y1p - cyp) / ry, (-x1p - cxp) / rx, (-y1p - cyp) / ry);
        if (!sweep && theta1 > 0) theta1 -= 2 * Math.PI;
        if (sweep && theta1 < 0) theta1 += 2 * Math.PI;
        int steps = Math.max(8, (int) (Math.abs(theta1) * 24));
        for (int i = 1; i <= steps; i++) {
            double t = theta0 + (theta1 - theta0) * i / steps;
            double px = cx + rx * Math.cos(t) * Math.cos(phi) - ry * Math.sin(t) * Math.sin(phi);
            double py = cy + rx * Math.cos(t) * Math.sin(phi) + ry * Math.sin(t) * Math.cos(phi);
            p.lineTo(px, py);
        }
    }

    static double angle(double ux, double uy, double vx, double vy) {
        double dot = ux * vx + uy * vy;
        double len = Math.hypot(ux, uy) * Math.hypot(vx, vy);
        double a = Math.acos(Math.max(-1, Math.min(1, dot / len)));
        return (ux * vy - uy * vx < 0) ? -a : a;
    }
}
