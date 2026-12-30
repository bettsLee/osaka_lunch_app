"use client";

// 휴대폰 언어로 문구를 고름 (10/21 결정: 처음 보는 언어는 서버가 번역). 설정이나 첫 화면에서 직접 고르면 그 언어 (12/31)
// 한국어(원문) · 영어는 앱에 들어 있음. 그 밖의 언어는 영어로 먼저 보여 주고, 서버 번역을 받으면 바꿈 (다음부터는 휴대폰에 저장해 둔 것)
import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import ko from "@/public/i18n/ko.json";
import en from "@/public/i18n/en.json";
import { fetchTranslation } from "@/lib/api";
import { FALLBACK_LANG, merge, pickLang, savedChoice, SOURCE_LANG, translator, type Messages, type T } from "@/lib/i18n";

type I18n = {
  t: T;
  lang: string;
  machine: boolean; // 서버가 AI로 번역한 문구를 보여 주는 중
  choice: string | null; // 직접 고른 언어 (null: 휴대폰 언어를 따름)
  phoneLang: string;
  loading: boolean; // 고른 언어의 번역을 받는 중
  chooseLang: (lang: string | null) => void;
};
type State = { lang: string; messages: Messages; machine: boolean };

const Ctx = createContext<I18n>({
  t: translator(ko),
  lang: SOURCE_LANG,
  machine: false,
  choice: null,
  phoneLang: SOURCE_LANG,
  loading: false,
  chooseLang: () => {},
});
export const useT = () => useContext(Ctx);

const CACHE_KEY = "osaka-lunch-i18n";
const CHOICE_KEY = "osaka-lunch-lang";

function readChoice(): string | null {
  try {
    return savedChoice(localStorage.getItem(CHOICE_KEY));
  } catch {
    return null;
  }
}

function writeChoice(lang: string | null): void {
  try {
    if (lang) localStorage.setItem(CHOICE_KEY, lang);
    else localStorage.removeItem(CHOICE_KEY);
  } catch {
    // 저장소를 못 쓰면 앱을 닫을 때까지만
  }
}

function readCache(lang: string): Messages | null {
  try {
    const saved = JSON.parse(localStorage.getItem(CACHE_KEY) ?? "null");
    return saved?.lang === lang && saved.messages ? saved.messages : null;
  } catch {
    return null;
  }
}

function writeCache(lang: string, messages: Messages): void {
  try {
    localStorage.setItem(CACHE_KEY, JSON.stringify({ lang, messages }));
  } catch {
    // 저장소를 못 쓰면 다음에 다시 받음
  }
}

// 알림 문구를 서비스 워커가 읽을 수 있게 저장 (알림은 앱이 닫혀 있을 때 뜸)
function savePushText(messages: Messages): void {
  if (!("caches" in window)) return;
  const body = JSON.stringify({
    title: messages["push.title"],
    body: messages["push.body"],
    titlePrice: messages["push.titlePrice"],
    bodyPrice: messages["push.bodyPrice"],
  });
  caches
    .open("osaka-lunch-push")
    .then((c) => c.put("/push-text.json", new Response(body, { headers: { "Content-Type": "application/json" } })))
    .catch(() => {});
}

export default function I18nProvider({ children }: { children: React.ReactNode }) {
  const [state, setState] = useState<State | null>(null);
  const [choice, setChoice] = useState<string | null | undefined>(undefined); // undefined: 저장해 둔 값을 읽기 전, null: 휴대폰 언어
  const [phoneLang, setPhoneLang] = useState(FALLBACK_LANG);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    setPhoneLang(pickLang(navigator.languages?.length ? navigator.languages : [navigator.language]));
    setChoice(readChoice());
  }, []);

  useEffect(() => {
    if (choice === undefined) return;
    const lang = choice ?? phoneLang;
    const show = (next: State) => {
      document.documentElement.lang = next.lang;
      setState(next);
    };
    if (lang === SOURCE_LANG || lang === FALLBACK_LANG) {
      show({ lang, messages: lang === SOURCE_LANG ? ko : en, machine: false });
      setLoading(false);
      return;
    }
    let stale = false; // 번역을 받는 동안 다른 언어를 고르면 늦게 온 답은 버림
    const cached = readCache(lang);
    const fallback: State = { lang, messages: merge(en, cached), machine: cached !== null };
    // 처음 열 때는 영어(또는 저장해 둔 번역)로 먼저 보여 주고, 언어를 바꿀 때는 새 번역이 올 때까지 지금 화면 그대로
    setState((now) => {
      if (now && !cached) return now;
      document.documentElement.lang = lang;
      return fallback;
    });
    setLoading(!cached);
    fetchTranslation(lang)
      .then((got) => {
        if (stale) return;
        if (got) writeCache(lang, got);
        show(got ? { lang, messages: merge(en, got), machine: true } : fallback);
      })
      .catch(() => {
        if (!stale) show(fallback); // 서버가 잠들었거나 실패하면 영어 (저장해 둔 번역이 있으면 그것)
      })
      .finally(() => {
        if (!stale) setLoading(false);
      });
    return () => {
      stale = true;
    };
  }, [choice, phoneLang]);

  useEffect(() => {
    if (state) savePushText(state.messages);
  }, [state]);

  const chooseLang = useCallback((lang: string | null) => {
    writeChoice(lang);
    setChoice(lang);
  }, []);
  const value = useMemo<I18n | null>(
    () =>
      state
        ? { t: translator(state.messages), lang: state.lang, machine: state.machine, choice: choice ?? null, phoneLang, loading, chooseLang }
        : null,
    [state, choice, phoneLang, loading, chooseLang],
  );
  // 언어를 정하기 전에는 그리지 않음 (한국어가 잠깐 보였다가 바뀌지 않게)
  if (!value) return null;
  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}
