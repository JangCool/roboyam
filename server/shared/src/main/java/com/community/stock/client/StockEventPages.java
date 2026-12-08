package com.community.stock.client;

import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * 경제 일정 공식 출처 페이지(HTML) 받기·읽기 — 자동 채우기 배치 {@code stock-event-sync} 만 부른다(관리자 서버, 하루 한 번).
 * 키·API 가 없는 공개 일정 페이지라 HTML 을 정규식으로 읽는다(페이지 모양이 바뀌면 그 출처만 {@code NO_ROWS} 로 실패한다 — 가짜 값을 만들지 않는다).
 * 날짜는 각 출처의 <b>현지 날짜</b> 그대로 돌려준다(시간대 계산은 부르는 쪽).
 *
 * <p>주소는 상수다 — 주소만 바꿔서는 쓸 수 없고(읽는 규칙이 그 페이지 모양에 묶여 있다) 바뀌면 코드도 같이 고쳐야 해서, 공공데이터 API 주소처럼
 * 설정 표({@code public_data_endpoints})로 빼지 않았다.
 *
 * <p>HTTP: 일반 브라우저 User-Agent(일부 출처가 이름 없는 클라이언트를 막는다) · 연결 5초 · 읽기 20초(한국은행 페이지가 1MB 남짓) · 다른 곳으로 넘기지 않는다(redirect 막음 —
 * 3xx 면 읽을 줄이 없어 {@code NO_ROWS}). 본문 글자셋은 응답 머리의 charset, 없으면 UTF-8.
 */
@Component
public class StockEventPages {

    public static final String FOMC = "FOMC";
    public static final String BEA = "BEA";
    public static final String ECB = "ECB";
    public static final String BOJ = "BOJ";
    public static final String BOK = "BOK";

    static final URI FOMC_URL = URI.create("https://www.federalreserve.gov/monetarypolicy/fomccalendars.htm");
    static final URI BEA_URL = URI.create("https://www.bea.gov/news/schedule");
    static final URI ECB_URL = URI.create("https://www.ecb.europa.eu/press/calendars/mgcgc/html/index.en.html");
    static final URI BOJ_URL = URI.create("https://www.boj.or.jp/en/mopo/mpmsche_minu/index.htm");
    static final String BOK_URL = "https://www.bok.or.kr/portal/singl/crncyPolicyDrcMtg/listYear.do?mtgSe=A&menuNo=200755&pYear=";

    static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    static final Duration READ_TIMEOUT = Duration.ofSeconds(20);

    /** 회의·발표 하루(현지 날짜). {@code note} = 출처가 붙인 표시(FOMC 「통화정책 전략 회의」면 {@code STRATEGY}, 없으면 null) */
    public record Day(LocalDate date, String note) {
    }

    /** BEA 발표 하나 — 발표 날짜·시각(미국 동부, 표에 없으면 null) · 자료의 달(「November 2026」) */
    public record Release(LocalDate date, LocalTime time, YearMonth period) {
    }

    private final RestClient client;

