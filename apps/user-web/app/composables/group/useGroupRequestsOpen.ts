import UtilGroup from '~/utils/util-group';

/**
 * 회원 개설 신청을 받는가 — 소모임 목록·내 소모임의 [만들기] 단추를 보일지 정한다(운영자 설정 「회원 개설 신청 받기」, 아이로빗 추가 2026-11-30).
 * 화면이 뜬 뒤 `GET /api/groups/creation-rules` 를 한 번 받는다. 모르는 동안·못 받으면 받는 것으로 본다(단추가 보이고, 눌러 간 만들기 화면이 다시 판정한다).
 * ⚠ 컴포넌트 setup 에서 부른다.
 */
export function useGroupRequestsOpen() {
    const api = useGroupApi();
    const open = ref(true);

    onMounted(async () => {
        try {
            const rules = UtilGroup.normalizeRules(await api.creationRules());
            if (rules) open.value = rules.requestsOpen !== false;
        } catch {
            // 못 받으면 단추를 둔다
        }
    });

    return { open: readonly(open) };
}
