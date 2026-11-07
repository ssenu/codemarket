/* AI 견적(A01). 설명 글자 수, 견적 요청과 로딩 표시, 저장하지 않는 결과의 안내 문구, 결과 주소로 이동.
   AI를 쓸 수 없어 고정 예시로 갈 때는 쓰던 설명을 sessionStorage에 잠시 맡겨 두었다가 돌아와서 다시 채운다. */
document.addEventListener("DOMContentLoaded", () => {
  const form = document.getElementById("estimate-form");
  if (!form) return;
  const input = document.getElementById("estimate-input");
  const counter = document.getElementById("estimate-count");
  const loading = document.getElementById("estimate-loading");
  const notice = document.getElementById("estimate-notice");
  const button = form.querySelector('button[type="submit"]');
  const DRAFT = "cm-ai-draft";

  const draft = sessionStorage.getItem(DRAFT);
  if (draft) {
    sessionStorage.removeItem(DRAFT);
    try {
      const saved = JSON.parse(draft);
      if (!input.value && typeof saved.input === "string") input.value = saved.input;
      const radio = [...form.querySelectorAll('input[name="platform"]')].find((r) => r.value === saved.platform);
      if (radio) radio.checked = true;
    } catch (e) {
      // 망가진 값이면 무시한다.
    }
  }

  const count = () => {
    counter.textContent = `${input.value.length.toLocaleString("ko-KR")} / 2,000`;
  };
  input.addEventListener("input", count);
  count();

  form.addEventListener("submit", (e) => {
    e.preventDefault();
    const text = input.value.trim();
    if (!text) {
      api.showError("만들고 싶은 프로그램을 설명해 주세요.");
      input.focus();
      return;
    }
    const platform = form.querySelector('input[name="platform"]:checked')?.value || null;
    notice.hidden = true;
    loading.hidden = false;
    api.busy(button, async () => {
      try {
        const data = await api.post("/api/ai/estimates", { input: text, platform });
        if (data.url) {
          if (data.outcome === "SAMPLE") {
            sessionStorage.setItem(DRAFT, JSON.stringify({ input: input.value, platform: platform || "" }));
          }
          // 이미 고정 예시를 보고 있으면 주소가 같아 #result만 바뀌므로 새로 읽는다.
          if (location.pathname + location.search === data.url) location.reload();
          else location.href = data.url + "#result";
          return;
        }
        notice.querySelector("[data-notice-text]").textContent = data.notice;
        notice.hidden = false;
        loading.hidden = true;
      } catch (err) {
        loading.hidden = true;
        throw err;
      }
    });
  });
});
