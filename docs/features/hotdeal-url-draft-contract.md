# 주소로 핫딜 쓰기 계약

**상태: 화면 확정 2026-12-03(브랜치 `claude/hotdeal-url-draft`, 목업) — 다음은 서버 구현 → 화면 연결.**

## 의도
- 회원·광고주가 적은 초기에 핫딜 게시판을 우리 글로 채운다. 운영자가 쇼핑몰 주소나 **쿠팡 파트너스 링크**를 붙이면 그림·제목·가격을 읽고 AI 가 소개 초안을 써서 검수 목록에 넣고, 운영자가 고쳐 **운영자 회원 계정 「아이로빗핫딜」** 이름으로 기존 핫딜 게시판(`boards.kind = DEAL`)에 게시한다.
- 다른 커뮤니티 크롤링·「커뮤니티 핫딜 모아보기」는 하지 않는다(사용자 결정 2026-12-03 — 손님 유출·수익 없음·애드센스 저품질 위험·차별점 없음).
- 쿠팡은 파트너스 **일반 승인**만 — 골드박스·딥링크 API 는 최종 승인(누적 판매 약 15만 원) 뒤. 승인되면 API 수집이 **같은 초안 목록**에 초안을 넣는다(이번 범위 밖).

## 화면 경로
- admin `/hotdeals/url-drafts` 주소로 핫딜 쓰기 — 메뉴 키 `hotdealUrlDrafts`(핫딜 폴더, `hotdeals` 다음, `pi pi-sparkles`, `hotdeal.read`). 서버 `AdminScreenRegistry` 에 같은 키를 더한다.
- admin `/hotdeals/settings` 맨 아래 「주소로 핫딜 쓰기」 묶음(글쓴이·하루 상한, 구획 안 저장 줄로 따로 저장).
- user-web 핫딜 글쓰기 딜가·정상가 칸 아래 안내 한 줄(화면만, 서버 변화 없음). 회원 글은 검수 없음 — 지금 장치 그대로.
- API 모양·주소의 정본 후보: `apps/admin-web/app/composables/hotdeal/api/useHotdealUrlDraftApi.ts`(주석)·`.types.ts`.

## 상태
`GENERATING`(만드는 중) → `PENDING`(검수 대기) 또는 `FAILED`(실패) · `PENDING` → `PUBLISHED`(게시됨) · `FAILED` → [다시 시도] `GENERATING`. 탭: 검수 대기(만드는 중 포함)·게시됨·실패.
- **여러 개 고르기·한꺼번에 삭제**(2026-12-03 사용자 「삭제 버튼이 있으면 당연히 다중 선택」 — 관리자 글 관리 `/posts` 일괄 줄과 같은 방식): 목록 줄마다 체크칸(검수 대기·실패만 고를 수 있음, 머리에 전체 고르기·일부 고름 표시), 고르면 아래에 일괄 줄 「N개 선택 · [선택 삭제] · [선택 해제]」 → 확인 창 → `POST /api/admin/hotdeal-url-drafts/bulk` `{ action: "DELETE", ids[1~50] }` → `200 { done: [id…], failed: [{ id, code, message }] }`(줄마다 따로 — 만드는 중·게시됨·없음은 `failed`, 같은 ID 는 한 번만, 요청 차례). 감사는 지운 줄마다 `HOTDEAL_DRAFT_DELETE`. 결과: 모두 지웠으면 토스트, 못 지운 게 있으면 「N개 지움, M개 못 지움(까닭)」 안내 후 목록 다시 받기. 탭을 바꾸면 선택을 비운다.
- **삭제**(2026-12-03 사용자 「추가했다가 아닌 거 같으면 지울 수 있어야지」 — 「버리기」(버림 상태)를 대신함): 검수 대기·실패 초안은 목록 줄과 서랍에서 [삭제](확인 창) → 줄을 지운다(`DELETE /api/admin/hotdeal-url-drafts/{id}`, `hotdeal.manage`, 감사 `HOTDEAL_DRAFT_DELETE`). 만드는 중(`409 HOTDEAL_DRAFT_STATE_CHANGED`)·게시됨(기록으로 남김)은 못 지운다. 그림 사본은 기존 OG 고아 정리가 치운다. 마이그레이션 없음 — 운영·로컬에 `DISCARDED` 줄이 없었다(2026-12-03 확인, enum·CHECK 의 `DISCARDED` 는 「더 쓰지 않음」으로 남김). V297 은 `write-templates` 세션 몫. 응답은 204, 없으면 `404 HOTDEAL_DRAFT_NOT_FOUND`. 목록 `counts` 에 `DISCARDED` 없음.

