/* 상품 상세(M02)와 제작자 프로필(O01)의 "문의하기". 요청 없이 판매자와의 채팅방을 열고(이미 있으면 그 방) 그리로 옮겨 간다.
   로그인하지 않았으면 api.js가 로그인 화면으로 보냈다가 이 화면으로 돌려보낸다. */
document.addEventListener("DOMContentLoaded", () => {
  document.querySelectorAll("[data-inquiry]").forEach((button) => {
    button.addEventListener("click", () => api.busy(button, async () => {
      const room = await api.post("/api/chat/rooms", {
        sellerId: Number(button.dataset.sellerId),
        productId: button.dataset.productId ? Number(button.dataset.productId) : null,
      });
      location.href = room.url;
      await new Promise(() => {});
    }));
  });
});
