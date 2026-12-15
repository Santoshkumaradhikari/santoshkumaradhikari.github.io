// Draws every icon, the fallback mask and the wallpapers for the Ember icon pack.
// All artwork is original: simple shapes drawn here with Java2D.
// Run from theme-app/:  java tools/IconGen.java
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.*;
import javax.imageio.stream.ImageOutputStream;

public class IconGen {
    static final int S = 256;               // icon canvas
    static final File RES = new File("app/src/main/res");
    static final File DRAW = new File(RES, "drawable-nodpi");

    // name -> {top colour, bottom colour, glyph colour}
    static final Map<String, int[]> PAL = new LinkedHashMap<>();
    static {
        PAL.put("red",      new int[]{0xFF5A5F, 0xE0243A, 0xFFFFFF});
        PAL.put("coral",    new int[]{0xFF8A65, 0xF4511E, 0xFFFFFF});
        PAL.put("orange",   new int[]{0xFFB547, 0xFF8A00, 0xFFFFFF});
        PAL.put("green",    new int[]{0x4ADE80, 0x16A34A, 0xFFFFFF});
        PAL.put("teal",     new int[]{0x2DD4BF, 0x0D9488, 0xFFFFFF});
        PAL.put("blue",     new int[]{0x60A5FA, 0x2563EB, 0xFFFFFF});
        PAL.put("sky",      new int[]{0x38BDF8, 0x0284C7, 0xFFFFFF});
        PAL.put("indigo",   new int[]{0x818CF8, 0x4F46E5, 0xFFFFFF});
        PAL.put("violet",   new int[]{0xC084FC, 0x9333EA, 0xFFFFFF});
        PAL.put("pink",     new int[]{0xF472B6, 0xDB2777, 0xFFFFFF});
        PAL.put("sunset",   new int[]{0xFFB547, 0xDB2777, 0xFFFFFF});
        PAL.put("graphite", new int[]{0x4B4F58, 0x1F2228, 0xFFFFFF});
        PAL.put("slate",    new int[]{0x94A3B8, 0x5B6B82, 0xFFFFFF});
        PAL.put("white",    new int[]{0xFFFFFF, 0xE9E9EC, 0xE0243A});
        PAL.put("whiteink", new int[]{0xFFFFFF, 0xE9E9EC, 0x2A2D34});
    }

