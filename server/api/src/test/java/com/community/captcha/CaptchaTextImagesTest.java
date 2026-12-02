package com.community.captcha;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.SplittableRandom;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 글자 그림(guest-text-captcha-contract 「API」) — 크기·글자표·글꼴 없이 그리기. */
class CaptchaTextImagesTest {

    @BeforeAll
    static void headless() {
        System.setProperty("java.awt.headless", "true"); // 운영 WAS 와 같게(이미 AWT 가 올라와 있으면 효과 없음)
    }

    @Test
    void 글자_5개_280x80_PNG() throws IOException {
        CaptchaTextImages.TextImage image = new CaptchaTextImages().create(new SecureRandom());
        assertThat(image.answer()).hasSize(CaptchaTextImages.LENGTH);
        assertThat(image.answer().chars()).allMatch(ch -> CaptchaTextImages.ALPHABET.indexOf(ch) >= 0);
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(image.png()));
        assertThat(decoded.getWidth()).isEqualTo(280);
        assertThat(decoded.getHeight()).isEqualTo(80);
    }

    @Test
    void 글자표의_모든_글자를_그린다() {
        CaptchaTextImages images = new CaptchaTextImages();
        String alphabet = CaptchaTextImages.ALPHABET;
        for (int i = 0; i < alphabet.length(); i += CaptchaTextImages.LENGTH) {
            String text = alphabet.substring(i, Math.min(alphabet.length(), i + CaptchaTextImages.LENGTH));
            BufferedImage image = images.render(text, new SplittableRandom(i));
            assertThat(darkPixels(image)).as(text).isGreaterThan(1500); // 글자 획이 실제로 그려졌다
        }
    }

    private static int darkPixels(BufferedImage image) {
        int dark = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int rgb = image.getRGB(x, y);
                int luma = (((rgb >> 16) & 0xFF) * 3 + ((rgb >> 8) & 0xFF) * 6 + (rgb & 0xFF)) / 10;
                if (luma < 128) {
                    dark++;
                }
            }
        }
        return dark;
    }
}