## 필드·검증
- 만들기: `urls` 1~10줄, http(s)만, 같은 주소는 한 번만 · `boardId` = 핫딜 게시판.
- 만드는 일(비동기, admin 서버): 리디렉션을 따라가 **지금 핫딜 링크 규칙 그대로** 판정(단축 주소·차단 몰 → `FAILED` `SHORTENER_BLOCKED`/`BLOCKED_DOMAIN`, 제휴 판정 그대로) → 기존 안전한 페이지 읽기(`SafeDealPageFetcher`·OG 사본 저장)로 그림·제목, 가격은 메타(`product:price:amount`·`og:price:amount`)·JSON-LD `offers.price` 에서 읽고 못 읽으면 비움(실패 아님) → 몰 이름 → AI 소개. 페이지 자체를 못 읽으면 `FETCH_FAILED`, 상품 페이지가 아니면 `NOT_PRODUCT`.
- 딜 칸: 회원 핫딜(`DealWriter`/`DealInput`)과 **같은 칸·같은 검사**(딜가 = 쿠폰 적용 뒤 실제 결제가, 배송비 제외 · 정상가 · 배송비 · 마감 · 재고 · 가격 기준 + 메모 · 쿠폰 · 그림) + 제목 · 말머리 · 소개(본문).
- 게시: 딜가 필수 · 게시 전 확인 셋 필수 `checks{lowestPrice, finalPrice, endsAt}` — 화면 문구는 ① 평소 팔리던 값보다 싸요(정가 대비 아님) ② 딜가는 쿠폰 적용 뒤 실제 결제가 ③ 마감 확인.
- 고친 칸은 서랍을 닫거나 다른 줄로 옮길 때 저장(`PUT`, 검수 대기만).
- 설정: `authorMemberId`(살아 있는 운영자 회원 계정 중 — 운영자↔회원 1:1, 새 계정은 회원 관리 › 운영자 계정 만들기), `dailyLimit` 1~200 기본 50.

### AI 없이 초안 만들기가 기본, AI 초안은 보조(2026-12-03 — 사용자 「AI 말고 아닌 방법으로 작성하기를 만들기로 했잖아, AI 초안은 서브 버튼」)
- 주소 칸 아래 단추 둘: **[초안 만들기 (N건)]**(기본·주 단추 — AI 를 부르지 않는다) · **[AI 초안 만들기]**(보조 단추 — 지금처럼 AI 소개까지).
- AI 없이: 링크 판정·페이지/코드에서 그림·제목·가격·몰 이름은 지금과 같이 채우고 **소개(본문)는 비운다**. 운영자가 직접 쓰거나, 서랍의 [AI 소개 쓰기]([AI 다시 쓰기] 단추 — 소개가 비어 있으면 이 이름)로 그때 AI 를 부른다. 소개 「AI 초안」 꼬리표는 AI 가 쓴 소개에만.
- 요청: 만들기 본문에 `ai: boolean`(없으면 false). 초안 줄에 `use_ai boolean NOT NULL DEFAULT true`(shared **V299** — 이미 있던 줄은 AI 로 만든 것), 다시 시도도 그 줄의 값을 따른다. 응답 초안에 `useAi`.

