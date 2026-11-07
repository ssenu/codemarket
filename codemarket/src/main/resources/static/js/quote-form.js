/* 채팅(O03)의 "견적 보내기"(제작자). 단계(마일스톤) 금액의 합이 총액이다. 보낸 뒤에는 chat.js에 알려 대화를 바로 다시 그린다. */
document.addEventListener("DOMContentLoaded", () => {
  const form = document.getElementById("quote-form");
  if (!form) return;
  const roomId = document.getElementById("chat-room").dataset.roomId;
  const items = document.getElementById("quote-items");
  const template = document.getElementById("quote-item-template");
  const totalBox = document.getElementById("quote-total");
  const addButton = document.getElementById("quote-add");
  const MAX = 10;

  const rows = () => [...items.querySelectorAll(".quote-item")];
  const field = (row, name) => row.querySelector(`[data-field="${name}"]`).value.trim();
  const amount = (row) => (field(row, "amount") === "" ? null : Number(field(row, "amount")));
  const total = () => rows().reduce((sum, row) => sum + (amount(row) || 0), 0);

  function refresh() {
    totalBox.textContent = "₩" + total().toLocaleString("ko-KR");
    addButton.disabled = rows().length >= MAX;
    rows().forEach((row) => { row.querySelector("[data-remove]").disabled = rows().length === 1; });
  }

  function add() {
    items.appendChild(template.content.cloneNode(true));
    refresh();
  }

  addButton.addEventListener("click", add);
  items.addEventListener("click", (e) => {
    const remove = e.target.closest("[data-remove]");
    if (remove && rows().length > 1) {
      remove.closest(".quote-item").remove();
      refresh();
    }
  });
  items.addEventListener("input", refresh);
  add();

  form.addEventListener("submit", (e) => {
    e.preventDefault();
    api.busy(form.querySelector("[type=submit]"), async () => {
      await api.post(`/api/chat/rooms/${roomId}/quotes`, {
        total: total(),
        revisionLimit: Number(document.getElementById("quote-revisions").value || 0),
        deliverables: document.getElementById("quote-deliverables").value,
        milestones: rows().map((row) => ({
          title: field(row, "title"),
          description: field(row, "description") || null,
          amount: amount(row),
          dueDate: field(row, "dueDate") || null,
        })),
      });
      form.closest(".modal-backdrop").classList.remove("open");
      form.reset();
      items.replaceChildren();
      add();
      document.dispatchEvent(new CustomEvent("chat:refresh"));
    });
  });
});
