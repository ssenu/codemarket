/* 채팅(O03). 메시지를 API로 가져와 그리고, 3초마다 새 메시지를 가져온다(스펙 7.5). 사용자가 쓴 글은 모두 textContent로 넣는다.
   견적·계약·납품 카드가 새로 오면 카드의 상태가 바뀌었을 수 있으므로 대화 전체를 다시 그린다. */
document.addEventListener("DOMContentLoaded", () => {
  const room = document.getElementById("chat-room");
  if (!room) return;
  const roomId = room.dataset.roomId;
  const thread = document.getElementById("chat-thread");
  const list = document.getElementById("chat-messages");
  const form = document.getElementById("chat-form");
  const text = document.getElementById("chat-text");
  const fileInput = document.getElementById("chat-file");
  const sendButton = document.getElementById("chat-send");
  const MAX_FILE = 100 * 1024 * 1024;

  let lastId = 0;
  let lastDate = null;
  let lastReadSent = 0;
  let loading = false;
  let pending = null; // 가져오는 중에 요청이 오면 끝난 뒤 한 번 더 가져온다: null, "poll", "full"
  let bottomNext = false; // 가져오는 중에 보냈다면 다음 가져오기에서도 맨 아래로 내린다
  let wantBottom = false; // 방금 보낸 메시지가 보이도록 다음에 가져온 뒤 맨 아래로 내린다
  let stopped = false; // 로그인이 풀렸거나 방을 볼 수 없으면 더 가져오지 않는다
  let failing = false; // 가져오기 실패를 이미 알렸는지
  let timer = null;
  let rendered = new Set();

  const el = (tag, className, content) => {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (content != null) node.textContent = content;
    return node;
  };
  const won = (amount) => "₩" + Number(amount).toLocaleString("ko-KR");
  const atBottom = () => thread.scrollHeight - thread.scrollTop - thread.clientHeight < 80;
  const toBottom = () => { thread.scrollTop = thread.scrollHeight; };

  // 가린 자리(***)를 눈에 띄게 한다. 나머지 글은 그대로 텍스트로 넣는다.
  function bubble(body, masked) {
    const node = el("div", "bubble");
    if (!masked) {
      node.textContent = body;
      return node;
    }
    body.split("***").forEach((part, i) => {
      if (i > 0) node.appendChild(el("span", "masked", "***"));
      node.appendChild(document.createTextNode(part));
    });
    return node;
  }

  function fileBox(file) {
    const box = el("div", "file-msg");
    const fileIcon = el("span", "file-icon");
    fileIcon.appendChild(window.icon("file-text"));
    box.appendChild(fileIcon);
    const info = el("div", "file-info");
    info.appendChild(el("b", "chat-wrap", file.name));
    info.appendChild(el("div", "xs subtle", file.size));
    box.appendChild(info);
    const link = el("a", "btn btn-ghost btn-sm", "받기");
    link.href = file.url;
    box.appendChild(link);
    return box;
  }

  function card(kind, iconName, title) {
    const node = el("div", "system-card");
    const head = el("div", "system-card-head " + kind);
    head.append(window.icon(iconName), title);
    node.appendChild(head);
    const body = el("div", "system-card-body");
    node.appendChild(body);
    return [node, body];
  }

  function quoteCard(quote) {
    const [node, body] = card("quote", "clipboard", "견적 카드");
    const table = el("table", "mini-table");
    quote.milestones.forEach((item, i) => {
      const row = el("tr");
      const name = el("td", "chat-wrap", `${i + 1}. ${item.title}`);
      if (item.dueDate) name.appendChild(el("span", "xs subtle", ` ~${item.dueDate}`));
      row.appendChild(name);
      row.appendChild(el("td", null, won(item.amount)));
      table.appendChild(row);
    });
    body.appendChild(table);
    const total = el("div", "row-between");
    total.appendChild(el("span", "muted small", "총액"));
    total.appendChild(el("span", "price", won(quote.total)));
    body.appendChild(total);
    body.appendChild(el("div", "xs muted mt-8 chat-wrap", `단계마다 수정 ${quote.revisionLimit}회 · 납품물: ${quote.deliverables}`));
    const actions = el("div", "row mt-16");
    if (quote.canRespond) {
      const decline = el("button", "btn btn-outline btn-sm chat-grow", "거절");
      decline.type = "button";
      decline.dataset.quoteAction = "decline";
      decline.dataset.quoteId = quote.id;
      const accept = el("button", "btn btn-primary btn-sm chat-grow", "수락");
      accept.type = "button";
      accept.dataset.quoteAction = "accept";
      accept.dataset.quoteId = quote.id;
      actions.append(decline, accept);
    } else {
      actions.appendChild(el("span", "badge " + quote.statusBadge, quote.statusLabel));
    }
    body.appendChild(actions);
    return node;
  }

  function contractCard(contract) {
    const [node, body] = card("quote", "file-text", "계약서");
    body.appendChild(el("b", "chat-wrap", contract.title));
    const row = el("div", "row-between mt-8");
    row.appendChild(el("span", "badge " + contract.statusBadge, contract.statusLabel));
    const link = el("a", "btn btn-outline btn-sm", "계약 보기");
    link.href = contract.url;
    row.appendChild(link);
    body.appendChild(row);
    return node;
  }

  function deliveryCard(delivery) {
    const [node, body] = card("delivery", "box", `납품 · 마일스톤 ${delivery.seq}`);
    const head = el("div", "row-between");
    head.appendChild(el("b", "chat-wrap", delivery.milestoneTitle));
    head.appendChild(el("span", "price", won(delivery.amount)));
    body.appendChild(head);
    if (delivery.note) body.appendChild(el("p", "small mt-8 chat-pre", delivery.note));
    if (delivery.link && /^https?:\/\//i.test(delivery.link)) {
      const link = el("a", "small mt-8 chat-link");
      link.append(window.icon("link"), " " + delivery.link);
      link.href = delivery.link;
      link.target = "_blank";
      link.rel = "noopener noreferrer nofollow";
      body.appendChild(link);
    }
    if (delivery.file) {
      const box = fileBox(delivery.file);
      box.classList.add("mt-8");
      body.appendChild(box);
    }
    const open = el("a", "btn btn-outline btn-sm btn-block mt-16", "계약 화면에서 확인하기");
    open.href = delivery.url;
    body.appendChild(open);
    return node;
  }

  function render(message) {
    if (rendered.has(message.id)) return;
    rendered.add(message.id);
    lastId = Math.max(lastId, message.id);
    if (message.date !== lastDate) {
      list.appendChild(el("div", "system-note", message.date));
      lastDate = message.date;
    }
    if (message.type === "SYSTEM") {
      list.appendChild(el("div", "system-note chat-wrap", message.body));
      return;
    }
    const center = message.type === "CONTRACT";
    const wrap = el("div", "msg" + (message.mine ? " me" : "") + (center ? " msg-center" : ""));
    if (message.type === "TEXT") wrap.appendChild(bubble(message.body, message.masked));
    else if (message.type === "FILE") wrap.appendChild(fileBox(message.file));
    else if (message.type === "QUOTE") wrap.appendChild(quoteCard(message.quote));
    else if (message.type === "CONTRACT") wrap.appendChild(contractCard(message.contract));
    else if (message.type === "DELIVERY") wrap.appendChild(deliveryCard(message.delivery));
    wrap.appendChild(el("span", "msg-time", message.time));
    list.appendChild(wrap);
  }

  function markRead() {
    if (stopped || lastId <= lastReadSent || document.visibilityState !== "visible") return;
    lastReadSent = lastId;
    api.post(`/api/chat/rooms/${roomId}/read`, { lastMessageId: lastId }).catch(() => {});
  }

  // 백그라운드 가져오기는 api.js를 거치지 않는다. 로그인이 풀려도 화면을 옮기지 않아 쓰던 글이 남고, 실패는 한 번만 알린다.
  async function fetchMessages(after) {
    let response;
    try {
      response = await fetch(`/api/chat/rooms/${roomId}/messages?after=${after}`, { headers: { Accept: "application/json" } });
    } catch (e) {
      return { error: "서버에 연결할 수 없습니다. 네트워크를 확인해 주세요.", fatal: false };
    }
    if (response.status === 401) return { error: "로그인이 풀렸습니다. 쓰던 글은 그대로 두었으니 새 창에서 로그인한 뒤 이 화면을 새로 고쳐 주세요.", fatal: true, login: true };
    if (response.status === 404) return { error: "대화방을 볼 수 없습니다.", fatal: true };
    const json = response.headers.get("content-type")?.includes("application/json") ? await response.json().catch(() => null) : null;
    if (!json || json.success !== true) return { error: json?.message || `메시지를 가져오지 못했습니다. (${response.status})`, fatal: false };
    return { messages: json.data };
  }

  function stop(result) {
    stopped = true;
    clearInterval(timer);
    const notice = el("div", "alert alert-danger chat-wrap", result.error + " ");
    notice.setAttribute("role", "alert");
    if (result.login) {
      const link = el("a", null, "로그인");
      link.href = "/login?next=" + encodeURIComponent(location.pathname);
      link.target = "_blank";
      link.rel = "noopener";
      notice.appendChild(link);
    }
    // 상대가 탈퇴했으면 입력 칸 대신 안내 칸(.chat-closed)이 있다. 어느 쪽이든 보이는 자리에 넣는다.
    const anchor = form || room.querySelector(".chat-closed");
    if (anchor) anchor.parentNode.insertBefore(notice, anchor);
    else room.appendChild(notice);
    lockSend();
  }

  // 멈춘 뒤에 보내면 api.js가 401에서 로그인 화면으로 옮겨 쓰던 글이 사라진다. 보내기와 파일 첨부를 막아 둔다.
  function lockSend() {
    if (sendButton) sendButton.disabled = true;
    if (fileInput) fileInput.disabled = true;
    // 견적 보내기 창의 버튼과 견적 카드의 수락·거절도 같다.
    document.querySelectorAll("#quote-form [type=submit], [data-quote-action]").forEach((b) => { b.disabled = true; });
  }

  async function load(full) {
    if (stopped) return;
    if (loading) {
      if (wantBottom) bottomNext = true;
      pending = full || pending === "full" ? "full" : "poll";
      return;
    }
    loading = true;
    try {
      const result = await fetchMessages(full ? 0 : lastId);
      if (result.error) {
        if (result.fatal) stop(result);
        else if (!failing) api.showError(result.error);
        failing = true;
      } else {
        failing = false;
        const messages = result.messages;
        const stay = full || wantBottom || atBottom();
        wantBottom = bottomNext;
        bottomNext = false;
        if (full) {
          list.replaceChildren();
          rendered = new Set();
          lastDate = null;
        }
        if (!full && messages.some((m) => !["TEXT", "FILE"].includes(m.type))) {
          pending = "full";
        } else {
          messages.forEach(render);
          if (stay) toBottom();
          markRead();
          // 한 번에 300개까지만 온다. 남은 것이 있으면 바로 이어서 가져온다.
          if (!full && messages.length >= 300 && pending !== "full") pending = "poll";
        }
      }
    } finally {
      loading = false;
    }
    const next = pending;
    pending = null;
    if (next) await load(next === "full");
  }

  // 보낸 메시지는 응답으로 그리지 않는다. 커서(lastId)를 보낸 메시지 번호로 옮기면 그 사이에 온 상대 메시지를 건너뛰므로,
  // 기존 커서부터 다시 가져와 상대 메시지와 내 메시지를 번호 순서대로 그린다.
  async function afterSend() {
    wantBottom = true;
    await load(false);
  }

  async function sendText() {
    if (stopped) return;
    const raw = text.value;
    const body = raw.trim();
    if (!body || sendButton.disabled) return;
    await api.busy(sendButton, async () => {
      await api.post(`/api/chat/rooms/${roomId}/messages`, { body });
      if (text.value === raw) {
        text.value = ""; // 보내는 동안 더 쓴 글은 지우지 않는다
        fitText();
      }
      await afterSend();
    });
    // 보낸 뒤 가져오기(afterSend)에서 멈췄으면 busy의 finally가 버튼을 다시 켰으므로 다시 막는다.
    if (stopped) lockSend();
  }

  form?.addEventListener("submit", (e) => {
    e.preventDefault();
    sendText();
  });
  // 입력칸 높이를 내용에 맞추고(최대 120px) 비우면 원래 높이로 돌린다.
  function fitText() {
    if (!text) return;
    // PC는 입력칸 높이를 건드리지 않는다. 좁은 화면이나 터치 기기에서만 내용에 맞춘다.
    if (!fitMedia.matches) { text.style.height = ""; return; }
    if (!text.value) { text.style.height = ""; return; }
    if (!baseHeight) baseHeight = text.offsetHeight;
    text.style.height = "auto";
    // 테두리만큼(offsetHeight - clientHeight)을 더해야 안쪽 스크롤이 생기지 않는다.
    text.style.height = Math.min(Math.max(text.scrollHeight + (text.offsetHeight - text.clientHeight), baseHeight), 120) + "px";
  }
  const fitMedia = window.matchMedia("(max-width: 960px), (pointer: coarse)");
  let baseHeight = 0;
  text?.addEventListener("input", fitText);
  // PC는 Enter로 보내고 Shift+Enter로 줄을 바꾼다. 한글을 조합하는 중의 Enter는 보내지 않는다.
  // 터치 기기는 Enter가 줄바꿈이고 보내기 버튼으로 보낸다.
  const touch = window.matchMedia("(pointer: coarse)");
  text?.addEventListener("keydown", (e) => {
    if (e.key === "Enter" && !touch.matches && !e.shiftKey && !e.isComposing && e.keyCode !== 229) {
      e.preventDefault();
      sendText();
    }
  });

  fileInput?.addEventListener("change", async () => {
    const file = fileInput.files[0];
    fileInput.value = "";
    if (!file || stopped) return;
    if (file.size > MAX_FILE) {
      api.showError("파일은 100MB까지 보낼 수 있습니다.");
      return;
    }
    await api.busy(sendButton, async () => {
      const data = new FormData();
      data.append("file", file);
      data.append("purpose", "CHAT");
      const stored = await api.upload("/api/files", data);
      await api.post(`/api/chat/rooms/${roomId}/messages`, { fileId: stored.id });
      await afterSend();
    });
    if (stopped) lockSend();
  });

  list.addEventListener("click", (e) => {
    const button = e.target.closest("[data-quote-action]");
    if (!button) return;
    const accept = button.dataset.quoteAction === "accept";
    if (accept && !confirm("견적을 수락하면 이 내용으로 계약서가 만들어집니다. 수락할까요?")) return;
    api.busy(button, async () => {
      const result = await api.post(`/api/quotes/${button.dataset.quoteId}/${button.dataset.quoteAction}`);
      if (accept && result?.url) {
        location.href = result.url;
        await new Promise(() => {});
      }
      await load(true);
    });
  });

  // 견적 보내기처럼 이 화면의 다른 스크립트가 대화를 바꾸면 이 이벤트로 바로 다시 그린다.
  document.addEventListener("chat:refresh", () => load(true));
  document.addEventListener("visibilitychange", () => {
    if (document.visibilityState === "visible") load(false);
  });
  timer = setInterval(() => {
    if (document.visibilityState === "visible") load(false);
  }, 3000);
  load(true);
});