    public StockEventPages() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT).followRedirects(HttpClient.Redirect.NEVER).build());
        factory.setReadTimeout(READ_TIMEOUT);
        this.client = RestClient.builder().requestFactory(factory).defaultHeader("User-Agent", USER_AGENT)
                .defaultHeader("Accept-Language", "en-US,en;q=0.9,ko;q=0.8").build();
    }

    /** FOMC 회의(모든 연도 패널 — 잠정 연도 포함, notation vote 등 회의가 아닌 줄 제외). 날짜 = 회의 마지막 날 */
    public List<Day> fomc() {
        return parseFomc(get(FOMC, FOMC_URL));
    }

    /** BEA 발표 일정 중 「Personal Income and Outlays」(PCE)만 */
    public List<Release> beaPce() {
        return parseBeaPce(get(BEA, BEA_URL));
    }

    /** ECB 통화정책 회의 결정일(이틀 회의의 둘째 날 · 하루 회의는 그날 — 기자회견이 붙은 날) */
    public List<Day> ecb() {
        return parseEcb(get(ECB, ECB_URL));
    }

    /** 일본은행 금융정책 결정 회의(모든 연도 표) — 날짜 = 회의 마지막 날 */
    public List<Day> boj() {
        return parseBoj(get(BOJ, BOJ_URL));
    }

    /**
     * 한국은행 통화정책방향 결정회의 그 해 일정. 페이지가 다른 해를 보여 주면(그 해 일정을 아직 올리지 않음) 빈 목록.
     */
    public List<Day> bok(int year) {
        return parseBok(get(BOK, URI.create(BOK_URL + year)), year);
    }

    String get(String source, URI uri) {
        ResponseEntity<byte[]> response;
        try {
            response = client.get().uri(uri).accept(MediaType.TEXT_HTML, MediaType.ALL).retrieve().toEntity(byte[].class);
        } catch (RuntimeException e) {
            throw StockFetchException.of(source, e);
        }
        byte[] body = response.getBody();
        if (body == null || body.length == 0) {
            throw new StockFetchException(source, "EMPTY");
        }
        MediaType type = response.getHeaders().getContentType();
        Charset charset = type != null && type.getCharset() != null ? type.getCharset() : StandardCharsets.UTF_8;
        return new String(body, charset);
    }

    // ---- FOMC ----------------------------------------------------------------------------------------------------

    private static final Pattern FOMC_PANEL = Pattern.compile("<h4>\\s*<a[^>]*>\\s*(\\d{4}) FOMC Meetings\\s*</a>\\s*</h4>");
    private static final Pattern FOMC_MEETING = Pattern.compile(
            "fomc-meeting__month[^\"]*\"[^>]*>\\s*<strong>([^<]+)</strong>\\s*</div>\\s*<div class=\"fomc-meeting__date[^\"]*\"[^>]*>([^<]+)</div>");
    /** 「27-28」 「17-18*」 「30-1」(달을 넘김) 「22」 — 괄호가 붙은 줄(notation vote · unscheduled)은 회의 일정이 아니다 */
    private static final Pattern FOMC_DAYS = Pattern.compile("(\\d{1,2})(?:\\s*-\\s*(\\d{1,2}))?\\s*\\*?");

    static List<Day> parseFomc(String html) {
        List<Day> out = new ArrayList<>();
        Matcher panel = FOMC_PANEL.matcher(html);
        List<int[]> bounds = new ArrayList<>();
        List<Integer> years = new ArrayList<>();
        while (panel.find()) {
            bounds.add(new int[] {panel.end(), html.length()});
            years.add(Integer.parseInt(panel.group(1)));
            if (bounds.size() > 1) {
                bounds.get(bounds.size() - 2)[1] = panel.start();
            }
        }
        for (int i = 0; i < bounds.size(); i++) {
            String section = html.substring(bounds.get(i)[0], bounds.get(i)[1]);
            int year = years.get(i);
            Matcher m = FOMC_MEETING.matcher(section);
            List<int[]> starts = new ArrayList<>();
            List<String[]> found = new ArrayList<>();
            while (m.find()) {
                starts.add(new int[] {m.start(), m.end()});
                found.add(new String[] {m.group(1).strip(), m.group(2).strip()});
            }
            for (int j = 0; j < found.size(); j++) {
                String dayText = found.get(j)[1];
                Matcher d = FOMC_DAYS.matcher(dayText);
                if (!d.matches()) {
                    continue;
                }
                List<Integer> months = new ArrayList<>();
                for (String part : found.get(j)[0].split("/")) {
                    Integer month = month(part);
                    if (month != null) {
                        months.add(month);
                    }
                }
                if (months.isEmpty()) {
                    continue;
                }
                int first = Integer.parseInt(d.group(1));
                int last = d.group(2) == null ? first : Integer.parseInt(d.group(2));
                int month = last < first && months.size() > 1 ? months.get(months.size() - 1) : months.get(0);
                int blockEnd = j + 1 < starts.size() ? starts.get(j + 1)[0] : section.length();
                String block = section.substring(starts.get(j)[1], blockEnd);
                String note = block.contains("Strategy Meeting") ? "STRATEGY" : null;
                try {
                    out.add(new Day(LocalDate.of(year, month, last), note));
                } catch (java.time.DateTimeException ignored) {
                    // 달력에 없는 날 — 읽기 실수라 넣지 않는다
                }
            }
        }
        if (bounds.isEmpty()) {
            throw new StockFetchException(FOMC, "NO_ROWS");
        }
        return out;
    }

    // ---- BEA ----------------------------------------------------------------------------------------------------

    private static final Pattern BEA_YEAR = Pattern.compile(">\\s*Year (\\d{4})\\s*<");
    private static final Pattern BEA_ROW = Pattern.compile("<tr[^>]*>(.*?)</tr>", Pattern.DOTALL);
    private static final Pattern BEA_DATE = Pattern.compile("class=\"release-date\"[^>]*>\\s*([A-Z][a-z]+)\\.?\\s+(\\d{1,2})\\s*<");
    private static final Pattern BEA_TIME = Pattern.compile("<small[^>]*>\\s*(\\d{1,2}):(\\d{2})\\s*([AP])\\.?M\\.?\\s*</small>", Pattern.CASE_INSENSITIVE);
    private static final Pattern BEA_TITLE = Pattern.compile("release-title[^>]*>\\s*([^<]+?)\\s*</td>");
    private static final Pattern BEA_PCE = Pattern.compile("^Personal Income and Outlays,\\s+([A-Z][a-z]+)\\s+(\\d{4})\\b");

    static List<Release> parseBeaPce(String html) {
        List<Integer> yearAt = new ArrayList<>();
        List<Integer> yearValue = new ArrayList<>();
        Matcher y = BEA_YEAR.matcher(html);
        while (y.find()) {
            yearAt.add(y.start());
            yearValue.add(Integer.parseInt(y.group(1)));
        }
        if (yearAt.isEmpty()) {
            throw new StockFetchException(BEA, "NO_ROWS");
        }
        List<Release> out = new ArrayList<>();
        int rows = 0;
        Matcher row = BEA_ROW.matcher(html);
        while (row.find()) {
            String tr = row.group(1);
            Matcher date = BEA_DATE.matcher(tr);
            Matcher title = BEA_TITLE.matcher(tr);
            if (!date.find() || !title.find()) {
                continue;
            }
            rows++;
            Matcher pce = BEA_PCE.matcher(title.group(1).strip());
            if (!pce.find()) {
                continue;
            }
            Integer year = null;
            for (int i = 0; i < yearAt.size() && yearAt.get(i) < row.start(); i++) {
                year = yearValue.get(i);
            }
            Integer month = month(date.group(1));
            Integer periodMonth = month(pce.group(1));
            if (year == null || month == null || periodMonth == null) {
                continue;
            }
            LocalTime time = null;
            Matcher t = BEA_TIME.matcher(tr);
            if (t.find()) {
                int hour = Integer.parseInt(t.group(1)) % 12 + ("P".equalsIgnoreCase(t.group(3)) ? 12 : 0);
                time = LocalTime.of(hour, Integer.parseInt(t.group(2)));
            }
            try {
                out.add(new Release(LocalDate.of(year, month, Integer.parseInt(date.group(2))), time, YearMonth.of(Integer.parseInt(pce.group(2)), periodMonth)));
            } catch (java.time.DateTimeException ignored) {
                // 달력에 없는 날 — 넣지 않는다
            }
        }
        if (rows == 0) {
            throw new StockFetchException(BEA, "NO_ROWS");
        }
        return out;
    }

    // ---- ECB ----------------------------------------------------------------------------------------------------

    private static final Pattern ECB_ENTRY = Pattern.compile("<dt>\\s*(\\d{2})/(\\d{2})/(\\d{4})\\s*</dt>\\s*<dd>(.*?)</dd>", Pattern.DOTALL);

    static List<Day> parseEcb(String html) {
        List<Day> out = new ArrayList<>();
        int rows = 0;
        Matcher m = ECB_ENTRY.matcher(html);
        while (m.find()) {
            rows++;
            String text = m.group(4).replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").strip().toLowerCase(Locale.ROOT);
            if (!text.contains("monetary policy meeting") || text.contains("non-monetary")) {
                continue;
            }
            boolean decisionDay = text.contains("(day 2)") || (!text.contains("(day ") && text.contains("press conference"));
            if (!decisionDay) {
                continue;
            }
            try {
                out.add(new Day(LocalDate.of(Integer.parseInt(m.group(3)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(1))), null));
            } catch (java.time.DateTimeException ignored) {
                // 달력에 없는 날 — 넣지 않는다
            }
        }
        if (rows == 0) {
            throw new StockFetchException(ECB, "NO_ROWS");
        }
        return out;
    }

    // ---- BOJ ----------------------------------------------------------------------------------------------------

    private static final Pattern BOJ_SECTION = Pattern.compile("<h2 id=\"p(\\d{4})\">");
    private static final Pattern BOJ_TBODY = Pattern.compile("<tbody>(.*?)</tbody>", Pattern.DOTALL);
    private static final Pattern BOJ_ROW = Pattern.compile("<tr[^>]*>\\s*<td[^>]*>(.*?)</td>", Pattern.DOTALL);
    /** 「Jan. 22 (Thurs.)」 · 「23 (Fri.)」 — 달이 없으면 앞 달 */
    private static final Pattern BOJ_DAY = Pattern.compile("(?:([A-Z][a-z]+)\\.?\\s+)?(\\d{1,2})\\s*\\(");

    static List<Day> parseBoj(String html) {
        List<Day> out = new ArrayList<>();
        Matcher section = BOJ_SECTION.matcher(html);
        List<int[]> bounds = new ArrayList<>();
        List<Integer> years = new ArrayList<>();
        while (section.find()) {
            bounds.add(new int[] {section.end(), html.length()});
            years.add(Integer.parseInt(section.group(1)));
            if (bounds.size() > 1) {
                bounds.get(bounds.size() - 2)[1] = section.start();
            }
        }
        int rows = 0;
        for (int i = 0; i < bounds.size(); i++) {
            Matcher body = BOJ_TBODY.matcher(html.substring(bounds.get(i)[0], bounds.get(i)[1]));
            if (!body.find()) {
                continue;
            }
            Matcher row = BOJ_ROW.matcher(body.group(1));
            while (row.find()) {
                String cell = row.group(1).replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").strip();
                Integer month = null;
                Integer lastMonth = null;
                Integer lastDay = null;
                Matcher d = BOJ_DAY.matcher(cell);
                while (d.find()) {
                    if (d.group(1) != null) {
                        month = month(d.group(1));
                    }
                    if (month != null) {
                        lastMonth = month;
                        lastDay = Integer.parseInt(d.group(2));
                    }
                }
                if (lastMonth == null) {
                    continue;
                }
                rows++;
                try {
                    out.add(new Day(LocalDate.of(years.get(i), lastMonth, lastDay), null));
                } catch (java.time.DateTimeException ignored) {
                    // 달력에 없는 날 — 넣지 않는다
                }
            }
        }
        if (rows == 0) {
            throw new StockFetchException(BOJ, "NO_ROWS");
        }
        return out;
    }

    // ---- 한국은행 ----------------------------------------------------------------------------------------------------

    private static final Pattern BOK_YEAR = Pattern.compile("<h3>\\s*(\\d{4})년\\s*</h3>");
    private static final Pattern BOK_ROW = Pattern.compile("<th scope=\"row\">\\s*(\\d{1,2})월\\s*(\\d{1,2})일");

    static List<Day> parseBok(String html, int year) {
        Matcher y = BOK_YEAR.matcher(html);
        if (!y.find()) {
            throw new StockFetchException(BOK, "NO_ROWS");
        }
        if (Integer.parseInt(y.group(1)) != year) {
            return List.of();
        }
        List<Day> out = new ArrayList<>();
        Matcher m = BOK_ROW.matcher(html);
        while (m.find()) {
            try {
                out.add(new Day(LocalDate.of(year, Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))), null));
            } catch (java.time.DateTimeException ignored) {
                // 달력에 없는 날 — 넣지 않는다
            }
        }
        return out;
    }

    // ---- 공통 ----------------------------------------------------------------------------------------------------

    private static final List<String> MONTHS = List.of("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec");

    /** 영어 달 이름(「January」 「Jan.」 「Sept.」) → 1~12, 모르면 null */
    static Integer month(String text) {
        String t = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        if (t.length() < 3) {
            return null;
        }
        int i = MONTHS.indexOf(t.substring(0, 3));
        return i < 0 ? null : i + 1;
    }
}
