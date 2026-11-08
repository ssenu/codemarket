/* 알림 목록(🔔). 누르면 읽은 것으로 남기고 알림의 화면으로 옮겨 간다. "모두 읽음"은 목록을 다시 불러온다. */
function internalPath(link) {
  try {
    const url = new URL(link, location.origin);
    return url.origin === location.origin ? url.pathname + url.search + url.hash : "/home";
  } catch (e) {
    return "/home";
  }
}

document.addEventListener("DOMContentLoaded", () => {
  document.querySelectorAll("[data-notification-id]").forEach((item) => {
    item.addEventListener("click", (e) => {
      if (e.ctrlKey || e.metaKey || e.shiftKey || e.button !== 0) return;
      e.preventDefault();
      api.busy(null, async () => {
        const opened = await api.post(`/api/notifications/${item.dataset.notificationId}/read`);
        // 알림 주소는 서버가 만든 사이트 안 주소다. 혹시 모를 바깥 주소는 따라가지 않는다.
        // 브라우저가 읽는 방식 그대로 풀어(탭·줄바꿈은 지워지고 "\"는 "/"로 읽힌다) 우리 사이트일 때만 따라간다.
        location.href = internalPath(opened.link);
      });
    });
  });

  document.querySelector("[data-read-all]")?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    await api.post("/api/notifications/read-all");
    location.reload();
    await new Promise(() => {});
  }));
});
