/* 결제(M04). 환불 제한 고지에 동의해야 결제한다. 결제가 끝나면 구매 내역으로 간다. */
document.addEventListener("DOMContentLoaded", () => {
  const button = document.querySelector("[data-pay]");
  if (!button) return;
  button.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    if (!document.getElementById("refund-agree").checked) {
      api.showError("환불 안내를 확인하고 동의해 주세요.");
      return;
    }
    await api.post(`/api/orders/${button.dataset.orderId}/pay`, { refundPolicyAgreed: true });
    location.href = "/me?paid#purchases";
  }));
});
