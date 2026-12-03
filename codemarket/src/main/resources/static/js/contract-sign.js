/*
 * 계약서 서명(O04). 서명 창에서 손으로 쓴 획이나 입력한 이름을 POST /api/contracts/{id}/agree로 보낸다. 획은 서명 칸(가로 600, 세로 200)의
 * 정수 좌표 [x0, y0, x1, y1, …]이고, 서버(Signature)가 같은 한도로 확인해 같은 방식(점 사이 중점을 잇는 2차 곡선)의 SVG로 저장한다.
 */
document.addEventListener("DOMContentLoaded", () => {
  const modal = document.getElementById("sign-modal");
  if (!modal) return;
  const W = 600;
  const H = 200;
  const MAX_STROKES = 60;
  const MAX_POINTS = 2000;
  const MIN_INK = 60;
  const STEP = 2; // 직전 점과 이만큼 떨어져야 점을 더한다.
  const contractId = document.getElementById("contract").dataset.contractId;
  const name = modal.dataset.signName;
  const canvas = document.getElementById("sign-canvas");
  const context = canvas.getContext("2d");
  const nameInput = document.getElementById("sign-name");
  const submit = modal.querySelector("[data-sign-submit]");
  let mode = "draw";
  let strokes = [];
  let current = null;
  let pointerId = null;
  let sending = false;

  const points = () => strokes.reduce((sum, stroke) => sum + stroke.length / 2, 0);

  // 한 획 안에서 이웃한 점 사이 거리의 합(서버와 같다).
  function ink() {
    let sum = 0;
    for (const s of strokes) {
      for (let i = 2; i < s.length; i += 2) sum += Math.hypot(s[i] - s[i - 2], s[i + 1] - s[i - 1]);
    }
    return sum;
  }

  function update() {
    if (sending) return;
    submit.disabled = mode === "draw" ? ink() < MIN_INK : nameInput.value.trim() !== name;
  }

  function draw() {
    const scale = canvas.width / W;
    context.setTransform(scale, 0, 0, scale, 0, 0);
    context.clearRect(0, 0, W, H);
    context.strokeStyle = getComputedStyle(canvas).color;
    context.lineWidth = 5;
    context.lineCap = "round";
    context.lineJoin = "round";
    for (const s of strokes) {
      const n = s.length / 2;
      context.beginPath();
      context.moveTo(s[0], s[1]);
      for (let i = 1; i < n - 1; i++) {
        context.quadraticCurveTo(s[2 * i], s[2 * i + 1], (s[2 * i] + s[2 * i + 2]) / 2, (s[2 * i + 1] + s[2 * i + 3]) / 2);
      }
      context.lineTo(s[2 * n - 2], s[2 * n - 1]);
      context.stroke();
    }
    canvas.classList.toggle("has-ink", strokes.length > 0);
    update();
  }

  // 창이 열리거나 폭이 바뀌면 칸의 실제 픽셀 크기에 맞춰 다시 그린다. 닫혀 있을 때(폭 0)는 건너뛴다.
  function resize() {
    const rect = canvas.getBoundingClientRect();
    if (!rect.width) return;
    const ratio = window.devicePixelRatio || 1;
    canvas.width = Math.round(rect.width * ratio);
    canvas.height = Math.round(rect.height * ratio);
    draw();
  }

  function point(e) {
    const rect = canvas.getBoundingClientRect();
    const x = Math.round(((e.clientX - rect.left) / rect.width) * W);
    const y = Math.round(((e.clientY - rect.top) / rect.height) * H);
    return [Math.min(W, Math.max(0, x)), Math.min(H, Math.max(0, y))];
  }

  canvas.addEventListener("pointerdown", (e) => {
    if (current || e.button !== 0 || strokes.length >= MAX_STROKES || points() >= MAX_POINTS) return;
    e.preventDefault();
    try {
      canvas.setPointerCapture(e.pointerId);
    } catch {
      /* 캡처하지 못해도 칸 안에서는 계속 그린다. */
    }
    pointerId = e.pointerId;
    current = point(e);
    strokes.push(current);
    draw();
  });
  canvas.addEventListener("pointermove", (e) => {
    if (!current || e.pointerId !== pointerId || points() >= MAX_POINTS) return;
    const [x, y] = point(e);
    if (Math.hypot(x - current[current.length - 2], y - current[current.length - 1]) < STEP) return;
    current.push(x, y);
    draw();
  });
  const finish = (e) => {
    if (e.pointerId !== pointerId) return;
    current = null;
    pointerId = null;
  };
  canvas.addEventListener("pointerup", finish);
  canvas.addEventListener("pointercancel", finish);
  new ResizeObserver(resize).observe(canvas);

  modal.querySelector("[data-sign-clear]").addEventListener("click", () => {
    strokes = [];
    current = null;
    pointerId = null;
    draw();
  });

  // .seg의 active 표시는 app.js가 바꾼다. 여기서는 aria-pressed와 보이는 칸을 맞춘다.
  modal.querySelectorAll("[data-sign-mode]").forEach((button) => {
    button.addEventListener("click", () => {
      mode = button.dataset.signMode;
      modal.querySelectorAll("[data-sign-mode]").forEach((b) => b.setAttribute("aria-pressed", String(b === button)));
      modal.querySelectorAll("[data-sign-panel]").forEach((panel) => {
        panel.hidden = panel.dataset.signPanel !== mode;
      });
      if (mode === "type") nameInput.focus();
      update();
    });
  });
  nameInput.addEventListener("input", update);
  nameInput.addEventListener("keydown", (e) => {
    if (e.key === "Enter" && !e.isComposing && !submit.disabled) submit.click();
  });

  submit.addEventListener("click", async () => {
    const body = mode === "draw" ? { strokes } : { typedName: nameInput.value.trim() };
    sending = true;
    try {
      await api.busy(submit, async () => {
        await api.post(`/api/contracts/${contractId}/agree`, body);
        location.reload();
        await new Promise(() => {});
      });
    } finally {
      sending = false; // 실패했을 때만 여기에 온다(성공하면 화면을 다시 불러온다).
      update();
    }
  });
});
