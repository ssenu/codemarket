/* 모든 /api 호출은 이 파일을 거친다. CSRF 토큰, 로그인 만료, 오류 표시를 한곳에서 처리한다.
   사용 예: const data = await api.post("/api/orders", { licenseTierId: 1 });
   실패하면 화면에 메시지를 표시하고 Error를 던진다.
   버튼 처리: api.busy(button, async () => { await api.post(...); 다음 동작 });
   */
window.api = (function () {
  function meta(name) {
    return document.querySelector(`meta[name="${name}"]`)?.content;
  }

  function showError(message) {
    let box = document.getElementById("api-error");
    if (!box) {
      box = document.createElement("div");
      box.id = "api-error";
      box.className = "alert alert-danger";
      box.setAttribute("role", "alert");
      box.style.cssText = "position:fixed;left:50%;bottom:24px;transform:translateX(-50%);z-index:2000;max-width:90vw;";
      document.body.appendChild(box);
    }
    box.textContent = message;
    box.hidden = false;
    clearTimeout(box.dataset.timer);
    box.dataset.timer = setTimeout(() => { box.hidden = true; }, 5000);
  }

  /* 화면에 이미 표시한 실패. busy는 이 오류만 삼키고, 코드 버그는 콘솔에 남긴다. */
  class ApiError extends Error {}

  function fail(message) {
    showError(message);
    return new ApiError(message);
  }

  async function send(method, url, options = {}) {
    const headers = { Accept: "application/json", ...options.headers };
    const token = meta("_csrf");
    if (token && method !== "GET") headers[meta("_csrf_header")] = token;

    let response;
    try {
      response = await fetch(url, { method, headers, body: options.body });
    } catch (e) {
      throw fail("서버에 연결할 수 없습니다. 네트워크를 확인해 주세요.");
    }

    if (response.status === 401) {
      // 로그인한 뒤 지금 보던 화면으로 돌아오도록 경로를 넘긴다.
      location.href = "/login?next=" + encodeURIComponent(location.pathname + location.search + location.hash);
      throw new ApiError("로그인이 필요합니다.");
    }
    const isJson = (response.headers.get("content-type") || "").includes("application/json");
    const json = isJson ? await response.json().catch(() => null) : null;
    if (!json) throw fail(`서버 응답을 처리할 수 없습니다. (${response.status})`);
    if (json.success !== true) throw fail(json.message || `요청을 처리하지 못했습니다. (${response.status})`);
    return json.data;
  }

  function withJson(method, url, body) {
    return send(method, url, {
      headers: { "Content-Type": "application/json" },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  }

  /* 요청 중에는 버튼을 막아 중복 전송을 막는다. 실패 메시지는 send가 이미 표시했다. */
  async function busy(button, task) {
    if (button) button.disabled = true;
    try {
      return await task();
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
    } finally {
      if (button) button.disabled = false;
    }
  }

  return {
    get: (url) => send("GET", url),
    post: (url, body) => withJson("POST", url, body),
    patch: (url, body) => withJson("PATCH", url, body),
    delete: (url, body) => withJson("DELETE", url, body),
    upload: (url, formData) => send("POST", url, { body: formData }),
    showError,
    busy,
  };
})();
