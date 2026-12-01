import type { EmoticonItem } from '~/composables/emoticon/api/useEmoticonApi.types';

/**
 * 최근 사용 — 이 기기(localStorage)에만 남긴다(서버에 보내지 않는다). 저장소를 못 쓰면(사생활 창 등) 이 화면 동안만 기억한다.
 *  - `recent`: 고르기 창 「이모지」 탭의 최근 이모지.
 *  - `mixed`: 최근 쓴 이모지·로보티콘을 섞은 차례 — 에디터 「:」 최근 로보티콘 줄(계약 editor-quick-insert)의 「최근」 탭. 로보티콘은 그림까지 기억해 카탈로그 없이도 그린다.
 * 고르기 창과 「:」 줄 어디서 넣어도 둘 다 같이 쌓인다.
 */
const STORAGE_KEY = 'irobit.emoji.recent';
const MIXED_KEY = 'irobit.robotikon.recent';
const MAX = 24;

/** 최근 쓴 것 하나 — 이모지 글자, 또는 로보티콘(ID·이름표·그림) */
export type RecentRobotikon = { kind: 'emoji'; value: string } | { kind: 'emoticon'; item: EmoticonItem };

function readList(key: string): unknown[] {
    try {
        const raw = window.localStorage.getItem(key);
        const parsed: unknown = raw ? JSON.parse(raw) : [];
        return Array.isArray(parsed) ? parsed : [];
    } catch {
        return [];
    }
}

function writeList(key: string, value: unknown[]): void {
    try {
        window.localStorage.setItem(key, JSON.stringify(value));
    } catch {
        // 저장소를 못 쓴다 — 메모리에만 남는다
    }
}

/** 저장된 값 하나를 검사한다(다른 탭·예전 판이 쓴 값일 수 있다) */
function toRecent(value: unknown): RecentRobotikon | null {
    if (!value || typeof value !== 'object') return null;
    const v = value as Record<string, unknown>;
    if (v.kind === 'emoji' && typeof v.value === 'string' && v.value) return { kind: 'emoji', value: v.value };
    const item = v.item as Record<string, unknown> | undefined;
    if (v.kind === 'emoticon' && item && typeof item.id === 'string' && typeof item.url === 'string') {
        return { kind: 'emoticon', item: { id: item.id, url: item.url, label: typeof item.label === 'string' ? item.label : '', animated: item.animated === true } };
    }
    return null;
}

function sameRecent(a: RecentRobotikon, b: RecentRobotikon): boolean {
    if (a.kind === 'emoji' && b.kind === 'emoji') return a.value === b.value;
    if (a.kind === 'emoticon' && b.kind === 'emoticon') return a.item.id === b.item.id;
    return false;
}

export function useRecentEmoji() {
    const recent = useState<string[] | undefined>('emoji-recent', () => undefined);
    const mixed = useState<RecentRobotikon[] | undefined>('robotikon-recent', () => undefined);

    /** 처음 볼 때 한 번 읽는다 */
    function ensureLoaded(): void {
        const browser = typeof window !== 'undefined';
        if (recent.value === undefined) {
            recent.value = browser
                ? readList(STORAGE_KEY)
                      .filter((v): v is string => typeof v === 'string')
                      .slice(0, MAX)
                : [];
        }
        if (mixed.value === undefined) {
            mixed.value = browser
                ? readList(MIXED_KEY)
                      .map(toRecent)
                      .filter((v): v is RecentRobotikon => v !== null)
                      .slice(0, MAX)
                : [];
        }
    }

    function pushMixed(entry: RecentRobotikon): void {
        const next = [entry, ...(mixed.value ?? []).filter((e) => !sameRecent(e, entry))].slice(0, MAX);
        mixed.value = next;
        writeList(MIXED_KEY, next);
    }

    /** 쓴 이모지를 맨 앞으로 */
    function push(emoji: string): void {
        ensureLoaded();
        const next = [emoji, ...(recent.value ?? []).filter((e) => e !== emoji)].slice(0, MAX);
        recent.value = next;
        writeList(STORAGE_KEY, next);
        pushMixed({ kind: 'emoji', value: emoji });
    }

    /** 쓴 로보티콘을 「최근」 맨 앞으로(그림까지 기억) */
    function pushEmoticon(item: EmoticonItem): void {
        ensureLoaded();
        pushMixed({ kind: 'emoticon', item: { id: item.id, label: item.label, url: item.url, animated: item.animated } });
    }

    return { recent, mixed, ensureLoaded, push, pushEmoticon };
}
