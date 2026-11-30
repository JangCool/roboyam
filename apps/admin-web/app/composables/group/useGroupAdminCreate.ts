import type { GroupAdminCreateRequest, GroupImageUpload, GroupLeaderCandidate } from '~/composables/group/api/useGroupAdminApi.types';
import type { GroupCategoryItem } from '~/composables/group/api/useGroupCategoryApi.types';
import type { GroupRuleRange } from '~/composables/group/api/useGroupSettingsApi.types';
import { ApiError } from '~/composables/common/useApiClient';

/** 모임장 찾기 최소 글자 */
export const GROUP_LEADER_SEARCH_MIN = 2;

/** 정원 범위를 못 받았을 때(회원 쪽 `UtilGroup.CAPACITY_MIN|MAX` 와 같은 값) */
const FALLBACK_CAPACITY: GroupRuleRange = { min: 5, max: 200 };

/**
 * 운영자 직접 개설 흐름(소모임 목록 `/groups` 의 「소모임 만들기」) — 대화상자 `GroupCreateDialog` 가 그리고 이 컴포저블이 서버와 말한다.
 *  - `open()`: 분류(켜진 소모임 게시판)·정원 범위(운영 한도)·공개 범위 기능 켜짐을 한 번에 받는다. 정원·공개 범위를 못 받으면 기본값으로 연다.
 *  - `search(q)`: 2자 미만이면 부르지 않는다. 늦게 온 앞 응답은 버린다(차례표).
 *  - `upload(file)`·`clearImage()`: 대표 이미지(선택). 올리는 중에는 만들기를 막는다(대화상자가 `uploading` 을 본다).
 *  - `submit(body)`: 만들면 새 소모임 ID, 칸 오류면 `fieldErrors`(`fields.<칸>`), 그 밖은 `error`.
 * ⚠ 페이지 setup 에서 부른다. 상태는 화면마다 새로.
 */
export function useGroupAdminCreate() {
    const api = useGroupAdminApi();
    const categoryApi = useGroupCategoryApi();
    const settingsApi = useGroupSettingsApi();
    const errorOf = useApiErrorOf();

    const categories = ref<GroupCategoryItem[] | null>(null);
    const capacity = ref<GroupRuleRange>(FALLBACK_CAPACITY);
    const visibilityChoice = ref(false);
    const preparing = ref(false);
    const prepareError = ref('');

    const candidates = ref<GroupLeaderCandidate[] | null>(null);
    const searching = ref(false);
    const searchError = ref('');
    let ticket = 0;

    const image = ref<GroupImageUpload | null>(null);
    const uploading = ref(false);
    const imageError = ref('');

    const busy = ref(false);
    const error = ref('');
    const fieldErrors = ref<Record<string, string>>({});

    async function open(): Promise<void> {
        ticket++;
        candidates.value = null;
        searching.value = false;
        searchError.value = '';
        image.value = null;
        imageError.value = '';
        error.value = '';
        fieldErrors.value = {};
        preparing.value = true;
        prepareError.value = '';
        try {
            const [cats, policy, visibility] = await Promise.allSettled([categoryApi.list(), settingsApi.policyRules(), settingsApi.visibilityRules()]);
            if (cats.status === 'fulfilled') categories.value = cats.value.categories;
            else prepareError.value = errorOf(cats.reason).message;
            if (policy.status === 'fulfilled') capacity.value = { min: policy.value.values.capacityMin, max: policy.value.values.capacityMax };
            if (visibility.status === 'fulfilled') visibilityChoice.value = visibility.value.values.visibilityEnabled;
        } finally {
            preparing.value = false;
        }
    }

    async function search(raw: string): Promise<void> {
        const q = raw.trim();
        const mine = ++ticket;
        searchError.value = '';
        if (q.length < GROUP_LEADER_SEARCH_MIN) {
            candidates.value = null;
            searching.value = false;
            return;
        }
        searching.value = true;
        try {
            const res = await api.leaderCandidates(q);
            if (mine !== ticket) return;
            candidates.value = res.items;
        } catch (e) {
            if (mine !== ticket) return;
            const failure = errorOf(e);
            candidates.value = null;
            searchError.value = failure.field('q') || failure.message;
        } finally {
            if (mine === ticket) searching.value = false;
        }
    }

    async function upload(file: File): Promise<void> {
        uploading.value = true;
        imageError.value = '';
        try {
            image.value = await api.uploadImage(file);
        } catch (e) {
            const failure = errorOf(e);
            imageError.value = failure.field('file') || failure.message;
        } finally {
            uploading.value = false;
        }
    }

    function clearImage(): void {
        image.value = null;
        imageError.value = '';
    }

    /** @returns 새 소모임 ID — 못 만들었으면 null(오류는 `fieldErrors`·`error`) */
    async function submit(body: GroupAdminCreateRequest): Promise<string | null> {
        if (busy.value || uploading.value) return null;
        busy.value = true;
        error.value = '';
        fieldErrors.value = {};
        try {
            const res = await api.create(body);
            return res.id;
        } catch (e) {
            if (e instanceof ApiError && e.status === 400 && e.fields && Object.keys(e.fields).length) {
                fieldErrors.value = { ...e.fields };
            } else if (e instanceof ApiError && e.code === 'GROUP_NAME_TAKEN') {
                fieldErrors.value = { name: e.message };
            } else {
                error.value = errorOf(e).message;
            }
            return null;
        } finally {
            busy.value = false;
        }
    }

    return {
        categories,
        capacity,
        visibilityChoice,
        preparing,
        prepareError,
        candidates,
        searching,
        searchError,
        image,
        uploading,
        imageError,
        busy,
        error,
        fieldErrors,
        open,
        search,
        upload,
        clearImage,
        submit,
    };
}
