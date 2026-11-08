// 랜딩 첫 화면의 외주 채팅 예시를 되풀이해 재생한다.
// 서버가 그린 마지막 장면이 기본이다. 재생은 항목을 숨겼다가 data-step 순서대로 보이고, 마지막 장면을 HOLD 동안 보여 준 뒤
// 대화를 지우고 처음부터 다시 한다. 창이 화면 밖으로 나가면 멈추고, 다시 40% 이상 보이면 처음부터 재생한다.
// 동작 줄이기 설정이 켜져 있거나 IntersectionObserver가 없으면 재생하지 않는다(마지막 장면 그대로).
(function () {
  const chat = document.querySelector("[data-landing-chat]");
  if (!chat) return;
  if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
  if (!("IntersectionObserver" in window)) return;

  const START = 400;   // 재생을 시작하고 첫 항목까지
  const GAP = 900;     // 항목 사이
  const TYPING = 1200; // 입력 중 표시가 보이는 시간
  const HOLD = 4000;   // 마지막 항목이 나온 뒤 다시 시작할 때까지
  const FADE = 300;    // 다시 시작하기 전에 대화가 사라지는 시간 (landing.css의 .is-leaving과 같다)

  const steps = Array.from(chat.querySelectorAll("[data-step]"))
    .sort((a, b) => Number(a.dataset.step) - Number(b.dataset.step));
  let timers = [];
  let running = false;

  function at(ms, fn) {
    timers.push(window.setTimeout(fn, ms));
  }

  // 예약한 일을 모두 취소하고 대화를 숨긴 상태(is-playing만 남김)로 되돌린다.
  function halt() {
    timers.forEach((id) => window.clearTimeout(id));
    timers = [];
    steps.forEach((el) => el.classList.remove("is-shown", "is-typing"));
    chat.classList.remove("is-leaving");
    chat.classList.add("is-playing");
  }

  function play() {
    halt();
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
    const leaveAt = t - GAP + HOLD; // 마지막 항목이 나온 때부터 HOLD 뒤
    at(leaveAt, () => chat.classList.add("is-leaving"));
    at(leaveAt + FADE, play);
  }

  // 먼저 숨겨 두고, 창이 40% 이상 보이는 동안 되풀이한다.
  chat.classList.add("is-playing");
  const observer = new IntersectionObserver((entries) => {
    const visible = entries.some((e) => e.isIntersecting);
    if (visible && !running) {
      running = true;
      play();
    } else if (!visible && running) {
      running = false;
      halt();
    }
  }, { threshold: 0.4 });
  observer.observe(chat);
})();
