/* 마켓 목록(M01). PC에서는 필터를 바꾸면 바로 다시 검색하고, 좁은 화면에서는 시트의 "결과 보기"로 보낸다. 조회만 하므로 api.js를 쓰지 않고 GET 폼을 보낸다. */
document.addEventListener("DOMContentLoaded", () => {
  const form = document.getElementById("market-filters");
  if (!form) return;

  // 빈 가격 칸은 주소에 남기지 않는다.
  const send = () => {
    form.querySelectorAll('input[type="number"]').forEach((input) => { input.disabled = input.value === ""; });
    form.submit();
  };

  // 뒤로 가기로 복원된 페이지(bfcache)에서는 send()가 끈 가격 칸이 disabled로 남으므로 다시 켠다.
  window.addEventListener("pageshow", () => {
    form.querySelectorAll('input[type="number"]').forEach((input) => { input.disabled = false; });
  });

  // 좁은 화면(필터 시트)에서는 "결과 보기"를 눌러야 보낸다. PC는 바꾸면 바로 보낸다.
  const narrow = window.matchMedia("(max-width: 960px)");
  form.querySelectorAll('input[type="checkbox"]').forEach((box) => box.addEventListener("change", () => {
    box.closest(".check-chip")?.classList.toggle("active", box.checked);
    if (!narrow.matches) send();
  }));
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
});
