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

  // 고른 등급이 무료면 버튼 글을 "무료로 받기"로 바꾼다(로그인 링크도 같다). 환불 안내는 유료일 때만 보인다.
  const tierInputs = document.querySelectorAll('input[name="license"]');
  const syncFree = () => {
    const free = document.querySelector('input[name="license"]:checked')?.closest("[data-free]")?.dataset.free === "true";
    document.querySelectorAll("#buy-box [data-label-paid]").forEach((el) => {
      el.textContent = free ? el.dataset.labelFree : el.dataset.labelPaid;
    });
    const buy = document.querySelector("[data-buy]");
    if (buy) {
      if (free) buy.dataset.freeClaim = "true"; else delete buy.dataset.freeClaim;
    }
    const note = document.querySelector("[data-refund-note]");
    if (note) note.closest(".alert").hidden = free;
  };
  tierInputs.forEach((input) => input.addEventListener("change", syncFree));
  syncFree();

  // 유료는 결제 전 주문을 만들고 결제 화면으로 간다(같은 등급의 결제 전 주문이 있으면 서버가 다시 쓴다).
  // 무료는 결제 화면 없이 바로 받고 구매 내역으로 간다. 서버는 0원이 아닌 등급이면 거절한다.
  document.querySelector("[data-buy]")?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    const tier = document.querySelector('input[name="license"]:checked');
    if (!tier) {
      api.showError("라이선스를 선택해 주세요.");
      return;
    }
    if (e.currentTarget.dataset.freeClaim === "true") {
      await api.post("/api/orders/free", { licenseTierId: Number(tier.value) });
      location.href = "/me?free#purchases";
      return;
    }
    const order = await api.post("/api/orders", { licenseTierId: Number(tier.value) });
    location.href = `/checkout/${order.id}`;
  }));
});
