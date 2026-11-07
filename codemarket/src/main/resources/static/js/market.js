/* 마켓 목록(M01). 필터를 바꾸면 바로 다시 검색한다. 조회만 하므로 api.js를 쓰지 않고 GET 폼을 보낸다. */
document.addEventListener("DOMContentLoaded", () => {
  const form = document.getElementById("market-filters");
  if (!form) return;

  // 빈 가격 칸은 주소에 남기지 않는다.
  const send = () => {
    form.querySelectorAll('input[type="number"]').forEach((input) => { input.disabled = input.value === ""; });
    form.submit();
  };

  form.querySelectorAll('input[type="checkbox"]').forEach((box) => box.addEventListener("change", send));
  form.addEventListener("submit", (e) => { e.preventDefault(); send(); });

  document.querySelectorAll("[data-max-price]").forEach((chip) => chip.addEventListener("click", () => {
    form.elements.minPrice.value = "";
    form.elements.maxPrice.value = chip.dataset.maxPrice;
    send();
  }));

  document.querySelectorAll("[data-sort]").forEach((button) => button.addEventListener("click", () => {
    form.elements.sort.value = button.dataset.sort;
    send();
  }));

  document.querySelector("[data-filter-toggle]")?.addEventListener("click", () => {
    form.closest(".market-filters").classList.toggle("open");
  });
});
