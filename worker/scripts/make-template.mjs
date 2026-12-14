// infra/push-queue.template.yaml의 __WORKER_CODE__ 자리에 빌드한 작업자 코드를 넣어
// infra/push-queue.yaml을 만든다. 코드가 4KB 이하라 CloudFormation 안에 바로 넣을 수 있어서
// S3 버킷 없이 콘솔에서 템플릿 파일 하나만 올리면 설치된다 (12/14)
import { readFileSync, writeFileSync } from "node:fs";

const code = readFileSync(new URL("../dist/index.js", import.meta.url), "utf8").trimEnd();
if (code.length > 4096) throw new Error(`코드가 ${code.length}자라 CloudFormation에 바로 넣을 수 없어요 (4096자까지)`);
const template = readFileSync(new URL("../../infra/push-queue.template.yaml", import.meta.url), "utf8");
const indented = code.split("\n").map((line) => "          " + line).join("\n");
writeFileSync(new URL("../../infra/push-queue.yaml", import.meta.url),
  "# 자동으로 만든 파일. 고칠 때는 push-queue.template.yaml을 고치고 worker에서 npm run template\n" +
  template.replace("          __WORKER_CODE__", indented));
console.log(`infra/push-queue.yaml (작업자 코드 ${code.length}자)`);
