// 랜딩 첫 화면의 외주 채팅 예시를 재생한다.
// 서버가 그린 마지막 장면이 기본이다. 재생은 항목을 숨겼다가 data-step 순서대로 보이고, 끝나면 다시 마지막 장면이 된다.
// 동작 줄이기 설정이 켜져 있거나 IntersectionObserver가 없으면 재생하지 않는다.
(function () {
  const chat = document.querySelector("[data-landing-chat]");
  const replay = document.querySelector("[data-landing-replay]");
  if (!chat || !replay) return;
  if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
  if (!("IntersectionObserver" in window)) return;

  const START = 400;   // 화면에 들어온 뒤 첫 항목까지
  const GAP = 900;     // 항목 사이
  const TYPING = 1200; // 입력 중 표시가 보이는 시간

  const steps = Array.from(chat.querySelectorAll("[data-step]"))
    .sort((a, b) => Number(a.dataset.step) - Number(b.dataset.step));
  let timers = [];

  function at(ms, fn) {
    timers.push(window.setTimeout(fn, ms));
  }

  function reset() {
    timers.forEach((id) => window.clearTimeout(id));
    timers = [];
    steps.forEach((el) => el.classList.remove("is-shown", "is-typing"));
  }

  function play() {
    const refocus = document.activeElement === replay;
    reset();
    replay.hidden = true;
    chat.classList.add("is-playing");
    let t = START;
    for (const el of steps) {
      if (el.classList.contains("landing-typing")) {
        at(t, () => el.classList.add("is-shown", "is-typing"));
        t += TYPING;
        at(t, () => el.classList.remove("is-shown", "is-typing"));
        continue; // 다음 항목(상대 말)은 입력 중 표시가 사라지는 순간 나온다
      }
      at(t, () => el.classList.add("is-shown"));
      t += GAP;
    }
    at(t, () => {
      chat.classList.remove("is-playing");
      reset();
      replay.hidden = false;
      if (refocus && document.activeElement === document.body) replay.focus();
    });
  }

  // 먼저 숨겨 두고, 창이 40% 이상 보이면 한 번 재생한다.
  chat.classList.add("is-playing");
  const observer = new IntersectionObserver((entries) => {
    if (entries.some((e) => e.isIntersecting)) {
      observer.disconnect();
      play();
    }
  }, { threshold: 0.4 });
  observer.observe(chat);
  replay.addEventListener("click", play);
})();
