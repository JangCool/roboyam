package com.community.stock.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.community.stock.client.StockDartCorps.Corp;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;

/** DART 회사 목록 zip 읽기({@link StockDartCorps#parse}) — 종목코드 6자리 줄만 · 같은 종목코드는 늦은 수정일 · 키 오류 본문은 상태 코드로. */
class StockDartCorpsTest {

    private static byte[] zip(String name, String xml) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(out)) {
            z.putNextEntry(new ZipEntry(name));
            z.write(xml.getBytes(StandardCharsets.UTF_8));
            z.closeEntry();
        }
        return out.toByteArray();
    }

    private static String row(String corp, String name, String en, String stock, String modified) {
        return "<list><corp_code>" + corp + "</corp_code><corp_name>" + name + "</corp_name><corp_eng_name>" + en + "</corp_eng_name><stock_code>" + stock
                + "</stock_code><modify_date>" + modified + "</modify_date></list>";
    }

    @Test
    void 종목코드가_6자리인_줄만_읽는다() throws IOException {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><result>"
                + row("00126380", "삼성전자", "SAMSUNG ELECTRONICS CO,.LTD", "005930", "20260102")
                + row("00434003", "다코", "Daco corporation", " ", "20170630")
                + row("00164779", "에스케이하이닉스", "SK hynix Inc.", "000660", "20251231")
                + row("01234567", "이상한", "", "12345", "20250101")
                + row("00999999", "&amp;특수", "", "123456", "bad")
                + "</result>";
        List<Corp> corps = StockDartCorps.parse(zip("CORPCODE.xml", xml));
        assertThat(corps).extracting(Corp::stockCode).containsExactly("005930", "000660", "123456");
        Corp samsung = corps.get(0);
        assertThat(samsung.corpCode()).isEqualTo("00126380");
        assertThat(samsung.name()).isEqualTo("삼성전자");
        assertThat(samsung.nameEn()).isEqualTo("SAMSUNG ELECTRONICS CO,.LTD");
        assertThat(samsung.modified()).isEqualTo(LocalDate.of(2026, 1, 2));
        Corp odd = corps.get(2);
        assertThat(odd.name()).isEqualTo("&특수");
        assertThat(odd.nameEn()).isNull();
        assertThat(odd.modified()).isNull();
    }

    @Test
    void 같은_종목코드는_DART_수정일이_늦은_줄() throws IOException {
        String xml = "<result>" + row("00000001", "옛이름", "", "111111", "20240101") + row("00000002", "새이름", "", "111111", "20250101")
                + row("00000003", "더옛이름", "", "111111", "20230101") + "</result>";
        List<Corp> corps = StockDartCorps.parse(zip("CORPCODE.xml", xml));
        assertThat(corps).singleElement().satisfies(c -> {
            assertThat(c.corpCode()).isEqualTo("00000002");
            assertThat(c.name()).isEqualTo("새이름");
        });
    }

    @Test
    void zip이_아니면_DART_상태_코드로_실패한다() {
        byte[] body = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><result><status>010</status><message>등록되지 않은 키입니다.</message></result>"
                .getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> StockDartCorps.parse(body)).isInstanceOfSatisfying(StockFetchException.class, e -> {
            assertThat(e.source()).isEqualTo("DART");
            assertThat(e.reason()).isEqualTo("STATUS_010");
        });
        assertThatThrownBy(() -> StockDartCorps.parse("oops".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOfSatisfying(StockFetchException.class, e -> assertThat(e.reason()).isEqualTo("NOT_ZIP"));
    }

    @Test
    void zip_안에_xml이_없거나_깨졌으면_실패한다() throws IOException {
        assertThatThrownBy(() -> StockDartCorps.parse(zip("readme.txt", "hi")))
                .isInstanceOfSatisfying(StockFetchException.class, e -> assertThat(e.reason()).isEqualTo("NO_XML"));
        assertThatThrownBy(() -> StockDartCorps.parse(zip("CORPCODE.xml", "<result><list><corp_code>")))
                .isInstanceOfSatisfying(StockFetchException.class, e -> assertThat(e.reason()).isEqualTo("BAD_XML"));
    }

    @Test
    void 외부_개체를_읽지_않는다() throws IOException {
        String xml = "<?xml version=\"1.0\"?><!DOCTYPE r [<!ENTITY x SYSTEM \"file:///etc/passwd\">]><result>" + row("00000001", "&x;", "", "111111", "20240101")
                + "</result>";
        assertThatThrownBy(() -> StockDartCorps.parse(zip("CORPCODE.xml", xml))).isInstanceOf(StockFetchException.class);
    }
}