### 페이지 소스로 만들기(2026-12-03 — 사용자 「원본 소스 읽어서 넣으면 가능?」 → 「ㅇㅇ, 페이지 소스 받는 메뉴가 없다」)
- 입력 묶음에 탭 둘: **[주소·코드]**(지금 칸) · **[페이지 소스]**. 페이지 소스 탭 = 운영자가 PC 브라우저에서 상품 페이지 소스(`Ctrl+U` → 전체 복사)를 붙이는 큰 칸 + **「제휴 링크(선택)」** 한 줄 + 게시판 고르기 + 같은 두 단추([초안 만들기] · [AI 초안 만들기]). 한 번에 한 상품. 도움말은 몰을 가리지 않는다(어느 쇼핑몰이든 소스를 붙이면 JSON-LD·og 에서 찾음, 못 찾은 칸은 직접, 소스는 서버로 안 보냄).
- **세션 정리 결정(2026-12-03, 사용자 「페이지 소스가 쿠팡만 하는 게 아니잖아」)**: 페이지 소스 탭은 모든 몰용이다. 쿠팡에 맞춘 것은 와우 회원가 안내 하나뿐이고, 제휴 링크 칸·문구는 「제휴 링크(쿠팡 파트너스·알리 어필리에이트 등)」로 쓴다. `FETCH_FAILED` 실패 줄은 어느 몰이든 [페이지 소스] 탭 안내(쿠팡이면 블로그형 HTML 코드도). 확인한 몰: 11번가·오늘의집·컬리 상품 페이지가 JSON-LD Product(이름·그림·딜가·재고, 오늘의집은 정상가도)를 싣는다 — 컬리 정상가는 표준 칸에 없어 비게 됨.
- **네이버 스마트스토어·브랜드스토어**(2026-12-03 사용자 소스로 확인): JSON-LD·가격 메타·og:url·canonical 이 없다 → `window.__PRELOADED_STATE__` 의 `simpleProductForDetailPage` 를 읽는다(이름 `dispName` · 그림 `representativeImageUrl` · 딜가 `benefitsView.dispDiscountedSalePrice`(즉시 할인 뒤·쿠폰 전) · 정상가 `dispSalePrice`(딜가보다 클 때) · 재고 `productStatusType`/`stockQuantity` · 주소 `serverLocationPath` 경로(광고·추적 쿼리 뗌) + body `brandstore` 면 brand.naver.com, 아니면 smartstore.naver.com). 서버는 스마트스토어 주소를 따라가면 `nid.naver.com` 로그인으로 돌려보내져서, 체인 끝의 로그인 호스트(`nid.`·`login.`·`accounts.`·`signin.`·`auth.`)는 판정·몰 이름에서 뺀다(주소 탭으로 넣으면 로그인 화면을 읽은 것이라 `FETCH_FAILED` → [페이지 소스] 탭 안내). 몰 이름은 링크 규칙에 smartstore.naver.com 이 없으면 호스트 그대로.
- **화면 안에서만 푼다**(소스에 운영자 계정 정보가 섞여 있으므로 원본을 서버로 보내지도 저장하지도 않는다): `DOMParser` 로 JSON-LD(`@type: Product` — `@graph`·배열 안도) → 이름 `name`, 그림 `image`(첫 번째, `//` 이면 https), 딜가 `offers.price`(KRW 이거나 통화 없을 때), 정상가 `offers.priceSpecification` 중 `priceType` 이 StrikethroughPrice 인 `price`, 재고 `offers.availability`(InStock → 재고 있음, OutOfStock → 품절), 주소 `offers.url` 또는 `link[rel=canonical]`; JSON-LD 가 없으면 og(`og:title`·`og:image`·`og:url`)·딜가 `product:sale_price:amount` → `product:price:amount` → `og:price:amount`·정상가 `product:original_price:amount`. 이름 끝의 「 - 분류 | 쿠팡」 같은 사이트 꼬리는 JSON-LD `name` 을 먼저 써서 피한다.
- 보내기: 기존 만들기 요청의 `snippets` 한 건으로 — `url` = 파트너스 링크가 있으면 그것, 없으면 소스의 상품 주소 · `title` · `imageUrl` · 새 칸 **`dealPrice`·`normalPrice`(정수 원, nullable)·`stockState`(nullable)**. 서버는 코드 줄과 같은 길(리디렉션 체인 판정만, 페이지 안 읽음, 그림 복사)로 처리하고 가격·재고를 딜 칸에 채운다(가격을 채우면 가격 기준은 비워 두고 운영자가 고름).
- 쿠팡 소스의 JSON-LD 가격은 **와우 회원가**일 수 있다 → 몰이 쿠팡이고 소스에서 가격을 채웠으면 서랍에 「쿠팡 소스의 가격은 와우 회원가일 수 있어요 — 가격 기준을 확인해 주세요」 안내. 제휴 링크 칸 도움말에 「비우면 상품 주소로 올라가 수수료가 없어요」(몰 무관 — 쿠팡일 때만 띄우던 amber 안내는 없앰).
- 서버 구현: 음수 가격 400 `snippets[i].dealPrice|normalPrice`(`hotdeal.price.invalid`), 상한(`priceMaxWon`) 초과는 그 칸만 버림(게시 때 다시 검사), 재고는 집합 밖이면 무시, `snippet` jsonb 에 담음(마이그레이션 없음), AI 초안이면 딜가·정상가도 AI 에 넘김.
- 소스에서 아무것도 못 찾으면 화면에서 「상품 정보를 찾지 못했어요 — 상품 페이지의 소스를 통째로 붙였는지 확인해 주세요」로 막는다(요청 안 보냄).

