"use client";

// 언어 직접 고르기 (12/31 상권: 다른 나라 친구나 애인에게 보여 줄 때 휴대폰 언어로 고정돼 있어 불편함)
// 언어 이름은 그 언어로 써서, 지금 화면의 글을 못 읽어도 고를 수 있게. 고르면 바로 바뀜
import { useEffect, useRef } from "react";
import { track } from "@/lib/analytics";
import { LANG_CHOICES, languageName, SOURCE_LANG, FALLBACK_LANG } from "@/lib/i18n";
import { useT } from "./I18n";
import { svg } from "./icons";

export default function LanguageSheet({ onClose }: { onClose: () => void }) {
  const { t, choice, phoneLang, chooseLang } = useT();
  const title = useRef<HTMLHeadingElement>(null);
  useEffect(() => title.current?.focus(), []);
  const options: { value: string | null; label: string; sub?: string }[] = [
    { value: null, label: t("settings.languageValue", { name: languageName(phoneLang) }) },
    ...LANG_CHOICES.map((l) => ({ value: l, label: languageName(l), sub: l === SOURCE_LANG || l === FALLBACK_LANG ? undefined : t("i18n.ai") })),
  ];

  return (
    <div className="fixed inset-0 z-[1000] flex items-end justify-center bg-black/40" onClick={onClose}>
      <section
        role="dialog"
        aria-modal="true"
        aria-labelledby="language-title"
        onClick={(e) => e.stopPropagation()}
        className="flex max-h-full w-full max-w-[480px] flex-col gap-2.5 overflow-y-auto rounded-t-[20px] bg-white px-5 pb-7 pt-3 text-[#1F1F1C]"
      >
        <div className="h-1 w-10 flex-none self-center rounded-full bg-[#CFCCC2]" aria-hidden="true" />
        <div className="flex items-center justify-between">
          <h2 ref={title} id="language-title" tabIndex={-1} className="text-xl font-semibold outline-none">
            {t("settings.language")}
          </h2>
          <button type="button" onClick={onClose} aria-label={t("common.close")} className="-mr-2 flex h-11 w-11 items-center justify-center">
            <svg {...svg}>
              <path d="M6 6l12 12M18 6L6 18" />
            </svg>
          </button>
        </div>

        {options.map((o) => (
          <button
            key={o.value ?? "phone"}
            type="button"
            lang={o.value ?? undefined}
            aria-pressed={choice === o.value}
            onClick={() => {
              if (choice !== o.value) track("language_change", { from: choice ?? "phone", to: o.value ?? "phone" });
              chooseLang(o.value);
              onClose();
            }}
            className={`flex min-h-[52px] flex-none items-center gap-3 rounded-xl px-4 text-left ${
              choice === o.value ? "border-2 border-[#2457C5] bg-[#E8EEFA]" : "border border-[#CFCCC2] bg-white"
            }`}
          >
            <span
              className={`h-5 w-5 flex-none rounded-full ${choice === o.value ? "border-[6px] border-[#2457C5]" : "border-2 border-[#8D8B84]"}`}
              aria-hidden="true"
            />
            <span className="flex-1 text-base font-semibold">{o.label}</span>
            {o.sub && <span className="text-[13px] text-[#5F5E58]">{o.sub}</span>}
          </button>
        ))}
      </section>
    </div>
  );
}
