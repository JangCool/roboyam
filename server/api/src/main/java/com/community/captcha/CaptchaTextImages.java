package com.community.captcha;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.QuadCurve2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.SecureRandom;
import java.util.Iterator;
import java.util.SplittableRandom;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/**
 * 보이는 글자 그림(docs/features/guest-text-captcha-contract.md 「API」) — 280×80 PNG, 글자 {@value #LENGTH}개.
 *
 * <p><b>시스템 글꼴을 쓰지 않는다</b> — 운영 서버(headless, fontconfig·글꼴 없음)에서도 돌도록 글자 모양을 이 클래스 안의 선·곡선({@link Path2D})으로 정의하고
 * 굵은 획으로 그린다({@code drawString}·{@code getFontMetrics} 를 부르지 않는다). 외부 라이브러리 없이 {@code Graphics2D} + {@code ImageIO} 만 쓴다.</p>
 *
 * <p>글자마다 크기·기울기·비틀기·높낮이를 다르게 하고, 글자 전체를 물결로 흔든 뒤, 가는 방해선 2개·짧은 곡선·점을 얹는다.
 * 사람이 읽기 쉽도록 방해선은 글자 획보다 가늘다. 상태가 없어 여러 스레드가 함께 써도 된다(시험이 정답을 가로채려고 상속할 수 있게 final 이 아니다).</p>
 */
public class CaptchaTextImages {

    /** 헷갈리는 글자(I·L·O·Q·0·1)를 뺀 대문자·숫자 */
    public static final String ALPHABET = "ABCDEFGHJKMNPRSTUVWXYZ23456789";
    public static final int WIDTH = 280;
    public static final int HEIGHT = 80;
    public static final int LENGTH = 5;

    /** 글자 칸 높이(단위) — 글자 모양은 위 0 · 아래 10 사이에 그린다 */
    private static final float GLYPH_HEIGHT = 10f;
    private static final Glyph[] GLYPHS = new Glyph[128];
    private static final Color[] INKS = {
        new Color(0x1F, 0x2A, 0x44), new Color(0x2B, 0x2F, 0x77), new Color(0x4A, 0x1F, 0x5C),
        new Color(0x12, 0x4A, 0x4F), new Color(0x5A, 0x24, 0x24), new Color(0x22, 0x22, 0x22)
    };

    static {
        // 글자 모양 — 단위 좌표(가로 0~6, 세로 0~10, 아래로 커진다). M=옮기기 L=선 Q=2차 곡선 C=3차 곡선(모두 절대 좌표)
        glyph('A', 6, "M0 10 L3 0 L6 10 M1.2 6.6 L4.8 6.6");
        glyph('B', 6, "M0 0 L0 10 M0 0 L3.4 0 C5.6 0 5.6 4.8 3.4 4.8 L0 4.8 M3.4 4.8 C6.2 4.8 6.2 10 3.4 10 L0 10");
        glyph('C', 6, "M5.8 2 C4.8 -0.6 0 -0.8 0 5 C0 10.8 4.8 10.6 5.8 8");
        glyph('D', 6, "M0 0 L0 10 L2.4 10 C6.6 10 6.6 0 2.4 0 L0 0");
        glyph('E', 5.5f, "M5.5 0 L0 0 L0 10 L5.5 10 M0 4.9 L4.4 4.9");
        glyph('F', 5.5f, "M5.5 0 L0 0 L0 10 M0 4.9 L4.4 4.9");
        glyph('G', 6, "M5.8 2 C4.8 -0.6 0 -0.8 0 5 C0 10.8 6 10.8 6 6.6 L6 5.6 L3.4 5.6");
        glyph('H', 6, "M0 0 L0 10 M6 0 L6 10 M0 5 L6 5");
        glyph('J', 5.5f, "M2.2 0 L5.5 0 M4.6 0 L4.6 7 C4.6 10.6 0.4 10.6 0 7.6");
        glyph('K', 6, "M0 0 L0 10 M5.8 0 L0 6.2 M2.1 4 L6 10");
        glyph('M', 7, "M0 10 L0 0 L3.5 6.4 L7 0 L7 10");
        glyph('N', 6, "M0 10 L0 0 L6 10 L6 0");
        glyph('P', 6, "M0 10 L0 0 L3.4 0 C6.2 0 6.2 5.6 3.4 5.6 L0 5.6");
        glyph('R', 6, "M0 10 L0 0 L3.4 0 C6.2 0 6.2 5.6 3.4 5.6 L0 5.6 M3 5.6 L6 10");
        glyph('S', 6, "M5.6 1.8 C4.6 -0.5 0.4 -0.6 0.4 2.6 C0.4 5.1 5.8 4.7 5.8 7.4 C5.8 10.7 1 10.7 0 8.2");
        glyph('T', 6, "M0 0 L6 0 M3 0 L3 10");
        glyph('U', 6, "M0 0 L0 6.6 C0 10.7 6 10.7 6 6.6 L6 0");
        glyph('V', 6, "M0 0 L3 10 L6 0");
        glyph('W', 7.6f, "M0 0 L1.9 10 L3.8 3 L5.7 10 L7.6 0");
        glyph('X', 6, "M0 0 L6 10 M6 0 L0 10");
        glyph('Y', 6, "M0 0 L3 5.2 L6 0 M3 5.2 L3 10");
        glyph('Z', 6, "M0 0 L6 0 L0 10 L6 10");
        glyph('2', 6, "M0.3 2.6 C0.8 -0.7 5.8 -0.8 5.8 2.8 C5.8 5.2 2.2 6.6 0 10 L6 10");
        glyph('3', 6, "M0.3 1.6 C1.6 -0.6 5.6 -0.4 5.6 2.6 C5.6 4.5 4 5 2.5 5 C4.3 5 6 5.7 6 7.6 C6 10.7 1.2 10.7 0 8.4");
        glyph('4', 6, "M4.6 10 L4.6 0 L0 7 L6 7");
        glyph('5', 6, "M5.6 0 L0.9 0 L0.4 4.7 C2.8 3 6 3.9 6 7 C6 10.7 1.2 10.7 0 8.6");
        glyph('6', 6, "M5.2 0.9 C2 -0.9 0 2 0 6.4 C0 10.7 6 10.7 6 7 C6 3.8 0.5 3.8 0.2 6.6");
        glyph('7', 6, "M0 0 L6 0 L2.2 10");
        glyph('8', 6, "M3 4.8 C0.5 4.8 0.5 0 3 0 C5.5 0 5.5 4.8 3 4.8 C-0.2 4.8 -0.2 10 3 10 C6.2 10 6.2 4.8 3 4.8");
        glyph('9', 6, "M0.8 9.1 C4 10.9 6 8 6 3.6 C6 -0.7 0 -0.7 0 3 C0 6.2 5.5 6.2 5.8 3.4");
        for (int i = 0; i < ALPHABET.length(); i++) {
            if (GLYPHS[ALPHABET.charAt(i)] == null) {
                throw new IllegalStateException("글자 모양이 없다: " + ALPHABET.charAt(i));
            }
        }
    }

