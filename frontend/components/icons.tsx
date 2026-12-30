// 선 아이콘 공통 속성 (와이어프레임과 같은 2px 선)
export const svg = {
  width: 22,
  height: 22,
  viewBox: "0 0 24 24",
  fill: "none",
  stroke: "currentColor",
  strokeWidth: 2,
  strokeLinecap: "round" as const,
  strokeLinejoin: "round" as const,
  "aria-hidden": true,
};

// 언어 고르기 (글을 못 읽어도 알아볼 수 있게 지구 그림)
export function GlobeIcon() {
  return (
    <svg {...svg} width={20} height={20} className="flex-none">
      <circle cx="12" cy="12" r="9" />
      <path d="M3 12h18M12 3c2.5 2.6 3.8 5.6 3.8 9s-1.3 6.4-3.8 9c-2.5-2.6-3.8-5.6-3.8-9s1.3-6.4 3.8-9z" />
    </svg>
  );
}
