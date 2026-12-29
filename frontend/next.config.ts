import type { NextConfig } from "next";
import withPWA from "@ducanh2912/next-pwa";

const nextConfig: NextConfig = {
  // 맛집 추천 짧은 링크 (10/22 결정): /r/k7Qx2 → 앱이 코드를 서버에 물어 가게 번호를 받음
  async redirects() {
    return [{ source: "/r/:code", destination: "/?ref=share&c=:code", permanent: false }];
  },
  // 포트폴리오 링크 페이지 (12/29, OL-111). 앱 코드를 부르지 않는 HTML 두 장. 고칠 때는 portfolio/의 글을 고치고 build.py
  async rewrites() {
    return [
      { source: "/portfolio", destination: "/portfolio/index.html" },
      { source: "/portfolio/automation", destination: "/portfolio/automation.html" },
    ];
  },
};

export default withPWA({
  dest: "public",
  disable: true,
})(nextConfig);
