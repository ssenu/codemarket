/* 외주 요청서(O02 요청 작성). 지정 요청이면 채팅방으로, 공개 요청이면 요청 상세로 옮겨 간다. */
document.addEventListener("DOMContentLoaded", () => {
  const form = document.getElementById("request-form");
  if (!form) return;

  const value = (id) => document.getElementById(id).value;
  const amount = (id) => (value(id).trim() === "" ? null : Number(value(id)));
  const idOf = (name) => (form.dataset[name] ? Number(form.dataset[name]) : null);

  form.addEventListener("submit", (e) => {
    e.preventDefault();
    api.busy(form.querySelector("[type=submit]"), async () => {
      const platform = form.querySelector('input[name="platform"]:checked');
      const created = await api.post("/api/outsourcing/requests", {
        title: value("title"),
        body: value("body"),
        platform: platform ? platform.value : null,
        budgetMin: amount("budget-min"),
        budgetMax: amount("budget-max"),
        dueDate: value("due-date") || null,
        targetSellerId: idOf("targetSellerId"),
        aiEstimateId: idOf("estimateId"),
      });
      location.href = created.url;
      // 옮겨 가는 동안 버튼을 막아 둔다. 두 번 눌러 요청이 둘 생기지 않게 한다.
      await new Promise(() => {});
    });
  });
});
