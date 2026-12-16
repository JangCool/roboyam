package com.community.stock.client;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;

/**
 * DART 오픈API 회사 목록·기업개황(채팅 「/」 종목 고르기의 국내 상장사 — 관리자 배치 {@code stock-corp-sync}).
 * <ul>
 *   <li>{@code GET https://opendart.fss.or.kr/api/corpCode.xml?crtfc_key=…} → zip 한 개, 안에 {@code CORPCODE.xml}
 *       ({@code <result><list><corp_code/><corp_name/><corp_eng_name/><stock_code/><modify_date/></list>…}, 약 10만 줄 — StAX 로 흘려 읽는다).
 *       키가 틀리면 zip 대신 {@code <result><status>010</status>…} 같은 본문이 온다.</li>
 *   <li>{@code GET https://opendart.fss.or.kr/api/company.json?crtfc_key=…&corp_code=…} → {@code {"status":"000","corp_cls":"Y",…}} (Y 유가 · K 코스닥 · N 코넥스 · E 기타).</li>
 * </ul>
 * 던지는 것은 {@link StockFetchException} 뿐이고, 사유는 HTTP 코드·DART 상태 코드·꼴 오류 이름뿐이다 — 키가 든 주소는 어디에도 싣지 않는다({@link StockDartSource} 와 같다).
 */
@Component
public class StockDartCorps {

    static final String CORP_CODE = "https://opendart.fss.or.kr/api/corpCode.xml";
    static final String COMPANY = "https://opendart.fss.or.kr/api/company.json";
    private static final Pattern STATUS = Pattern.compile("<status>\\s*(\\d{3})\\s*</status>");
    private static final Pattern STOCK_CODE = Pattern.compile("\\d{6}");
    private static final Pattern CORP_CODE_FORM = Pattern.compile("\\d{8}");
    private static final DateTimeFormatter DAY = DateTimeFormatter.BASIC_ISO_DATE;
    static final int NAME_MAX = 100;
    static final int NAME_EN_MAX = 200;

    /** 회사 목록 한 줄(종목코드가 6자리인 줄만) */
    public record Corp(String stockCode, String corpCode, String name, String nameEn, LocalDate modified) {
    }

    /** 기업개황 한 번 — {@code status} = DART 상태 코드({@code 000} 정상 · {@code 013} 없음 …), {@code corpCls} = 정상일 때 법인구분(없으면 null) */
    public record Company(String status, String corpCls) {
    }

    private final StockHttp http;

    public StockDartCorps(StockHttp http) {
        this.http = http;
    }

    /** 회사 목록 받기 — 종목코드가 6자리인 줄만(같은 종목코드가 여러 번이면 DART 수정일이 늦은 줄) */
    public List<Corp> corps(String key) {
        URI uri = UriComponentsBuilder.fromUriString(CORP_CODE).queryParam("crtfc_key", key).encode().build().toUri();
        return parse(http.getBytesRetrying(StockDartSource.DART, uri)); // 수 MB zip — 받는 도중 끊기면 다시(운영 2026-12-13·14 실패)
    }

    /** 기업개황 한 번 — 연결 실패는 {@link StockFetchException} */
    public Company company(String key, String corpCode) {
        URI uri = UriComponentsBuilder.fromUriString(COMPANY).queryParam("crtfc_key", key).queryParam("corp_code", corpCode).encode().build().toUri();
        JsonNode body = http.getJson(StockDartSource.DART, uri);
        String status = body.path("status").asString("");
        if (!status.matches("\\d{3}")) {
            status = "UNKNOWN";
        }
        String cls = body.path("corp_cls").asString("").trim();
        return new Company(status, "000".equals(status) && cls.matches("[A-Z]") ? cls : null);
    }

    /** 받은 zip → 목록. zip 이 아니면 본문의 DART 상태 코드로({@code STATUS_xxx}) 아니면 {@code NOT_ZIP} */
    static List<Corp> parse(byte[] body) {
        if (body.length < 2 || body[0] != 'P' || body[1] != 'K') {
            String head = new String(body, 0, Math.min(body.length, 2048), StandardCharsets.UTF_8);
            Matcher m = STATUS.matcher(head);
            throw new StockFetchException(StockDartSource.DART, m.find() ? "STATUS_" + m.group(1) : "NOT_ZIP");
        }
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(body), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (!entry.isDirectory() && entry.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".xml")) {
                    return read(zip);
                }
            }
        } catch (IOException e) {
            throw new StockFetchException(StockDartSource.DART, "BAD_ZIP");
        }
        throw new StockFetchException(StockDartSource.DART, "NO_XML");
    }

    /** CORPCODE.xml 흘려 읽기 — 외부 개체·DTD 는 막는다 */
    static List<Corp> read(InputStream in) {
        XMLInputFactory factory = XMLInputFactory.newFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        Map<String, Corp> byCode = new LinkedHashMap<>();
        XMLStreamReader r = null;
        try {
            r = factory.createXMLStreamReader(in, "UTF-8");
            Map<String, String> row = null;
            String field = null;
            StringBuilder text = new StringBuilder();
            while (r.hasNext()) {
                int ev = r.next();
                if (ev == XMLStreamConstants.START_ELEMENT) {
                    String name = r.getLocalName();
                    if ("list".equals(name)) {
                        row = new LinkedHashMap<>();
                    } else if (row != null) {
                        field = name;
                        text.setLength(0);
                    }
                } else if ((ev == XMLStreamConstants.CHARACTERS || ev == XMLStreamConstants.CDATA) && field != null) {
                    text.append(r.getText());
                } else if (ev == XMLStreamConstants.END_ELEMENT) {
                    String name = r.getLocalName();
                    if ("list".equals(name) && row != null) {
                        Corp c = corp(row);
                        if (c != null) {
                            byCode.merge(c.stockCode(), c, StockDartCorps::later);
                        }
                        row = null;
                    } else if (field != null && field.equals(name)) {
                        row.put(field, text.toString().trim());
                        field = null;
                    }
                }
            }
        } catch (XMLStreamException e) {
            throw new StockFetchException(StockDartSource.DART, "BAD_XML");
        } finally {
            if (r != null) {
                try {
                    r.close();
                } catch (XMLStreamException ignored) {
                    // 닫기 실패는 결과에 영향이 없다
                }
            }
        }
        return new ArrayList<>(byCode.values());
    }

    private static Corp corp(Map<String, String> row) {
        String stock = row.getOrDefault("stock_code", "");
        String corp = row.getOrDefault("corp_code", "");
        String name = row.getOrDefault("corp_name", "");
        if (!STOCK_CODE.matcher(stock).matches() || !CORP_CODE_FORM.matcher(corp).matches() || name.isEmpty()) {
            return null;
        }
        String en = row.getOrDefault("corp_eng_name", "");
        return new Corp(stock, corp, cut(name, NAME_MAX), en.isEmpty() ? null : cut(en, NAME_EN_MAX), date(row.get("modify_date")));
    }

    /** 같은 종목코드 두 줄 — DART 수정일이 늦은 줄(같거나 모르면 뒤에 나온 줄) */
    static Corp later(Corp a, Corp b) {
        if (a.modified() != null && (b.modified() == null || a.modified().isAfter(b.modified()))) {
            return a;
        }
        return b;
    }

    private static LocalDate date(String s) {
        try {
            return s == null || !s.matches("\\d{8}") ? null : LocalDate.parse(s, DAY);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
