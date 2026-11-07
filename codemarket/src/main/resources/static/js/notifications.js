/* 알림 목록(🔔). 누르면 읽은 것으로 남기고 알림의 화면으로 옮겨 간다. "모두 읽음"은 목록을 다시 불러온다. */
document.addEventListener("DOMContentLoaded", () => {
  document.querySelectorAll("[data-notification-id]").forEach((item) => {
    item.addEventListener("click", (e) => {
      if (e.ctrlKey || e.metaKey || e.shiftKey || e.button !== 0) return;
      e.preventDefault();
      api.busy(null, async () => {
        const opened = await api.post(`/api/notifications/${item.dataset.notificationId}/read`);
        // 알림 주소는 서버가 만든 사이트 안 주소다. 혹시 모를 바깥 주소는 따라가지 않는다.
        // "//host"와 "/\host"는 브라우저가 다른 사이트 주소로 읽으므로 / 다음에 / 나 \가 오면 막는다.
        location.href = /^\/(?![\/\\])/.test(opened.link) ? opened.link : "/";
      });
    });
  });

  document.querySelector("[data-read-all]")?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    await api.post("/api/notifications/read-all");
    location.reload();
    await new Promise(() => {});
  }));
});