    // drawable name, palette, glyph
    static final String[][] ICONS = {
        {"ember_phone", "green", "phone"},
        {"ember_contacts", "orange", "person"},
        {"ember_messages", "sky", "bubble"},
        {"ember_camera", "graphite", "camera"},
        {"ember_gallery", "pink", "gallery"},
        {"ember_settings", "slate", "gear"},
        {"ember_calendar", "white", "calendar"},
        {"ember_clock", "whiteink", "clock"},
        {"ember_calculator", "coral", "calc"},
        {"ember_files", "orange", "folder"},
        {"ember_browser", "indigo", "globe"},
        {"ember_store", "violet", "bag"},
        {"ember_notes", "coral", "note"},
        {"ember_recorder", "red", "mic"},
        {"ember_weather", "sky", "weather"},
        {"ember_health", "teal", "heart"},
        {"ember_wallet", "graphite", "card"},
        {"ember_home", "teal", "house"},
        {"ember_wearable", "graphite", "watch"},
        {"ember_email", "blue", "mail"},
        {"ember_mail_red", "red", "mail"},
        {"ember_music", "red", "music"},
        {"ember_video", "graphite", "play"},
        {"ember_maps", "green", "pin"},
        {"ember_compass", "white", "compass"},
        {"ember_youtube", "red", "playbig"},
        {"ember_search", "white", "search"},
        {"ember_play", "teal", "bagplay"},
        {"ember_photos", "whiteink", "petals"},
        {"ember_drive", "sky", "cloud"},
        {"ember_chat_blue", "blue", "bubble"},
        {"ember_phone_blue", "blue", "phone"},
        {"ember_calendar_blue", "blue", "calendar"},
        {"ember_bulb", "orange", "bulb"},
        {"ember_translate", "indigo", "translate"},
        {"ember_chat_green", "green", "roundbubble"},
        {"ember_people", "blue", "people"},
        {"ember_spark", "violet", "sparkbubble"},
        {"ember_insta", "sunset", "camera"},
        {"ember_phone_violet", "violet", "phone"},
        {"ember_plane", "sky", "plane"},
        {"ember_note_dark", "graphite", "music"},
        {"ember_equalizer", "green", "eq"},
        {"ember_tv", "red", "tv"},
        {"ember_videocall", "blue", "videocam"},
        {"ember_battery", "green", "battery"},
        {"ember_earbuds", "indigo", "headphones"},
        {"ember_swap", "blue", "swap"},
        {"ember_check", "coral", "check"},
        {"ember_star", "indigo", "star"},
        {"ember_gamepad", "violet", "gamepad"},
        {"ember_tips", "orange", "bulb"},
        {"ember_lock", "red", "lock"},
        {"ember_shield", "teal", "shield"},
        {"ember_download", "slate", "download"},
        {"ember_radio", "coral", "radio"},
        {"ember_calendar_np", "red", "calendar"},
        {"ember_stream", "red", "playbig"},
        {"ember_bank", "green", "bank"},
        {"ember_bank_blue", "blue", "bank"},
        {"ember_wallet_green", "green", "card"},
        {"ember_ai_graphite", "graphite", "sparkle"},
        {"ember_ai_coral", "coral", "sparkle"},
        {"ember_ai_teal", "teal", "sparkle"},
        {"ember_ai_white", "whiteink", "sparkle"},
        {"ember_ai_blue", "blue", "sparkle"},
        {"ember_ai_indigo", "indigo", "sparkle"},
        {"ember_ai_sunset", "sunset", "sparkle"},
        {"ember_bag_orange", "orange", "bag"},
        {"ember_bag_red", "red", "bag"},
        {"ember_bag_blue", "blue", "bag"},
        {"ember_compass_orange", "coral", "compass"},
        {"ember_code", "graphite", "code"},
        {"ember_terminal", "graphite", "terminal"},
        {"ember_car", "graphite", "car"},
        {"ember_bolt", "orange", "bolt"},
        {"ember_wifi", "teal", "wifi"},
    };

    static Graphics2D g;
    static int ink;

    public static void main(String[] a) throws Exception {
        DRAW.mkdirs();
        for (String[] ic : ICONS) {
            BufferedImage im = icon(PAL.get(ic[1]), ic[2]);
            ImageIO.write(im, "png", new File(DRAW, ic[0] + ".png"));
        }
        // Fallback layers for launchers that restyle icons the pack has no drawing for.
        ImageIO.write(plate(0xFFFFFF, 0xEDEBEA), "png", new File(DRAW, "ember_iconback.png"));
        ImageIO.write(plate(0x000000, 0x000000), "png", new File(DRAW, "ember_iconmask.png"));
        // App icon foreground (adaptive) and a preview sheet.
        ImageIO.write(appIcon(432), "png", new File(DRAW, "ember_app_fg.png"));
        ImageIO.write(appIconFull(512), "png", new File("tools/out/icon-512.png"));
        ImageIO.write(appIconFull(192), "png", new File("tools/out/icon-192.png"));
        sheet();
        wallpaper(false, new File(DRAW, "ember_wall_light.jpg"));
        wallpaper(true, new File(DRAW, "ember_wall_dark.jpg"));
        System.out.println("ok " + ICONS.length + " icons");
    }