### 쿠팡 파트너스 HTML 코드 붙여넣기(2026-12-03 추가)
- 까닭: 쿠팡 상품 페이지가 서버 요청에 **403(봇 차단)** — 파트너스 링크도 같다. 우회(브라우저 위장 등)는 하지 않는다. 파트너스 API 키는 아직 없음.
- 운영자가 파트너스 링크 만들기의 **이미지+텍스트 HTML 코드**(`<a href="https://link.coupang.com/a/…"><img src="https://…coupangcdn.com/…" alt="상품 이름"></a>` 꼴)를 주소 칸에 붙인다. 화면이 HTML 을 풀어(`<a href>` + 안의 `<img src·alt>`) 줄마다 `{url, title, imageUrl}` 로 보낸다. 같은 칸에 일반 주소 줄을 섞어도 된다.
- 요청: 만들기 본문에 `snippets: [{url, title|null, imageUrl|null}]` 를 더한다(`urls` 는 그대로). `urls` + `snippets` 합쳐 1~10건, 같은 주소는 한 번만. 칸 오류 `snippets[i].url`·`snippets[i].title`·`snippets[i].imageUrl`. `title` 앞뒤 공백 정리·제목 최대 길이로 자름, `imageUrl` 은 https 만.
- 만드는 일(코드 줄): 링크는 **리디렉션 체인 판정만**(지금 링크 규칙 그대로 — 차단이면 실패) 하고 **최종 상품 페이지를 못 읽어도 실패가 아니다**(페이지는 읽지 않아도 됨). 제목 = 코드의 이름, 그림 = `imageUrl` 을 기존 안전한 가져오기·OG 사본 규칙으로 우리 서버에 복사(실패하면 그림 비움, 초안은 그대로), 몰 이름 = 링크 규칙의 쇼핑몰 이름, **가격은 비움**(운영자 입력), 그다음 AI 소개(제목으로). 결과는 `PENDING`.
- 구현(2026-12-03): 코드 줄 원본 값은 shared **V296** `hotdeal_url_drafts.snippet jsonb`(일반 주소 줄 NULL, 응답에 안 실음). 제목은 오류 없이 정리·100자로 자르고(`snippets[i].title` 오류 없음), 몰 이름은 쇼핑몰 이름 없으면 호스트, 같은 주소가 `urls`·`snippets` 양쪽이면 코드 줄이 남는다. 처음 링크에 연결하지 못해도 처음 호스트 판정만으로 `PENDING`(게시 때 체인 재판정). 제목이 없는 코드 줄은 AI 를 부르지 않는다. `snippets[i]` 의 i 는 보낸 배열 차례(`urls[i]` 는 빈 줄·겹친 줄을 뺀 차례).
- 일반 주소로 넣은 쿠팡이 `FETCH_FAILED` 면 화면이 실패 안내에 「쿠팡은 페이지 읽기를 막아요 — 파트너스에서 HTML 코드를 복사해 붙여 주세요」를 덧붙인다(화면만).

