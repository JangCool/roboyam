package com.community.stock.client;

import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;

/**
 * DART 오픈API 공시검색 — {@code GET https://opendart.fss.or.kr/api/list.json?crtfc_key=…&bgn_de=YYYYMMDD&end_de=YYYYMMDD&pblntf_ty=B&page_no=1&page_count=100}
 * → {@code {"status":"000","total_page":3,"list":[{"corp_cls":"Y","corp_name":"…","stock_code":"005930","report_nm":"…","rcept_no":"20261207000123","rcept_dt":"20261207"}, …]}}.
 * 무료 인증키가 필요하다(관리자 화면 「주식 설정」에서 넣어 암호화해 둔다 — {@code StockDartKeys}). 상태 {@code 013}(조회된 데이터 없음)은 빈 목록이다.
 *
 * <p>던지는 것은 {@link StockFetchException} 뿐이고, 사유는 HTTP 코드나 DART 상태 코드뿐이다 — 키가 든 주소는 어디에도 싣지 않는다.
 */
@Component
public class StockDartSource {

    public static final String DART = "DART";
    static final String LIST = "https://opendart.fss.or.kr/api/list.json";
    static final int PAGE_COUNT = 100;
    /** 한 번에 넘길 최대 페이지(이틀 치 한 공시 유형이 이보다 많을 일은 없다 — 넘으면 거기서 멈춘다) */
    static final int MAX_PAGES = 50;
    private static final DateTimeFormatter DAY = DateTimeFormatter.BASIC_ISO_DATE;

    /** 공시 한 줄(받은 그대로 — 거르기·나누기는 수집기가 한다) */
    public record Filing(String rcpNo, String corpCls, String corpName, String stockCode, String reportNm, LocalDate rceptDt) {
    }

    private final StockHttp http;

    public StockDartSource(StockHttp http) {
        this.http = http;
    }

    /**
     * 키 시험 — 오늘 공시 한 줄만 부른다(관리자 키 저장 전). DART 상태 코드를 돌려준다({@code 000} 정상 · {@code 013} 오늘 공시 없음(정상) · {@code 010} 미등록 키 ·
     * {@code 011} 사용할 수 없는 키 · {@code 012} 접근할 수 없는 IP · {@code 020} 요청 한도 초과 · {@code 800} 점검 · {@code 901} 기간 만료 키 …). 연결 실패는 {@link StockFetchException}.
     */
    public String probe(String key, LocalDate today) {
        URI uri = UriComponentsBuilder.fromUriString(LIST)
                .queryParam("crtfc_key", key)
                .queryParam("bgn_de", today.format(DAY))
                .queryParam("end_de", today.format(DAY))
                .queryParam("page_no", 1)
                .queryParam("page_count", 1)
                .encode().build().toUri();
        String status = http.getJson(DART, uri).path("status").asString("");
        return status.matches("\\d{3}") ? status : "UNKNOWN";
    }

    /** 공시 유형({@code pblntf_ty}) 하나의 기간 안 공시 — 모든 페이지 */
    public List<Filing> list(String key, String pblntfTy, LocalDate from, LocalDate to) {
        List<Filing> out = new ArrayList<>();
        int totalPage = 1;
        for (int page = 1; page <= totalPage && page <= MAX_PAGES; page++) {
            URI uri = UriComponentsBuilder.fromUriString(LIST)
                    .queryParam("crtfc_key", key)
                    .queryParam("bgn_de", from.format(DAY))
                    .queryParam("end_de", to.format(DAY))
                    .queryParam("pblntf_ty", pblntfTy)
                    .queryParam("page_no", page)
                    .queryParam("page_count", PAGE_COUNT)
                    .encode().build().toUri();
            JsonNode body = http.getJsonRetrying(DART, uri); // 페이지 하나가 잠깐 느려 바퀴 전체가 실패하지 않게
            String status = body.path("status").asString("");
            if ("013".equals(status)) {
                return out;
            }
            if (!"000".equals(status)) {
                throw new StockFetchException(DART, "STATUS_" + (status.matches("\\d{3}") ? status : "UNKNOWN"));
            }
            totalPage = Math.max(1, body.path("total_page").asInt(1));
            for (JsonNode n : body.path("list")) {
                String rcpNo = n.path("rcept_no").asString("").trim();
                String name = n.path("report_nm").asString("").trim();
                LocalDate day = date(n.path("rcept_dt").asString(""));
                if (rcpNo.matches("\\d{14}") && !name.isEmpty() && day != null) {
                    String code = n.path("stock_code").asString("").trim();
                    out.add(new Filing(rcpNo, n.path("corp_cls").asString("").trim(), n.path("corp_name").asString("").trim(),
                            code.matches("\\d{6}") ? code : null, name, day));
                }
            }
        }
        return out;
    }

    private static LocalDate date(String s) {
        try {
            return s == null || !s.matches("\\d{8}") ? null : LocalDate.parse(s, DAY);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
