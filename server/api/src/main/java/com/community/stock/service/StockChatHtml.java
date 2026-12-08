package com.community.stock.service;

import com.community.board.service.RichText;
import com.community.dm.service.DmContactDetector;
import com.community.emoticon.service.EmoticonGuard;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.owasp.html.HtmlSanitizer;

/**
 * 주식 채팅 내용의 순수 규칙(stock-page-contract 「3차 실시간 채팅 서버」) — 허용 목록 정화 · 보이는 글자 수 · 링크 감지.
 * user-web {@code utils/util-stock-chat.ts}({@code runs}·{@code toHtml}·{@code length}·{@code hasLink})와 <b>같은 규칙</b>이다(한쪽을 고치면 다른 쪽도 고친다).
 *
 * <ul>
 *   <li>남기는 서식: 굵게({@code strong}·{@code b}·{@code font-weight: bold|600 이상}) · 팔레트 글자색({@code style="color"}·{@code <font color>} — {@link RichText#TEXT_COLORS} 안의 값만,
 *       팔레트 밖이면 기본 색, 색을 적지 않은 요소는 바깥 색을 잇는다). 그 밖의 태그·속성은 글자만 남기고, {@link #DROP_TAGS} 는 안의 글자까지 버린다.</li>
 *   <li>입력 칸이 그림으로 보여 주는 로보티콘 {@code <img data-emoticon-id="숫자">} 는 토큰 글자 {@code :emo-ID:} 로, 그 밖의 img 는 버린다.</li>
 *   <li>{@code br} 은 공백 하나, 블록({@code div}·{@code p}·{@code li})은 앞뒤에 공백 — 한 줄 채팅. 공백 모음은 한 칸으로, 앞뒤 공백은 뗀다.</li>
 *   <li>내보내는 모양: {@code <strong>} 이 바깥, {@code <span style="color:#rrggbb">} 가 안쪽, 글자는 HTML 이스케이프.</li>
 * </ul>
 * 파서는 OWASP 정화기의 낱말 나누기(이벤트만 받는다 — 태그 균형은 여기서 맞춘다)라 브라우저 DOMParser 와 공백 자리가 드물게 다를 수 있지만, 내보내는 HTML 은 늘 위 모양뿐이다.
 */
public final class StockChatHtml {

    /** 보이는 글자 최대(로보티콘 토큰 1자) */
    public static final int TEXT_MAX = 200;
    /** 받는 HTML 최대 길이 — 정화 전에 막는다(서식이 많아도 200자 내용이면 이 안이다) */
    public static final int RAW_MAX = 20_000;

    /** 같은 서식이 이어진 글자 */
    public record Run(String text, boolean bold, String color) {
    }

