/* 상품 상세(M02). 스크린샷 넘기기와 구매하기. */
document.addEventListener("DOMContentLoaded", () => {
  const main = document.getElementById("gallery-main");
  const thumbs = document.querySelectorAll("[data-gallery-src]");
  thumbs.forEach((thumb) => {
    thumb.addEventListener("click", () => {
      if (main) main.src = thumb.dataset.gallerySrc;
      thumbs.forEach((other) => other.classList.toggle("active", other === thumb));
    });
  });

  // 결제 전 주문을 만들고 결제 화면으로 간다. 같은 등급의 결제 전 주문이 있으면 서버가 다시 쓴다.
  document.querySelector("[data-buy]")?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    const tier = document.querySelector('input[name="license"]:checked');
    if (!tier) {
      api.showError("라이선스를 선택해 주세요.");
      return;
    }
    const order = await api.post("/api/orders", { licenseTierId: Number(tier.value) });
    location.href = `/checkout/${order.id}`;
  }));
});
