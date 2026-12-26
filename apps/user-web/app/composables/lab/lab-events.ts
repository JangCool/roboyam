import type { LabEvent } from '~/composables/lab/api/useLabApi.types';

/*
 * 대회·일정 — 운영자가 공식 공고를 보고 고른 실제 일정(사용자 2026-12-12). 서버 API 생기기 전까지 코드에 둔 정적 목록 — 2026-12-12 확인, 2026-12-26 최신화(지난 일정 빼고 1~6월 공고 추가, 날짜는 주최 측 공식 페이지에서 확인 — ROSCon Korea 만 공식 사이트가 자동 접속을 막아 주최 재단 OSRA 일정의 검색 결과로 확인).
 * `/lab/schedule` 와 가젯 `LAB_SCHEDULE`(앞 5개)이 같은 목록을 쓴다. 지난 일정 거르기·차례(마감 이른 순)는 `UtilLab.upcoming` 이 한다 — 여기 차례는 상관없다.
 * 날짜는 한국 시간 그날 끝(`T23:59:59+09:00`) — 마감이면 마감 날, 행사(`eventDay`)면 첫날. 실제 마감 시각이 17·18시인 공고가 있어 「방식」에 적는다. 제목·대상·방식은 공고 글자라 번역하지 않는다(`i18n.md` 5절).
 * 서버가 붙으면 이 파일을 지우고 `useLabApi`(후보 `GET /api/lab/events`) 한 겹으로 바꾼다.
 */

export const LAB_EVENTS: readonly LabEvent[] = [
    // ── 대회 ─
    { id: 'lab-2027-robocup-korea-open', kind: 'CONTEST', title: '제15회 2027 한국로보컵오픈', deadline: '2027-01-29T23:59:59+09:00', eventDay: true, target: '초·중·고·대학·일반', method: '평창 알펜시아 · 1.29~31', url: 'http://www.robocupkorea.org/notices/3e1b8588-54e0-803d-aa21-ec06b3c2005b' },
    { id: 'lab-2027-icra-rgmc', kind: 'CONTEST', title: 'ICRA 2027 로봇 집기·조작 대회 (RGMC)', deadline: '2027-02-11T23:59:59+09:00', eventDay: false, target: '연구실·대학 팀', method: '코엑스 · 대회 5.25~27', url: 'https://sites.google.com/view/rgmcomp' },
    { id: 'lab-2027-icra-roboracer', kind: 'CONTEST', title: 'ICRA 2027 RoboRacer 자율주행 레이싱 대회', deadline: '2027-04-18T23:59:59+09:00', eventDay: false, target: '대학·연구 팀', method: '코엑스 · 대회 5.25~28', url: 'https://icra2027-race.roboracer.ai/timeline' },
    { id: 'lab-2027-robofest-world', kind: 'CONTEST', title: '제28회 Robofest 월드 챔피언십 (미국 밖 첫 개최)', deadline: '2027-05-28T23:59:59+09:00', eventDay: true, target: '초·중·고·대학생', method: '광운대 서울 · 5.28~31', url: 'https://www.robofest.net/index.php/world-championship-26' },
    // ── 해커톤 ─
    { id: 'lab-2027-ask', kind: 'HACKATHON', title: 'AI 연구동료 경진대회 ASK 2027 (과기정통부)', deadline: '2027-01-07T23:59:59+09:00', eventDay: false, target: '연구자·이공계 학생 (최대 6인)', method: '온라인 · 마감 18시', url: 'https://www.msit.go.kr/bbs/view.do?sCode=user&mId=311&mPid=121&bbsSeqNo=100&nttSeqNo=3186922' },
    { id: 'lab-2027-deepx-npu-physical-ai', kind: 'HACKATHON', title: 'DEEPX NPU 피지컬 AI 챌린지 2027', deadline: '2027-01-08T23:59:59+09:00', eventDay: false, target: '대학(원)생 5인 이하 팀', method: '온라인 접수 · 마감 18시', url: 'https://challenge.deepx.ai/2027/' },
    // ── 지원사업 ─
    { id: 'lab-2027-smart-factory', kind: 'SUPPORT', title: '2027 스마트공장 구축지원 (피지컬AI 분야 신설)', deadline: '2027-01-06T23:59:59+09:00', eventDay: false, target: '중소·중견 제조기업', method: '중기부 · 마감 17시', url: 'https://www.korea.kr/briefing/pressReleaseView.do?newsId=156790407' },
    { id: 'lab-2027-robot-mfg-innovation', kind: 'SUPPORT', title: '2027 로봇활용 제조혁신 지원사업', deadline: '2027-01-21T23:59:59+09:00', eventDay: false, target: '중소·중견 제조기업+로봇 SI', method: '중기부·KIRIA · 마감 17시', url: 'https://www.mss.go.kr/site/smba/ex/bbs/View.do?cbIdx=310&bcIdx=1073236&parentSeq=1073236' },
    { id: 'lab-2026-kiria-startup-cert', kind: 'SUPPORT', title: '창업도시 프로젝트 창업기업 시험인증 분석 지원 (KIRIA)', deadline: '2027-02-26T23:59:59+09:00', eventDay: false, target: '창업기업', method: '한국로봇산업진흥원', url: 'https://www.kiria.org/portal/info/portalInfoBusinessList.do' },
    // ── 행사·세미나(행사 첫날) ─
    { id: 'lab-2027-roscon-korea', kind: 'EVENT', title: 'ROSCon Korea 2027 (로봇 운영체제 ROS 개발자 행사)', deadline: '2027-02-17T23:59:59+09:00', eventDay: true, target: '로봇·ROS 개발자 (등록 필요)', method: '대구 DGIST · 2.17~19', url: 'https://roscon.ros.org/kr/2027/' },
    { id: 'lab-2027-aw', kind: 'EVENT', title: '스마트공장·자동화산업전 AW 2027', deadline: '2027-03-03T23:59:59+09:00', eventDay: true, target: '누구나 (사전등록 무료)', method: '코엑스 · 3.3~5', url: 'https://www.automationworld.co.kr/' },
    { id: 'lab-2027-ai-expo-korea', kind: 'EVENT', title: 'AI EXPO KOREA 2027', deadline: '2027-04-14T23:59:59+09:00', eventDay: true, target: '누구나', method: '코엑스 · 4.14~16', url: 'https://aiexpo.co.kr/en/ai-expo-english/' },
    { id: 'lab-2027-wis', kind: 'EVENT', title: '월드IT쇼 WIS 2027', deadline: '2027-04-21T23:59:59+09:00', eventDay: true, target: '누구나', method: '코엑스 · 4.21~23', url: 'https://www.worlditshow.co.kr' },
    { id: 'lab-2027-icra', kind: 'EVENT', title: 'ICRA 2027 (IEEE 로봇·자동화 학회)', deadline: '2027-05-24T23:59:59+09:00', eventDay: true, target: '연구자·학생', method: '코엑스 · 5.24~28', url: 'https://2027.ieee-icra.org/' },
    { id: 'lab-2027-smarttech-korea', kind: 'EVENT', title: '스마트테크코리아 2027 (로보테크쇼·AI&빅데이터쇼)', deadline: '2027-06-02T23:59:59+09:00', eventDay: true, target: '누구나', method: '코엑스 · 6.2~4', url: 'https://smarttechkorea.com/main' },
    { id: 'lab-2027-ai-summit-seoul', kind: 'EVENT', title: 'AI Summit Seoul & Expo 2027', deadline: '2027-08-11T23:59:59+09:00', eventDay: true, target: '누구나', method: '코엑스 · 8.11~13', url: 'https://www.aisummit.co.kr/' },
];
