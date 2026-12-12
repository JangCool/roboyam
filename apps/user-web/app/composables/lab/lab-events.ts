import type { LabEvent } from '~/composables/lab/api/useLabApi.types';

/*
 * 대회·일정 — 운영자가 공식 공고를 보고 고른 실제 일정(사용자 2026-12-12). 서버 API 생기기 전까지 코드에 둔 정적 목록 — 2026-12-12 확인.
 * `/lab/schedule` 와 가젯 `LAB_SCHEDULE`(앞 5개)이 같은 목록을 쓴다. 지난 일정 거르기·차례(마감 이른 순)는 `UtilLab.upcoming` 이 한다 — 여기 차례는 상관없다.
 * 날짜는 한국 시간 그날 끝(`T23:59:59+09:00`) — 마감이면 마감 날, 행사(`eventDay`)면 첫날. 제목·대상·방식은 공고 글자라 번역하지 않는다(`i18n.md` 5절).
 * 서버가 붙으면 이 파일을 지우고 `useLabApi`(후보 `GET /api/lab/events`) 한 겹으로 바꾼다.
 */

/** 공모전 모음(해커톤 묶음 공고) */
const HACKATHON_DIGEST_URL = 'https://github.com/ysl-bots/Contest-Subscribe-IT/issues/8';

export const LAB_EVENTS: readonly LabEvent[] = [
    // ── 대회 ─
    { id: 'lab-2027-zero-robotics', kind: 'CONTEST', title: 'Zero Robotics 2027 고등학생 토너먼트 (MIT)', deadline: '2026-12-16T23:59:59+09:00', eventDay: false, target: '고등학생 3명 이상 팀', method: '온라인 · 프로그래밍', url: 'https://zerorobotics.mit.edu/announcements/87/' },
    { id: 'lab-2027-world-robot-league', kind: 'CONTEST', title: 'World Robot League 2027 · RoboRAVE Korea Open', deadline: '2026-12-21T23:59:59+09:00', eventDay: false, target: '초·중·고·일반', method: '대회 2.19~21 고양', url: 'https://worldrobotleague.net/' },
    // ── 해커톤 ─
    { id: 'lab-2026-smart-city-ai', kind: 'HACKATHON', title: '국가시범도시 AI 아이디어·기술 공모전', deadline: '2026-12-14T23:59:59+09:00', eventDay: false, target: '누구나', method: '국토교통부', url: HACKATHON_DIGEST_URL },
    { id: 'lab-2026-flip48', kind: 'HACKATHON', title: 'FLIP 48 충주 48시간 해커톤', deadline: '2026-12-14T23:59:59+09:00', eventDay: false, target: '일반·대학생', method: '충주 · 오프라인', url: HACKATHON_DIGEST_URL },
    { id: 'lab-2026-genai-redteam', kind: 'HACKATHON', title: '생성형 AI 레드팀 챌린지', deadline: '2026-12-19T23:59:59+09:00', eventDay: false, target: '누구나', method: '인공지능 안전주간', url: HACKATHON_DIGEST_URL },
    { id: 'lab-2026-snu-bageljam', kind: 'HACKATHON', title: '서울대 BAGELJAM 캠퍼스 AI 게임잼', deadline: '2026-12-20T23:59:59+09:00', eventDay: false, target: '대학생', method: '게임잼', url: HACKATHON_DIGEST_URL },
    { id: 'lab-2026-langchain-agent', kind: 'HACKATHON', title: 'LangChain Personal Agent Hackathon', deadline: '2026-12-21T23:59:59+09:00', eventDay: false, target: '누구나', method: 'AI 에이전트', url: HACKATHON_DIGEST_URL },
    // ── 행사·세미나(행사 첫날) ─
    { id: 'lab-2027-ai-expo-korea', kind: 'EVENT', title: 'AI EXPO KOREA 2027', deadline: '2027-04-14T23:59:59+09:00', eventDay: true, target: '누구나', method: '코엑스 · 4.14~16', url: 'https://aiexpo.co.kr/en/ai-expo-english/' },
    { id: 'lab-2027-icra', kind: 'EVENT', title: 'ICRA 2027 (IEEE 로봇·자동화 학회)', deadline: '2027-05-24T23:59:59+09:00', eventDay: true, target: '연구자·학생', method: '코엑스 · 5.24~28', url: 'https://2027.ieee-icra.org/' },
    { id: 'lab-2027-ai-summit-seoul', kind: 'EVENT', title: 'AI Summit Seoul & Expo 2027', deadline: '2027-08-11T23:59:59+09:00', eventDay: true, target: '누구나', method: '코엑스 · 8.11~13', url: 'https://www.aisummit.co.kr/' },
];
