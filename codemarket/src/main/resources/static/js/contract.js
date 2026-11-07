/* 계약(O04). 계약서 동의, 결제(확인 창), 취소. 성공하면 화면을 다시 불러 바뀐 상태를 보인다. */
document.addEventListener("DOMContentLoaded", () => {
  const root = document.getElementById("contract");
  if (!root) return;
  const contractId = root.dataset.contractId;
  const questions = {
    cancel: "결제 전 계약을 취소할까요? 되돌릴 수 없고, 다시 계약하려면 제작자가 새 견적을 보내야 합니다.",
  };

  document.addEventListener("click", (e) => {
    const button = e.target.closest("[data-contract-action]");
    if (!button) return;
    const action = button.dataset.contractAction;
    if (questions[action] && !confirm(questions[action])) return;
    api.busy(button, async () => {
      await api.post(`/api/contracts/${contractId}/${action}`);
      location.reload();
      await new Promise(() => {});
    });
  });
});
