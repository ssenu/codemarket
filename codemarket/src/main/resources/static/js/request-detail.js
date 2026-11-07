/* 요청 상세. 판매자의 제안 보내기, 의뢰인의 제안 고르기(채팅방으로 옮겨 감)와 요청 마감. */
document.addEventListener("DOMContentLoaded", () => {
  const root = document.getElementById("request");
  if (!root) return;
  const requestId = root.dataset.requestId;

  async function reload() {
    location.reload();
    await new Promise(() => {});
  }

  const form = document.getElementById("proposal-form");
  form?.addEventListener("submit", (e) => {
    e.preventDefault();
    api.busy(form.querySelector("[type=submit]"), async () => {
      const price = document.getElementById("proposal-price").value.trim();
      await api.post(`/api/outsourcing/requests/${requestId}/proposals`, {
        price: price === "" ? null : Number(price),
        message: document.getElementById("proposal-message").value,
      });
      await reload();
    });
  });

  document.querySelectorAll("[data-select-proposal]").forEach((button) => {
    button.addEventListener("click", () => api.busy(button, async () => {
      const room = await api.post(`/api/proposals/${button.dataset.proposalId}/select`);
      location.href = room.url;
      await new Promise(() => {});
    }));
  });

  document.querySelector("[data-close-request]")?.addEventListener("click", (e) => {
    if (!confirm("요청을 마감할까요? 새 제안을 받지 않습니다. 이미 시작한 대화와 계약은 그대로 이어집니다.")) return;
    api.busy(e.currentTarget, async () => {
      await api.post(`/api/outsourcing/requests/${requestId}/close`);
      await reload();
    });
  });
});
