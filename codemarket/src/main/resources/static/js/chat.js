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
    box.appendChild(el("span", "file-icon", "📄"));
    const info = el("div", "file-info");
    info.appendChild(el("b", "chat-wrap", file.name));
    info.appendChild(el("div", "xs subtle", file.size));
    box.appendChild(info);
    const link = el("a", "btn btn-ghost btn-sm", "받기");
    link.href = file.url;
    box.appendChild(link);
    return box;
  }

  function card(kind, title) {
    const node = el("div", "system-card");
    node.appendChild(el("div", "system-card-head " + kind, title));
    const body = el("div", "system-card-body");
    node.appendChild(body);
    return [node, body];
  }

  function quoteCard(quote) {
    const [node, body] = card("quote", "📋 견적 카드");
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
    const [node, body] = card("quote", "📄 계약서");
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
    const [node, body] = card("delivery", `📦 납품 · 마일스톤 ${delivery.seq}`);
    const head = el("div", "row-between");
    head.appendChild(el("b", "chat-wrap", delivery.milestoneTitle));
    head.appendChild(el("span", "price", won(delivery.amount)));
    body.appendChild(head);
    if (delivery.note) body.appendChild(el("p", "small mt-8 chat-pre", delivery.note));
    if (delivery.link && /^https?:\/\//i.test(delivery.link)) {
      const link = el("a", "small mt-8 chat-link", "🔗 " + delivery.link);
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
    if (lastId <= lastReadSent || document.visibilityState !== "visible") return;
    lastReadSent = lastId;
    api.post(`/api/chat/rooms/${roomId}/read`, { lastMessageId: lastId }).catch(() => {});
  }

  async function load(full) {
    if (loading) return;
    loading = true;
    let reload = false;
    try {
      const messages = await api.get(`/api/chat/rooms/${roomId}/messages?after=${full ? 0 : lastId}`);
      const stay = full || atBottom();
      if (full) {
        list.replaceChildren();
        rendered = new Set();
        lastDate = null;
      }
      reload = !full && messages.some((m) => !["TEXT", "FILE"].includes(m.type));
      if (!reload) {
        messages.forEach(render);
        if (stay) toBottom();
        markRead();
      }
    } catch (e) {
      // 실패 메시지는 api.js가 이미 보였다. 다음 차례에 다시 가져온다.
    } finally {
      loading = false;
    }
    if (reload) await load(true);
  }

  function showSent(message) {
    render(message);
    toBottom();
  }

  async function sendText() {
    const body = text.value.trim();
    if (!body || sendButton.disabled) return;
    await api.busy(sendButton, async () => {
      showSent(await api.post(`/api/chat/rooms/${roomId}/messages`, { body }));
      text.value = "";
    });
  }

  form?.addEventListener("submit", (e) => {
    e.preventDefault();
    sendText();
  });
  // Enter로 보내고 Shift+Enter로 줄을 바꾼다. 한글을 조합하는 중의 Enter는 보내지 않는다.
  text?.addEventListener("keydown", (e) => {
    if (e.key === "Enter" && !e.shiftKey && !e.isComposing) {
      e.preventDefault();
      sendText();
    }
  });

  fileInput?.addEventListener("change", async () => {
    const file = fileInput.files[0];
    fileInput.value = "";
    if (!file) return;
    if (file.size > MAX_FILE) {
      api.showError("파일은 100MB까지 보낼 수 있습니다.");
      return;
    }
    await api.busy(sendButton, async () => {
      const data = new FormData();
      data.append("file", file);
      data.append("purpose", "CHAT");
      const stored = await api.upload("/api/files", data);
      showSent(await api.post(`/api/chat/rooms/${roomId}/messages`, { fileId: stored.id }));
    });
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
  setInterval(() => {
    if (document.visibilityState === "visible") load(false);
  }, 3000);
  load(true);
});
