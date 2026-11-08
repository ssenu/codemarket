// 랜딩 첫 화면의 예시 대화 세 장면(외주 맡기기, 산 뒤에도, AI 견적)을 차례로 재생한다.
// 서버는 첫 장면의 마지막 모습을 그려 둔다. 재생은 장면의 항목을 숨겼다가 data-step 순서대로 보이고,
// 마지막 항목을 HOLD 동안 보여 준 뒤 다음 장면으로 넘어가며, 셋을 다 돌면 처음으로 돌아간다.
// 창이 40% 미만으로 보이면 멈추고, 다시 보이면 지금 장면을 처음부터 재생한다.
// 장면 이름표를 누르면(또는 화살표 키) 그 장면을 한 번 재생하고 저절로 넘어가기는 멈춘다.
// 동작 줄이기 설정이 켜져 있거나 IntersectionObserver가 없으면 재생하지 않고, 이름표로 장면의 마지막 모습만 바꿔 보여 준다.
(function () {
  const chat = document.querySelector("[data-landing-chat]");
  const tablist = document.querySelector("[data-scene-tabs]");
  if (!chat || !tablist) return;
  const scenes = Array.from(chat.querySelectorAll("[data-scene]"));
  const tabs = Array.from(tablist.querySelectorAll('[role="tab"]'));
  if (scenes.length === 0 || scenes.length !== tabs.length) return;

  const animate = !window.matchMedia("(prefers-reduced-motion: reduce)").matches && "IntersectionObserver" in window;

  const START = 400;   // 재생을 시작하고 첫 항목까지
  const GAP = 900;     // 항목 사이
  const TYPING = 1200; // 입력 중 표시가 보이는 시간
  const HOLD = 4000;   // 마지막 항목이 나온 뒤 다음 장면으로 넘어갈 때까지
  const FADE = 300;    // 장면이 사라지는 시간 (landing.css의 .is-leaving과 같다)
  // 처음 재생은 채팅 창이 올라오는 효과(landing.css "나타나기", 0.32초 뒤 0.7초)가 끝난 뒤에 시작한다.
  let lead = document.documentElement.classList.contains("js-reveal") ? 700 : 0;

  let current = 0;
  let auto = animate;  // 저절로 다음 장면으로 넘어가는지. 이름표를 누르면 멈춘다.
  let visible = false;
  let timers = [];

  function at(ms, fn) {
    timers.push(window.setTimeout(fn, ms));
  }

  function stepsOf(scene) {
    return Array.from(scene.querySelectorAll("[data-step]"))
      .sort((a, b) => Number(a.dataset.step) - Number(b.dataset.step));
  }

  // 예약을 모두 취소하고 모든 장면을 마지막 모습으로 되돌린다. waiting이면 지금 장면의 항목을 숨겨 재생을 기다리게 한다.
  function halt(waiting) {
    timers.forEach((id) => window.clearTimeout(id));
    timers = [];
    scenes.forEach((scene) => {
      scene.classList.remove("is-playing", "is-leaving", "is-entering");
      stepsOf(scene).forEach((el) => el.classList.remove("is-shown", "is-typing"));
    });
    if (waiting) scenes[current].classList.add("is-playing");
  }

  function show(index, focus) {
    current = index;
    scenes.forEach((scene, i) => scene.classList.toggle("is-active", i === index));
    tabs.forEach((tab, i) => {
      const on = i === index;
      tab.classList.toggle("is-active", on);
      tab.setAttribute("aria-selected", String(on));
      tab.tabIndex = on ? 0 : -1;
    });
    if (focus) tabs[index].focus();
  }

  function play(entering) {
    halt(true);
    const scene = scenes[current];
    if (entering) scene.classList.add("is-entering");
    let t = START + lead;
    lead = 0;
    for (const el of stepsOf(scene)) {
      if (el.classList.contains("landing-typing")) {
        at(t, () => el.classList.add("is-shown", "is-typing"));
        t += TYPING;
        at(t, () => el.classList.remove("is-shown", "is-typing"));
        continue; // 다음 항목은 입력 중 표시가 사라지는 순간 나온다
      }
      at(t, () => el.classList.add("is-shown"));
      t += GAP;
    }
    if (!auto) {
      at(t, () => halt(false)); // 한 번 재생하고 마지막 모습으로 둔다
      return;
    }
    const leaveAt = t - GAP + HOLD; // 마지막 항목이 나온 때부터 HOLD 뒤
    at(leaveAt, () => scene.classList.add("is-leaving"));
    at(leaveAt + FADE, () => {
      show((current + 1) % scenes.length, false);
      play(true);
    });
  }

  function choose(index, focus) {
    auto = false;
    show(index, focus);
    if (animate) {
      play(false);
    } else {
      halt(false);
    }
  }

  tabs.forEach((tab, i) => tab.addEventListener("click", () => choose(i, false)));
  tablist.addEventListener("keydown", (e) => {
    let next;
    if (e.key === "ArrowRight") next = (current + 1) % tabs.length;
    else if (e.key === "ArrowLeft") next = (current - 1 + tabs.length) % tabs.length;
    else if (e.key === "Home") next = 0;
    else if (e.key === "End") next = tabs.length - 1;
    else return;
    e.preventDefault();
    choose(next, true);
  });
  tablist.classList.add("is-ready");

  if (!animate) return;
  // 먼저 숨겨 두고, 창이 40% 이상 보이는 동안 장면을 차례로 재생한다.
  scenes[current].classList.add("is-playing");
  new IntersectionObserver((entries) => {
    const now = entries.some((e) => e.isIntersecting);
    if (now === visible) return;
    visible = now;
    if (!auto) return; // 사용자가 장면을 고른 뒤에는 스크롤로 다시 재생하지 않는다
    if (visible) {
      play(false);
    } else {
      halt(true);
    }
  }, { threshold: 0.4 }).observe(chat);
})();