    /** 만든 그림과 정답(대문자) */
    public record TextImage(String answer, byte[] png) {
    }

    private record Glyph(Path2D.Float path, float width) {
    }

    /**
     * 새 그림을 만든다.
     *
     * @param secure 정답 글자를 고를 난수(예측할 수 없어야 한다). 모양 흔들기는 여기서 씨앗을 받은 빠른 난수로 한다
     */
    public TextImage create(SecureRandom secure) {
        char[] answer = new char[LENGTH];
        for (int i = 0; i < LENGTH; i++) {
            answer[i] = ALPHABET.charAt(secure.nextInt(ALPHABET.length()));
        }
        String text = new String(answer);
        return new TextImage(text, png(render(text, new SplittableRandom(secure.nextLong()))));
    }

    /** 정해진 글자로 그린다(시험·견본용) */
    BufferedImage render(String text, SplittableRandom r) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_SPEED);

            // 바탕 — 옅은 두 색의 기울기
            g.setPaint(new GradientPaint(0, 0, pale(r), WIDTH, HEIGHT, pale(r)));
            g.fillRect(0, 0, WIDTH, HEIGHT);
            Color ink = INKS[r.nextInt(INKS.length)];

            // 바탕 잔점(옅게)
            g.setColor(new Color(ink.getRed(), ink.getGreen(), ink.getBlue(), 40));
            for (int i = 0; i < 60; i++) {
                double d = 1 + r.nextDouble() * 2;
                g.fill(new Ellipse2D.Double(r.nextDouble() * WIDTH, r.nextDouble() * HEIGHT, d, d));
            }

            // 글자 — 글자마다 크기·기울기·비틀기·높낮이를 다르게 놓는다
            float[] scale = new float[text.length()];
            float total = 0;
            for (int i = 0; i < text.length(); i++) {
                scale[i] = (float) (3.9 + r.nextDouble() * 0.6);
                total += GLYPHS[text.charAt(i)].width() * scale[i];
            }
            float[] gap = new float[Math.max(0, text.length() - 1)];
            for (int i = 0; i < gap.length; i++) {
                gap[i] = (float) (12 + r.nextDouble() * 7);
                total += gap[i];
            }
            double slack = Math.max(0, WIDTH - 28 - total);
            double x = 14 + r.nextDouble() * slack;
            Path2D.Float letters = new Path2D.Float();
            for (int i = 0; i < text.length(); i++) {
                Glyph glyph = GLYPHS[text.charAt(i)];
                double w = glyph.width() * scale[i];
                AffineTransform at = new AffineTransform();
                at.translate(x + w / 2, HEIGHT / 2.0 + (r.nextDouble() - 0.5) * 10);
                at.rotate((r.nextDouble() - 0.5) * 0.55);
                at.shear((r.nextDouble() - 0.5) * 0.35, 0);
                at.scale(scale[i], scale[i] * (0.95 + r.nextDouble() * 0.12));
                at.translate(-glyph.width() / 2.0, -GLYPH_HEIGHT / 2);
                letters.append(glyph.path().getPathIterator(at), false);
                x += w + (i < gap.length ? gap[i] : 0);
            }
            g.setColor(ink);
            g.setStroke(new BasicStroke((float) (4.6 + r.nextDouble() * 1.0), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(wave(letters, r));

            // 방해선 — 글자 획보다 가는 곡선 2개가 그림을 가로지른다
            g.setStroke(new BasicStroke((float) (1.8 + r.nextDouble() * 0.6), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 0; i < 2; i++) {
                g.draw(new CubicCurve2D.Double(-10, 15 + r.nextDouble() * 50,
                        WIDTH * 0.33, r.nextDouble() * HEIGHT, WIDTH * 0.66, r.nextDouble() * HEIGHT,
                        WIDTH + 10, 15 + r.nextDouble() * 50));
            }
            // 짧은 곡선·점 — 글자 자르기를 헷갈리게
            g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 0; i < 4; i++) {
                double sx = r.nextDouble() * WIDTH;
                double sy = r.nextDouble() * HEIGHT;
                g.draw(new QuadCurve2D.Double(sx, sy, sx + (r.nextDouble() - 0.5) * 24, sy + (r.nextDouble() - 0.5) * 24,
                        sx + (r.nextDouble() - 0.5) * 28, sy + (r.nextDouble() - 0.5) * 20));
            }
            for (int i = 0; i < 12; i++) {
                double d = 2 + r.nextDouble() * 1.5;
                g.fill(new Ellipse2D.Double(r.nextDouble() * WIDTH, r.nextDouble() * HEIGHT, d, d));
            }
        } finally {
            g.dispose();
        }
        return image;
    }

    /** 글자 전체를 물결로 흔든다 — 곡선을 잘게 편 뒤 점마다 사인 꼴로 옮긴다 */
    private static Shape wave(Path2D.Float letters, SplittableRandom r) {
        double ampY = 2.5 + r.nextDouble() * 2.5;
        double freqY = (2 * Math.PI) / (110 + r.nextDouble() * 70);
        double phaseY = r.nextDouble() * 2 * Math.PI;
        double ampX = 1 + r.nextDouble() * 1.5;
        double freqX = (2 * Math.PI) / (50 + r.nextDouble() * 30);
        double phaseX = r.nextDouble() * 2 * Math.PI;
        Path2D.Float out = new Path2D.Float(Path2D.WIND_NON_ZERO, 2048);
        float[] p = new float[6];
        for (PathIterator it = letters.getPathIterator(null, 0.3); !it.isDone(); it.next()) {
            int type = it.currentSegment(p);
            float px = (float) (p[0] + ampX * Math.sin(p[1] * freqX + phaseX));
            float py = (float) (p[1] + ampY * Math.sin(p[0] * freqY + phaseY));
            switch (type) {
                case PathIterator.SEG_MOVETO -> out.moveTo(px, py);
                case PathIterator.SEG_LINETO -> out.lineTo(px, py);
                case PathIterator.SEG_CLOSE -> out.closePath();
                default -> { } // 편 경로라 다른 구간은 없다
            }
        }
        return out;
    }

    private static Color pale(SplittableRandom r) {
        return new Color(232 + r.nextInt(20), 232 + r.nextInt(20), 232 + r.nextInt(20));
    }

    /** PNG 로 굽는다 — 디스크 임시 파일 없이 메모리에서 */
    static byte[] png(BufferedImage image) {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("png");
        if (!writers.hasNext()) {
            throw new IllegalStateException("PNG 쓰개가 없다");
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(16 * 1024);
        try (ImageOutputStream out = new MemoryCacheImageOutputStream(bytes)) {
            writer.setOutput(out);
            writer.write(image);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }

    // --- 글자 모양 읽기 ---

    private static void glyph(char c, float width, String path) {
        GLYPHS[c] = new Glyph(parse(path), width);
    }

    private static Path2D.Float parse(String d) {
        Path2D.Float path = new Path2D.Float();
        String[] t = d.trim().split("\\s+");
        int i = 0;
        while (i < t.length) {
            String cmd = t[i];
            char op = cmd.charAt(0);
            // 명령 글자 바로 뒤에 첫 수가 붙어 있다(M0 10)
            float[] n = new float[op == 'C' ? 6 : op == 'Q' ? 4 : 2];
            n[0] = Float.parseFloat(cmd.substring(1));
            for (int k = 1; k < n.length; k++) {
                n[k] = Float.parseFloat(t[i + k]);
            }
            switch (op) {
                case 'M' -> path.moveTo(n[0], n[1]);
                case 'L' -> path.lineTo(n[0], n[1]);
                case 'Q' -> path.quadTo(n[0], n[1], n[2], n[3]);
                case 'C' -> path.curveTo(n[0], n[1], n[2], n[3], n[4], n[5]);
                default -> throw new IllegalArgumentException("모르는 경로 명령: " + op);
            }
            i += n.length;
        }
        return path;
    }
}