### 서랍에서 링크 바꾸기(2026-12-03 — 사용자 「드로어 창에서도 제휴 링크 수정할 수 있도록, 처음에 깜빡해서 못 넣을 수 있잖아」)
- 검수 대기 초안 서랍 요약의 주소 옆 [링크 바꾸기] → 칸에 새 링크(제휴 링크 등) → `PUT /api/admin/hotdeal-url-drafts/{id}/link` `{ url }`.
- 서버는 만들 때와 같은 링크 판정(리디렉션만 따라감 · 로그인 화면 꼬리 뗌 · 차단 몰/단축 주소면 `fields.url`)으로 호스트·체인·제휴를 바꾼다. 페이지·그림은 다시 읽지 않고 **딜 칸(몰 이름 포함)은 그대로** — 게시는 바뀐 주소·체인으로 다시 판정한다.

### 게시한 글 고치기(2026-12-04 — 사용자 「핫딜 게시되더라도 수정할 수 있게」 → 「그렇게 만들어」)
- **대상**: 이 화면으로 게시한 초안(게시됨)의 글만. 회원이 쓴 핫딜 글은 여기서 고치지 않는다. 권한 `hotdeal.manage`.
- 게시됨 서랍: 딜 칸(그림·쇼핑몰·가격·배송비·마감·재고·가격 기준·쿠폰)과 [링크 바꾸기]가 열리고 **제목·말머리·소개는 막는다**. 바닥 [수정 저장](바뀐 칸이 있을 때만). 게시 전 확인 셋은 보지 않는다. 저장하지 않고 닫으면 고친 칸은 버린다. 게시됨에서 [링크 바꾸기]는 고친 딜 칸과 함께 바로 글에 저장한다.
- `PUT /api/admin/hotdeal-url-drafts/{id}/post` `{ deal, url? }` → 맞춘 초안. 칸 모양은 고치기와 같은 검사(`fields."deal.*"`), 그다음 **회원 글 고치기와 같은 `DealFieldRules.check`**(지금 딜 기준 — 링크를 그대로 두면 지금 규칙이 차단이어도 저장, 바꾸면 다시 판정해 차단·단축 주소는 `fields."deal.productUrl"`).
- 저장은 회원 고치기와 같은 shared `DealEditApplier`(수정 이력 — `actor_kind` CHECK 때문에 글쓴이 자리 `AUTHOR` · 글쓴이 ID, 종료 보상, 판매처 바뀜 알림, 이미지) + 초안의 딜 칸·주소·호스트·제휴도 맞춘다. 운영자는 감사 `HOTDEAL_DRAFT_POST_EDIT`(대상 HOTDEAL_URL_DRAFT · 초안 ID, `postId`·바뀐 칸 `fields`)로 남는다. 마이그레이션 없음.
- 오류: 게시됨이 아니거나 글이 없거나 지워짐 `409 HOTDEAL_DRAFT_STATE_CHANGED` · 종료된 딜 `409 DEAL_ENDED`(기간 종료는 고칠 수 있다).