    /** 내용째 버리는 태그 — 글자도 남기지 않는다(화면 {@code DROP_TAGS} 와 같다) */
    static final Set<String> DROP_TAGS = Set.of("script", "style", "template", "iframe", "object", "embed", "noscript", "svg", "math", "video", "audio", "picture",
            "canvas", "textarea", "select", "input", "button", "head", "title", "meta", "link");
    /** 닫는 태그가 없는 요소 */
    private static final Set<String> VOID = Set.of("area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "param", "source", "track", "wbr");
    private static final Set<String> BLOCK = Set.of("div", "p", "li");
    private static final Pattern EMOTICON_ID = Pattern.compile("\\d{1,19}");
    /** 공백 모음 — 자바스크립트 {@code \s} 와 같은 글자들(줄바꿈 · nbsp · 전각 공백 포함) */
    private static final Pattern SPACES = Pattern.compile("[\\t\\n\\x0B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]+");
    private static final Pattern HEX_COLOR = Pattern.compile("#[0-9a-f]{6}");
    private static final Pattern RGB_COLOR = Pattern.compile("rgb\\(\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*\\)");

    private StockChatHtml() {
    }

    /** HTML 을 서식 조각으로 — 같은 서식은 이어 붙이고 공백을 정리한다 */
    public static List<Run> runs(String html) {
        if (html == null || html.isEmpty()) {
            return List.of();
        }
        Walker walker = new Walker();
        HtmlSanitizer.sanitize(html, walker);
        List<Run> out = new ArrayList<>();
        for (Run run : walker.raw) {
            String text = SPACES.matcher(run.text()).replaceAll(" ");
            if (text.isEmpty()) {
                continue;
            }
            Run last = out.isEmpty() ? null : out.getLast();
            if (last != null && last.bold() == run.bold() && Objects.equals(last.color(), run.color())) {
                // 이어 붙일 때 공백끼리 만나면 한 칸으로(블록 끝 · 시작 · br 이 겹친 자리) — 화면 runs 는 여기서 공백이 겹쳐 남지만 그리기 전에 한 번 더 줄인다
                String joined = last.text().endsWith(" ") && text.startsWith(" ") ? last.text() + text.substring(1) : last.text() + text;
                out.set(out.size() - 1, new Run(joined, last.bold(), last.color()));
            } else {
                out.add(new Run(text, run.bold(), run.color()));
            }
        }
        // 공백끼리 붙은 곳 · 앞뒤 공백 정리(화면과 같은 차례)
        for (int i = 1; i < out.size(); i++) {
            if (out.get(i - 1).text().endsWith(" ") && out.get(i).text().startsWith(" ")) {
                Run r = out.get(i);
                out.set(i, new Run(r.text().substring(1), r.bold(), r.color()));
            }
        }
        if (!out.isEmpty()) {
            Run first = out.getFirst();
            out.set(0, new Run(first.text().replaceFirst("^ +", ""), first.bold(), first.color()));
            Run end = out.getLast();
            out.set(out.size() - 1, new Run(end.text().replaceFirst(" +$", ""), end.bold(), end.color()));
        }
        return out.stream().filter(r -> !r.text().isEmpty()).toList();
    }

    /** 조각을 내보낼 HTML 로 */
    public static String toHtml(List<Run> runs) {
        StringBuilder sb = new StringBuilder();
        for (Run r : runs) {
            String s = escape(r.text());
            if (r.color() != null) {
                s = "<span style=\"color:" + r.color() + "\">" + s + "</span>";
            }
            if (r.bold()) {
                s = "<strong>" + s + "</strong>";
            }
            sb.append(s);
        }
        return sb.toString();
    }

    /** 허용 목록으로 정리한 HTML({@code runs} → {@code toHtml}) */
    public static String sanitize(String html) {
        return toHtml(runs(html));
    }

    /** 조각의 글자만 */
    public static String plain(List<Run> runs) {
        StringBuilder sb = new StringBuilder();
        runs.forEach(r -> sb.append(r.text()));
        return sb.toString();
    }

    /** 보이는 글자 수 — 로보티콘 토큰은 1자, 나머지는 코드 포인트 */
    public static int length(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        Matcher m = EmoticonGuard.TOKEN.matcher(text);
        int n = 0;
        int last = 0;
        while (m.find()) {
            n += text.codePointCount(last, m.start()) + 1;
            last = m.end();
        }
        return n + text.codePointCount(last, text.length());
    }

    /** 링크(URL · 도메인 모양)가 있는가 — 쪽지 감지({@link DmContactDetector})의 링크 부분만(감지 차례가 링크 먼저라 「LINK」면 링크다) */
    public static boolean hasLink(String text) {
        return "LINK".equals(DmContactDetector.detect(text));
    }

    /** 색 값을 소문자 {@code #rrggbb} 로 — {@code rgb(r, g, b)} 도 받는다. 그 밖은 null(화면 {@code UtilRichFormats.colorToHex} 와 같다) */
    static String colorToHex(String value) {
        if (value == null) {
            return null;
        }
        String v = value.strip().toLowerCase(Locale.ROOT);
        if (HEX_COLOR.matcher(v).matches()) {
            return v;
        }
        Matcher m = RGB_COLOR.matcher(v);
        if (!m.matches()) {
            return null;
        }
        int r = Integer.parseInt(m.group(1));
        int g = Integer.parseInt(m.group(2));
        int b = Integer.parseInt(m.group(3));
        if (r > 255 || g > 255 || b > 255) {
            return null;
        }
        return String.format(Locale.ROOT, "#%02x%02x%02x", r, g, b);
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /** 여는 요소 하나의 서식 — {@code outer*} 는 바깥 서식(블록 뒤 공백에 쓴다) */
    private record Frame(String name, boolean bold, String color, boolean drop, boolean block, boolean outerBold, String outerColor) {
    }

    /** 정화기의 낱말 이벤트를 받아 화면 {@code walk} 처럼 조각을 모은다 */
    private static final class Walker implements HtmlSanitizer.Policy {

        private final Deque<Frame> stack = new ArrayDeque<>();
        private final List<Run> raw = new ArrayList<>();

        @Override
        public void openDocument() {
        }

        @Override
        public void closeDocument() {
            while (!stack.isEmpty()) {
                close(stack.pop());
            }
        }

        @Override
        public void openTag(String elementName, List<String> attrs) {
            String name = elementName.toLowerCase(Locale.ROOT);
            Frame top = stack.peek();
            boolean bold = top != null && top.bold();
            String color = top == null ? null : top.color();
            boolean drop = top != null && top.drop();
            if (drop || DROP_TAGS.contains(name)) {
                if (!VOID.contains(name)) {
                    stack.push(new Frame(name, bold, color, true, false, bold, color));
                }
                return;
            }
            if (name.equals("img")) {
                String id = attr(attrs, "data-emoticon-id");
                if (id != null && EMOTICON_ID.matcher(id).matches()) {
                    raw.add(new Run(":emo-" + id + ":", bold, color));
                }
                return;
            }
            if (name.equals("br")) {
                raw.add(new Run(" ", bold, color));
                return;
            }
            if (VOID.contains(name)) {
                return;
            }
            String style = attr(attrs, "style");
            String weight = declaration(style, "font-weight");
            boolean isBold = bold || name.equals("strong") || name.equals("b") || "bold".equals(weight) || numberAtLeast(weight, 600);
            String rawColor = name.equals("font") ? attr(attrs, "color") : declaration(style, "color");
            String nextColor = color;
            if (rawColor != null && !rawColor.isBlank()) {
                String hex = colorToHex(rawColor);
                nextColor = hex != null && RichText.TEXT_COLORS.contains(hex) ? hex : null;
            }
            boolean block = BLOCK.contains(name);
            if (block) {
                raw.add(new Run(" ", bold, color));
            }
            stack.push(new Frame(name, isBold, nextColor, false, block, bold, color));
        }

        @Override
        public void closeTag(String elementName) {
            String name = elementName.toLowerCase(Locale.ROOT);
            if (stack.stream().noneMatch(f -> f.name().equals(name))) {
                return; // 열린 적 없는 닫는 태그
            }
            while (!stack.isEmpty()) {
                Frame f = stack.pop();
                close(f);
                if (f.name().equals(name)) {
                    return;
                }
            }
        }

        @Override
        public void text(String text) {
            Frame top = stack.peek();
            if (top != null && top.drop()) {
                return;
            }
            raw.add(new Run(text, top != null && top.bold(), top == null ? null : top.color()));
        }

        private void close(Frame f) {
            if (f.block() && !f.drop()) {
                raw.add(new Run(" ", f.outerBold(), f.outerColor()));
            }
        }

        private static String attr(List<String> attrs, String name) {
            for (int i = 0; i + 1 < attrs.size(); i += 2) {
                if (attrs.get(i).equalsIgnoreCase(name)) {
                    return attrs.get(i + 1);
                }
            }
            return null;
        }

        /** {@code style} 속성의 한 선언 값(소문자, {@code !important} 뗌) — 없으면 null */
        private static String declaration(String style, String property) {
            if (style == null) {
                return null;
            }
            String found = null;
            for (String part : style.split(";")) {
                int colon = part.indexOf(':');
                if (colon > 0 && part.substring(0, colon).strip().equalsIgnoreCase(property)) {
                    found = part.substring(colon + 1).replaceFirst("(?i)!\\s*important\\s*$", "").strip().toLowerCase(Locale.ROOT);
                }
            }
            return found;
        }

        private static boolean numberAtLeast(String value, int min) {
            if (value == null || !value.matches("\\d{1,4}")) {
                return false;
            }
            return Integer.parseInt(value) >= min;
        }
    }
}
