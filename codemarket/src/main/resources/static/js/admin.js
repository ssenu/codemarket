/* 관리자 화면(X01). 탭 전환은 app.js의 [data-tabs]가 맡고, 여기서는 왼쪽 메뉴와 탭을 맞추고 승인·반려 API를 부른다.
   API를 부르는 버튼은 api.busy로 감싸고, 확인 창은 그 밖에서 띄운다. 성공하면 같은 주소를 다시 읽는다. */
(function () {
  const nav = document.querySelector("[data-admin-nav]");

  function showTab(name) {
    const tab = document.querySelector(`.tab[data-tab="${CSS.escape(name)}"]`);
    if (!tab) return;
    tab.click();
    nav?.querySelectorAll("[data-admin-tab]").forEach((a) => a.classList.toggle("active", a.dataset.adminTab === name));
  }

  document.querySelectorAll(".tab[data-tab]").forEach((tab) => tab.addEventListener("click", () => {
    nav?.querySelectorAll("[data-admin-tab]").forEach((a) => a.classList.toggle("active", a.dataset.adminTab === tab.dataset.tab));
  }));
  window.addEventListener("hashchange", () => showTab(location.hash.slice(1)));
  if (location.hash) showTab(location.hash.slice(1));

  document.querySelectorAll("[data-approve]").forEach((button) => button.addEventListener("click", () => {
    if (!confirm(`'${button.dataset.title}' 상품을 승인할까요? 승인하면 바로 공개됩니다.`)) return;
    api.busy(button, async () => {
      await api.post(`/api/admin/products/${button.dataset.approve}/approve`);
      location.reload();
    });
  }));

  const modal = document.getElementById("reject-modal");
  const reason = document.getElementById("rj-reason");
  let rejectId = null;

  document.querySelectorAll("[data-reject]").forEach((button) => button.addEventListener("click", () => {
    rejectId = button.dataset.reject;
    modal.querySelector("[data-reject-title]").textContent = button.dataset.title;
    reason.value = "";
    setTimeout(() => reason.focus(), 0);
  }));

  modal?.querySelector("[data-reject-submit]")?.addEventListener("click", (e) => {
    if (!reason.value.trim()) {
      api.showError("반려 사유를 입력해 주세요.");
      reason.focus();
      return;
    }
    api.busy(e.currentTarget, async () => {
      await api.post(`/api/admin/products/${rejectId}/reject`, { reason: reason.value.trim() });
      location.reload();
    });
  });
})();