### 가젯 제휴 배지 — 제휴 도메인(몰·제휴 프로그램)별 「수수료 받는 중」(2026-12-03 — 사용자 「링크별로 해야지, 쿠팡 말고도 여러 이커머스 파트너스가 있고 어떤 건 받을 수 있고 어떤 건 심사 중」)
- ~~사이트 전체 스위치 하나~~(같은 날 버림). **링크 규칙(`/hotdeals/domains`)의 제휴(AFFILIATE) 도메인마다** 스위치 **「수수료 받는 중(최종 승인됨)」**(처음 값 끔). 설명: 「이 제휴 프로그램이 최종 승인돼 수수료를 실제로 받을 수 있으면 켜세요. 켜면 홈 등 가젯에서도 ‘제휴·수수료’로, 끄면 ‘제휴’로 보여요. 게시판 목록과 글 보기의 제휴 고지는 늘 그대로예요.」
- 서버: `deal_domains.commission_active boolean NOT NULL DEFAULT false`(shared **V298** — 합치기 전 번호 확인). 관리자 링크 규칙 조회·추가·수정에 `commissionActive`(AFFILIATE 규칙에서만 뜻이 있음 — 다른 규칙이면 false 로 저장). 감사는 기존 링크 규칙 수정 그대로. 링크 규칙 캐시 무효화도 기존 저장과 같게.
- **회원 글과 구분**(사용자 「제휴 링크는 사용자가 올리는 것도 있는데 구분하는 거지?」): 이 스위치는 **아이로빗 쪽(운영자 회원 계정 — 살아 있는 연결) 글에만** 적용한다. 회원이 올린 개인 제휴 링크 글은 그 회원의 승인 상태를 사이트가 알 수 없으므로 **늘 「제휴·수수료」**(지금 그대로). 링크 규칙 스위치 설명에 「아이로빗 운영 계정이 올린 글에만 적용돼요. 회원이 올린 제휴 링크 글은 늘 ‘제휴·수수료’예요.」를 더한다.
- 공개: 딜 보기 값(`PostDealView`)에 `affiliateCommission: boolean`(가젯에서 「수수료」까지 보일지) — 작성자 개인 제휴(`affiliateKind = MEMBER`)일 때, **작성자가 운영자 회원 계정이 아니면 늘 참**, 운영자 회원 계정이면 그 딜 링크의 호스트(처음·최종 호스트 체인)에 걸린 **제휴 규칙 중 하나라도 `commissionActive`** 면 참. 규칙 스위치를 바꾸면 기존 글에도 바로 반영(읽을 때 계산 — 글에 저장하지 않음). 홈 `HOT_DEALS` 가젯 캐시도 링크 규칙 저장 때 비운다.
- user-web: 가젯 줄(`HotdealRowItem` compact)의 제휴 배지는 그 딜의 `affiliateCommission` 이 참이면 「제휴·수수료」, 아니면 「제휴」. 게시판 목록·글 보기는 늘 「제휴·수수료」·고지 그대로.

## 권한·정책
- 조회 `hotdeal.read`, 만들기·고치기·게시·삭제·다시 시도·AI 다시 쓰기·그림 올리기·설정 저장 `hotdeal.manage`.
- 게시 글의 작성자 = 설정한 운영자 회원 계정(작성자 줄에 「운영자」 뱃지 — 기존). 회원 **하루 핫딜 5건·같은 몰 10분 간격은 빼고** 이 화면의 하루 상한(한국 시각 하루, 게시 건수)을 본다. **글 포인트는 주지 않는다**(사용자 2026-12-03 — 즉시 승급 판정은 그대로, 운영자 계정은 등급 대신 「운영자」 뱃지). 그 밖의 글쓰기 규칙(금지어·게시판 쓰기 규칙 등)과 링크 규칙·제휴 판정은 회원 핫딜과 같다.
- 제휴 고지는 기존 딜 카드 첫 줄 + 「제휴·수수료」 배지(작성자 개인 제휴 = 운영자 계정)로 충분 — 본문에 따로 붙이지 않는다. `link.coupang.com` 이 링크 규칙에서 **제휴**로 잡히는지 확인하고 없으면 시드에 더한다(계약 hotdeal-contract 에는 `coupa.ng` 만 있음).
- AI: AI 회원에 넣어 둔 제공사 키·모델을 같이 쓴다. 소개 2~3문장, 「역대 최저가」·「최저가」 같은 단정은 쓰지 않는다(확인된 것만 운영자가 직접). AI 가 실패해도 초안은 `PENDING`(소개 빈칸 + 안내).
- 그림은 기존 OG 사본 규칙(우리 서버 사본, 외부 직접 링크 금지).
- 감사: `HOTDEAL_DRAFT_PUBLISH`·`HOTDEAL_DRAFT_POST_EDIT`(게시한 글 고치기)·`HOTDEAL_DRAFT_DELETE`(지운 줄의 `status`·`productHost`·`boardId`)·`HOTDEAL_DRAFT_SETTINGS_UPDATE`. `HOTDEAL_DRAFT_DISCARD` 는 지난 기록 표시용 라벨만 남김. 게시 때 체크 셋과 게시한 운영자를 초안에 남긴다(회원에게 안 보임).