    static Color c(int rgb) { return new Color(rgb); }
    static Color ca(int rgb, int alpha) { return new Color((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, alpha); }

    static Shape squircle(double x, double y, double w, double h, double n) {
        Path2D p = new Path2D.Double();
        double cx = x + w / 2, cy = y + h / 2, rx = w / 2, ry = h / 2;
        for (int i = 0; i <= 360; i++) {
            double t = Math.toRadians(i), ct = Math.cos(t), st = Math.sin(t);
            double px = cx + rx * Math.signum(ct) * Math.pow(Math.abs(ct), 2 / n);
            double py = cy + ry * Math.signum(st) * Math.pow(Math.abs(st), 2 / n);
            if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
        }
        p.closePath();
        return p;
    }

    static Graphics2D gfx(BufferedImage im) {
        Graphics2D gg = im.createGraphics();
        gg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        gg.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        gg.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        gg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        return gg;
    }

    static BufferedImage plate(int top, int bottom) {
        BufferedImage im = new BufferedImage(S, S, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = gfx(im);
        gg.setPaint(new GradientPaint(0, 0, c(top), S, S, c(bottom)));
        gg.fill(squircle(10, 10, S - 20, S - 20, 4.6));
        gg.dispose();
        return im;
    }

    static BufferedImage icon(int[] pal, String glyph) {
        BufferedImage im = new BufferedImage(S, S, BufferedImage.TYPE_INT_ARGB);
        g = gfx(im);
        Shape body = squircle(10, 10, S - 20, S - 20, 4.6);
        g.setPaint(new GradientPaint(40, 10, c(pal[0]), 216, 246, c(pal[1])));
        g.fill(body);
        if (pal[0] == 0xFFFFFF) {  // hairline so white icons hold their shape on white wallpapers
            g.setColor(new Color(0, 0, 0, 22));
            g.setStroke(new BasicStroke(2f));
            g.draw(squircle(11, 11, S - 22, S - 22, 4.6));
        }
        ink = pal[2];
        g.setColor(c(ink));
        pen(14);
        glyph(glyph);
        g.dispose();
        return im;
    }

    static void pen(float w) { g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); }
    static void ln(double x1, double y1, double x2, double y2) { g.draw(new Line2D.Double(x1, y1, x2, y2)); }
    static void circ(double cx, double cy, double r) { g.draw(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r)); }
    static void dot(double cx, double cy, double r) { g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r)); }
    static void rr(double x, double y, double w, double h, double r) { g.draw(new RoundRectangle2D.Double(x, y, w, h, 2 * r, 2 * r)); }
    static void rrf(double x, double y, double w, double h, double r) { g.fill(new RoundRectangle2D.Double(x, y, w, h, 2 * r, 2 * r)); }
    static void arc(double cx, double cy, double r, double start, double ext) {
        g.draw(new Arc2D.Double(cx - r, cy - r, 2 * r, 2 * r, start, ext, Arc2D.OPEN));
    }
    static void accent(double cx, double cy, double r) {  // the small red dot motif
        Color old = g.getColor();
        g.setColor(c(ink == 0xFFFFFF ? 0xFFFFFF : 0xE0243A));
        if (ink == 0xFFFFFF) g.setColor(c(0xFFD7DA));
        dot(cx, cy, r);
        g.setColor(old);
    }

    static Shape heartShape(double cx, double cy, double s) {
        Path2D p = new Path2D.Double();
        p.moveTo(cx, cy + 0.9 * s);
        p.curveTo(cx - 1.25 * s, cy + 0.05 * s, cx - 1.05 * s, cy - 0.95 * s, cx - 0.5 * s, cy - 0.95 * s);
        p.curveTo(cx - 0.2 * s, cy - 0.95 * s, cx, cy - 0.7 * s, cx, cy - 0.5 * s);
        p.curveTo(cx, cy - 0.7 * s, cx + 0.2 * s, cy - 0.95 * s, cx + 0.5 * s, cy - 0.95 * s);
        p.curveTo(cx + 1.05 * s, cy - 0.95 * s, cx + 1.25 * s, cy + 0.05 * s, cx, cy + 0.9 * s);
        p.closePath();
        return p;
    }

    static Area cloudShape(double x, double y, double s) {
        Area a = new Area(new Ellipse2D.Double(x, y + 0.35 * s, 0.7 * s, 0.6 * s));
        a.add(new Area(new Ellipse2D.Double(x + 0.3 * s, y, 0.8 * s, 0.8 * s)));
        a.add(new Area(new Ellipse2D.Double(x + 0.75 * s, y + 0.3 * s, 0.65 * s, 0.65 * s)));
        a.add(new Area(new RoundRectangle2D.Double(x + 0.3 * s, y + 0.55 * s, 0.85 * s, 0.4 * s, 10, 10)));
        return a;
    }

    static void handset(double cx, double cy, double k) {
        // Arc body with round pads at each end.
        Stroke st = g.getStroke();
        g.setStroke(new BasicStroke((float) (20 * k), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double r = 58 * k, ox = cx + 30 * k, oy = cy - 30 * k;
        arc(ox, oy, r, 165, 120);
        for (double ang : new double[]{165, 285}) {
            double t = Math.toRadians(ang);
            double px = ox + r * Math.cos(t), py = oy - r * Math.sin(t);
            AffineTransform at = g.getTransform();
            g.translate(px, py);
            g.rotate(-t);
            g.fill(new RoundRectangle2D.Double(-14 * k, -19 * k, 28 * k, 38 * k, 16 * k, 16 * k));
            g.setTransform(at);
        }
        g.setStroke(st);
    }

    static void glyph(String n) {
        switch (n) {
            case "phone": handset(122, 134, 1.0); break;
            case "person":
                circ(128, 104, 24); arc(128, 182, 46, 20, 140); break;
            case "people":
                circ(108, 108, 20); arc(108, 178, 38, 25, 130);
                circ(156, 100, 16); arc(160, 160, 30, 20, 115); break;
            case "bubble": {
                Path2D p = new Path2D.Double();
                p.append(new RoundRectangle2D.Double(70, 74, 116, 86, 40, 40), false);
                g.draw(p);
                ln(96, 160, 86, 184); ln(86, 184, 118, 160);
                dot(102, 117, 7); dot(128, 117, 7); dot(154, 117, 7); break;
            }
            case "roundbubble":
                arc(128, 122, 52, -60, 300);
                ln(154, 167, 176, 176); ln(176, 176, 172, 150);
                dot(106, 122, 7); dot(128, 122, 7); dot(150, 122, 7); break;
            case "sparkbubble":
                arc(128, 122, 52, -60, 300);
                ln(154, 167, 176, 176); ln(176, 176, 172, 150);
                pen(12); ln(102, 134, 120, 112); ln(120, 112, 136, 128); ln(136, 128, 154, 106); break;
            case "camera":
                rr(66, 92, 124, 88, 22);
                ln(104, 92, 112, 76); ln(112, 76, 144, 76); ln(144, 76, 152, 92);
                circ(128, 136, 24); accent(168, 112, 7); break;
            case "videocam":
                rr(62, 94, 92, 70, 18);
                ln(162, 118, 192, 100); ln(192, 100, 192, 158); ln(192, 158, 162, 140); break;
            case "gallery":
                rr(66, 74, 124, 108, 22);
                ln(80, 166, 112, 128); ln(112, 128, 136, 152); ln(136, 152, 150, 138); ln(150, 138, 176, 166);
                dot(156, 104, 10); break;
            case "gear":
                circ(128, 128, 18); circ(128, 128, 42);
                for (int i = 0; i < 8; i++) {
                    double t = Math.PI * 2 * i / 8;
                    ln(128 + 50 * Math.cos(t), 128 + 50 * Math.sin(t), 128 + 60 * Math.cos(t), 128 + 60 * Math.sin(t));
                }
                break;
            case "calendar":
                rr(68, 78, 120, 108, 22); ln(68, 110, 188, 110);
                ln(100, 64, 100, 88); ln(156, 64, 156, 88);
                for (int r = 0; r < 2; r++) for (int col = 0; col < 3; col++) dot(98 + col * 30, 136 + r * 26, 7);
                break;
            case "clock":
                circ(128, 128, 58); ln(128, 128, 128, 92); ln(128, 128, 154, 142);
                g.setColor(c(0xE0243A)); dot(128, 128, 9); break;
            case "calc":
                ln(84, 98, 116, 98); ln(100, 82, 100, 114);
                ln(140, 98, 172, 98);
                ln(86, 146, 114, 174); ln(114, 146, 86, 174);
                ln(140, 152, 172, 152); ln(140, 168, 172, 168); break;
            case "folder": {
                Path2D p = new Path2D.Double();
                p.moveTo(66, 98); p.lineTo(66, 82); p.quadTo(66, 72, 76, 72); p.lineTo(106, 72);
                p.lineTo(120, 88); p.lineTo(178, 88); p.quadTo(190, 88, 190, 100); p.lineTo(190, 168);
                p.quadTo(190, 182, 176, 182); p.lineTo(80, 182); p.quadTo(66, 182, 66, 168); p.closePath();
                g.draw(p); ln(66, 110, 190, 110); break;
            }
            case "globe":
                circ(128, 128, 58);
                g.draw(new Ellipse2D.Double(104, 70, 48, 116));
                ln(74, 128, 182, 128); arc(128, 210, 104, 63, 54); arc(128, 46, 104, 243, 54); break;
            case "compass": {
                circ(128, 128, 58);
                Path2D p = new Path2D.Double();
                p.moveTo(154, 102); p.lineTo(138, 138); p.lineTo(102, 154); p.lineTo(118, 118); p.closePath();
                g.fill(p); g.setColor(Color.WHITE); dot(128, 128, 6); break;
            }
            case "bag":
            case "bagplay": {
                Path2D p = new Path2D.Double();
                p.moveTo(76, 96); p.lineTo(180, 96); p.lineTo(172, 182); p.lineTo(84, 182); p.closePath();
                g.draw(p); arc(128, 96, 24, 0, 180);
                if (n.equals("bagplay")) {
                    Path2D t = new Path2D.Double();
                    t.moveTo(116, 120); t.lineTo(150, 140); t.lineTo(116, 160); t.closePath(); g.fill(t);
                }
                break;
            }
            case "note": {
                Path2D p = new Path2D.Double();
                p.moveTo(76, 70); p.lineTo(150, 70); p.lineTo(182, 102); p.lineTo(182, 186); p.lineTo(76, 186); p.closePath();
                g.draw(p); ln(100, 116, 156, 116); ln(100, 140, 158, 140); ln(100, 164, 136, 164); break;
            }
            case "mic":
                rr(108, 64, 40, 80, 20); arc(128, 116, 46, 200, 140); ln(128, 162, 128, 190); ln(108, 190, 148, 190); break;
            case "weather":
                g.setColor(c(0xFFD166)); dot(150, 100, 30);
                g.setColor(Color.WHITE); g.fill(cloudShape(64, 104, 96)); break;
            case "cloud":
                pen(14); g.draw(cloudShape(64, 84, 112));
                ln(128, 172, 128, 132); ln(112, 148, 128, 132); ln(128, 132, 144, 148); break;
            case "heart": g.fill(heartShape(128, 130, 56)); break;
            case "card":
                rr(62, 82, 132, 92, 18); ln(62, 108, 194, 108); ln(84, 148, 116, 148);
                g.setColor(c(0xFF5A5F)); dot(166, 148, 10); break;
            case "house":
                ln(70, 124, 128, 74); ln(128, 74, 186, 124); rr(86, 116, 84, 70, 14); dot(128, 152, 9); break;
            case "watch":
                rrf(106, 58, 44, 40, 10); rrf(106, 158, 44, 40, 10);
                g.setColor(c(0x2A2D34)); dot(128, 128, 46); g.setColor(Color.WHITE);
                circ(128, 128, 46); ln(128, 128, 128, 106); ln(128, 128, 144, 138); accent(128, 94, 5); break;
            case "mail":
                rr(64, 82, 128, 92, 18); ln(70, 92, 128, 134); ln(128, 134, 186, 92); break;
            case "music":
                ln(110, 164, 110, 82); ln(110, 82, 172, 70); ln(172, 70, 172, 150);
                dot(96, 166, 18); dot(158, 152, 18); break;
            case "play": {
                rr(64, 80, 128, 96, 22);
                Path2D t = new Path2D.Double();
                t.moveTo(116, 108); t.lineTo(148, 128); t.lineTo(116, 148); t.closePath(); g.fill(t); break;
            }
            case "playbig": {
                Path2D t = new Path2D.Double();
                t.moveTo(104, 84); t.lineTo(176, 128); t.lineTo(104, 172); t.closePath();
                g.setStroke(new BasicStroke(16, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(t); g.fill(t); break;
            }
            case "pin": {
                Path2D p = new Path2D.Double();
                p.moveTo(128, 194);
                p.curveTo(96, 156, 76, 132, 76, 110);
                p.curveTo(76, 80, 100, 60, 128, 60);
                p.curveTo(156, 60, 180, 80, 180, 110);
                p.curveTo(180, 132, 160, 156, 128, 194);
                p.closePath(); g.draw(p); circ(128, 110, 16); break;
            }
            case "search":
                circ(116, 116, 38); ln(144, 144, 178, 178); break;
            case "petals": {
                int[] cols = {0xFF5A5F, 0xFFB547, 0x4ADE80, 0x60A5FA};
                for (int i = 0; i < 4; i++) {
                    AffineTransform at = g.getTransform();
                    g.rotate(Math.PI / 2 * i, 128, 128);
                    g.setColor(ca(cols[i], 235));
                    g.fill(new Arc2D.Double(80, 64, 64, 64, 90, 180, Arc2D.CHORD));
                    g.setTransform(at);
                }
                // overlap the petals so it reads as a pinwheel, not a circle
                break;
            }
            case "bulb":
                arc(128, 110, 40, -40, 260); ln(112, 150, 112, 164); ln(144, 150, 144, 164);
                ln(112, 168, 144, 168); ln(118, 186, 138, 186); break;
            case "translate":
                rr(62, 70, 78, 70, 16); rr(116, 112, 78, 70, 16);
                ln(84, 120, 100, 88); ln(100, 88, 116, 120); ln(90, 110, 110, 110);
                ln(136, 136, 174, 136); ln(136, 158, 164, 158); break;
            case "plane": {
                Path2D p = new Path2D.Double();
                p.moveTo(64, 124); p.lineTo(190, 72); p.lineTo(160, 186); p.lineTo(124, 150); p.closePath();
                g.draw(p); ln(124, 150, 190, 72); ln(124, 150, 118, 182); break;
            }
            case "eq":
                ln(84, 166, 84, 130); ln(112, 166, 112, 90); ln(140, 166, 140, 112); ln(168, 166, 168, 78); break;
            case "tv":
                rr(62, 78, 132, 90, 18); ln(104, 188, 152, 188); ln(128, 168, 128, 188); break;
            case "battery":
                rr(64, 94, 116, 68, 16); ln(192, 116, 192, 140); rrf(80, 110, 56, 36, 7); break;
            case "headphones":
                arc(128, 136, 56, 0, 180);
                rrf(64, 132, 30, 52, 12); rrf(162, 132, 30, 52, 12); break;
            case "swap":
                ln(76, 104, 170, 104); ln(150, 84, 170, 104); ln(170, 104, 150, 124);
                ln(180, 152, 86, 152); ln(106, 132, 86, 152); ln(86, 152, 106, 172); break;
            case "check":
                circ(128, 128, 58); ln(102, 130, 120, 148); ln(120, 148, 156, 110); break;
            case "star": {
                Path2D p = new Path2D.Double();
                for (int i = 0; i < 10; i++) {
                    double r = i % 2 == 0 ? 62 : 27, t = -Math.PI / 2 + Math.PI * i / 5;
                    double x = 128 + r * Math.cos(t), y = 134 + r * Math.sin(t);
                    if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
                }
                p.closePath(); g.draw(p); break;
            }
            case "gamepad":
                rr(56, 92, 144, 80, 38); ln(88, 132, 116, 132); ln(102, 118, 102, 146);
                dot(156, 122, 8); dot(172, 142, 8); break;
            case "lock":
                rr(76, 118, 104, 72, 18); arc(128, 96, 28, 0, 180); ln(100, 96, 100, 118); ln(156, 96, 156, 118);
                dot(128, 152, 9); break;
            case "shield": {
                Path2D p = new Path2D.Double();
                p.moveTo(128, 62); p.lineTo(180, 82); p.lineTo(180, 124);
                p.curveTo(180, 158, 156, 180, 128, 194); p.curveTo(100, 180, 76, 158, 76, 124);
                p.lineTo(76, 82); p.closePath(); g.draw(p); ln(108, 128, 122, 142); ln(122, 142, 150, 112); break;
            }
            case "download":
                ln(128, 70, 128, 150); ln(98, 120, 128, 150); ln(128, 150, 158, 120); ln(80, 184, 176, 184); break;
            case "radio":
                rr(64, 98, 128, 84, 18); ln(92, 98, 166, 64); circ(158, 140, 20);
                ln(84, 126, 116, 126); ln(84, 152, 116, 152); break;
            case "bank":
                ln(66, 104, 128, 68); ln(128, 68, 190, 104); ln(66, 104, 190, 104);
                ln(88, 120, 88, 166); ln(128, 120, 128, 166); ln(168, 120, 168, 166); ln(66, 184, 190, 184); break;
            case "sparkle": {
                Path2D p = new Path2D.Double();
                p.moveTo(118, 58); p.quadTo(124, 112, 172, 118); p.quadTo(124, 124, 118, 178);
                p.quadTo(112, 124, 64, 118); p.quadTo(112, 112, 118, 58); p.closePath();
                g.fill(p);
                Path2D q = new Path2D.Double();
                q.moveTo(170, 140); q.quadTo(173, 163, 194, 166); q.quadTo(173, 169, 170, 192);
                q.quadTo(167, 169, 146, 166); q.quadTo(167, 163, 170, 140); q.closePath();
                g.fill(q); break;
            }
            case "code":
                ln(100, 96, 68, 128); ln(68, 128, 100, 160); ln(156, 96, 188, 128); ln(188, 128, 156, 160); ln(140, 84, 116, 172); break;
            case "terminal":
                rr(60, 74, 136, 108, 20); ln(88, 110, 112, 128); ln(112, 128, 88, 146); ln(124, 150, 160, 150); break;
            case "car":
                rr(62, 118, 132, 46, 16); ln(84, 118, 100, 86); ln(100, 86, 156, 86); ln(156, 86, 172, 118);
                dot(94, 172, 12); dot(162, 172, 12); break;
            case "bolt": {
                Path2D p = new Path2D.Double();
                p.moveTo(142, 58); p.lineTo(88, 138); p.lineTo(124, 138); p.lineTo(112, 198); p.lineTo(168, 116); p.lineTo(132, 116); p.closePath();
                g.draw(p); g.fill(p); break;
            }
            case "wifi":
                arc(128, 176, 100, 50, 80); arc(128, 176, 68, 50, 80); arc(128, 176, 36, 50, 80); dot(128, 176, 10); break;
            default: throw new IllegalArgumentException(n);
        }
    }

    // Launcher icon: a red squircle with a white ring and a small dot — the pack's own mark.
    static void mark(Graphics2D gg, double cx, double cy, double s) {
        gg.setColor(Color.WHITE);
        gg.setStroke(new BasicStroke((float) (0.11 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        gg.draw(new Arc2D.Double(cx - 0.36 * s, cy - 0.36 * s, 0.72 * s, 0.72 * s, 60, 300, Arc2D.OPEN));
        gg.fill(new Ellipse2D.Double(cx + 0.18 * s - 0.09 * s, cy - 0.31 * s - 0.09 * s, 0.18 * s, 0.18 * s));
    }
    static BufferedImage appIcon(int size) {  // adaptive foreground, 108dp canvas with the 72dp safe zone
        BufferedImage im = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = gfx(im);
        mark(gg, size / 2.0, size / 2.0, size * 0.42);
        gg.dispose();
        return im;
    }
    static BufferedImage appIconFull(int size) {
        BufferedImage im = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = gfx(im);
        gg.setPaint(new GradientPaint(0, 0, c(0xFF5A5F), size, size, c(0xC81E33)));
        gg.fill(squircle(0, 0, size, size, 4.6));
        mark(gg, size / 2.0, size / 2.0, size * 0.62);
        gg.dispose();
        return im;
    }

    static void sheet() throws Exception {
        int cols = 8, cell = 140, rows = (ICONS.length + cols - 1) / cols;
        for (boolean dark : new boolean[]{false, true}) {
            BufferedImage im = new BufferedImage(cols * cell + 40, rows * cell + 40, BufferedImage.TYPE_INT_RGB);
            Graphics2D gg = gfx(im);
            gg.setColor(c(dark ? 0x111114 : 0xF5F3F1)); gg.fillRect(0, 0, im.getWidth(), im.getHeight());
            for (int i = 0; i < ICONS.length; i++) {
                BufferedImage ic = ImageIO.read(new File(DRAW, ICONS[i][0] + ".png"));
                gg.drawImage(ic, 20 + (i % cols) * cell + 6, 20 + (i / cols) * cell + 6, 128, 128, null);
            }
            gg.dispose();
            ImageIO.write(im, "png", new File("tools/out/sheet-" + (dark ? "dark" : "light") + ".png"));
        }
    }

    // Original abstract wallpaper: soft ember glows and thin rings on a quiet ground.
    static void wallpaper(boolean dark, File out) throws Exception {
        int W = 1440, H = 3120;
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D gg = gfx(im);
        gg.setPaint(new GradientPaint(0, 0, c(dark ? 0x141418 : 0xFAF8F6), 0, H, c(dark ? 0x08080A : 0xEFEBE8)));
        gg.fillRect(0, 0, W, H);
        glow(gg, W * 0.85, H * 0.80, 1500, dark ? ca(0xE0243A, 150) : ca(0xFF5A5F, 120));
        glow(gg, W * 0.10, H * 0.95, 1100, dark ? ca(0xFF8A65, 90) : ca(0xFFB547, 90));
        glow(gg, W * 0.20, H * 0.18, 900, dark ? ca(0x6B1020, 90) : ca(0xFFD7DA, 120));
        gg.setStroke(new BasicStroke(3f));
        for (int i = 0; i < 5; i++) {
            gg.setColor(dark ? new Color(255, 255, 255, 18 - i * 3) : new Color(160, 20, 40, 26 - i * 4));
            double r = 520 + i * 150;
            gg.draw(new Ellipse2D.Double(W * 0.86 - r, H * 0.80 - r, 2 * r, 2 * r));
        }
        gg.setColor(c(0xE0243A));
        gg.fill(new Ellipse2D.Double(W * 0.86 - 26, H * 0.80 - 26 - 520, 52, 52));
        gg.dispose();
        // light grain so the gradients don't band on AMOLED
        Random rnd = new Random(7);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            int p = im.getRGB(x, y), n = rnd.nextInt(5) - 2;
            int r = clamp(((p >> 16) & 255) + n), gr = clamp(((p >> 8) & 255) + n), b = clamp((p & 255) + n);
            im.setRGB(x, y, (r << 16) | (gr << 8) | b);
        }
        ImageWriter w = ImageIO.getImageWritersByFormatName("jpg").next();
        ImageWriteParam pr = w.getDefaultWriteParam();
        pr.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        pr.setCompressionQuality(0.9f);
        try (ImageOutputStream os = ImageIO.createImageOutputStream(out)) {
            w.setOutput(os); w.write(null, new IIOImage(im, null, null), pr);
        }
        BufferedImage small = new BufferedImage(W / 6, H / 6, BufferedImage.TYPE_INT_RGB);
        Graphics2D sg = gfx(small); sg.drawImage(im, 0, 0, W / 6, H / 6, null); sg.dispose();
        ImageIO.write(small, "jpg", new File("tools/out/" + out.getName().replace(".jpg", "-preview.jpg")));
    }
    static int clamp(int v) { return Math.max(0, Math.min(255, v)); }
    static void glow(Graphics2D gg, double cx, double cy, double r, Color col) {
        gg.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) r, new float[]{0f, 0.45f, 1f},
                new Color[]{col, new Color(col.getRed(), col.getGreen(), col.getBlue(), col.getAlpha() / 3),
                        new Color(col.getRed(), col.getGreen(), col.getBlue(), 0)}));
        gg.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
    }
}