## 화면 확정 때 정한 기본값
- 고친 칸 자동 저장(따로 저장 단추 없음) · 설정 묶음은 기존 핫딜 설정과 따로 저장 · 게시 성공은 토스트 + 서랍 안 「글 보기」 링크(관리자 토스트에 단추 안 더함) · 폴센트 링크는 첫 화면(검색 주소 형식 모름), 다나와는 제목 검색.

## 미확정
- 쿠팡 등 큰 몰 페이지 읽기 실패율(봇 차단) — 실패가 많으면 가격·제목을 운영자가 넣는 비중이 커진다.
- 오래된 초안(실패·게시됨) 정리 주기.

## 서버 구현 결과(2026-12-03, 화면 연결 전)
- 마이그레이션: shared `V295__hotdeal_url_drafts.sql`(표 `hotdeal_url_drafts` + `deal_settings.url_draft_author_member_id`·`url_draft_daily_limit` 1~200 기본 50, 글쓴이 처음 값 없음) · admin `V14__admin_menu_hotdeal_url_drafts.sql`(저장된 메뉴 구성에 `hotdeals` 다음으로). `link.coupang.com` 은 V122 시드에 이미 AFFILIATE.
- API 는 목업 후보 그대로(`/api/admin/hotdeal-url-drafts…`). 다른 점: 만들기는 201 · `author` 는 설정이 비었으면 null · `published.publicUrl` 은 사이트 공개 주소가 없으면 null · 목록은 최근 200건(건수는 전체) · 칸 오류 경로는 고치기·게시 모두 `deal.*`(제목 `deal.title`, 소개 `deal.body`, 말머리 `deal.prefixId`, 링크 판정 `deal.productUrl`), 게시판 `boardId`, 만들기 `urls`·`urls[i]`, 그림 `file`.
- 오류 코드: `HOTDEAL_DRAFT_NOT_FOUND` 404 · `HOTDEAL_DRAFT_STATE_CHANGED` 409 · `HOTDEAL_DRAFT_DAILY_LIMIT` 429 · `HOTDEAL_DRAFT_AUTHOR_UNAVAILABLE` 409(글쓴이 없음·힘 멈춤) · `HOTDEAL_DRAFT_AI_UNAVAILABLE` 503(AI 다시 쓰기). 게시는 공개 글쓰기 판정의 오류(쓰기 막힘·금칙어·같은 글 반복 등)도 그대로 낸다.
- 만드는 일: 받은 관리자 서버가 커밋 뒤 자기 풀(2)에서 바로 시작 + 배치를 켠 관리자 서버가 15초마다(어드바이저리 잠금 `hotdeal-url-draft`) 안 집혔거나 3분 넘게 끝나지 않은 줄을 집는다. 줄마다 조건부 UPDATE 로 한 곳만 집고, 3번 넘게 집히면 `FETCH_FAILED`.
- 판정 기준: 처음 호스트 또는 체인에 차단 → `SHORTENER_BLOCKED`/`BLOCKED_DOMAIN` · 연결 실패·4xx·5xx → `FETCH_FAILED` · HTML 아님 또는 제목·그림·상품 표시가 하나도 없음 → `NOT_PRODUCT` · 가격 못 읽음은 실패 아님(딜가 null). 가격을 읽으면 가격 기준 `LISTED` 로 채운다.
- 검수 대기 초안의 OG 사본은 OG 사본 정리 배치가 지우지 않는다(7일 넘게 기다려도).
