/* 모든 /api 호출은 이 파일을 거친다. CSRF 토큰, 로그인 만료, 오류 표시를 한곳에서 처리한다.
   사용 예: const data = await api.post("/api/orders", { licenseTierId: 1 });
   실패하면 화면에 메시지를 표시하고 Error를 던진다. */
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

  async function send(method, url, options = {}) {
    const headers = { Accept: "application/json", ...options.headers };
    const token = meta("_csrf");
    if (token && method !== "GET") headers[meta("_csrf_header")] = token;

    let response;
    try {
      response = await fetch(url, { method, headers, body: options.body });
    } catch (e) {
      showError("서버에 연결할 수 없습니다. 네트워크를 확인해 주세요.");
      throw e;
    }

    const isJson = (response.headers.get("content-type") || "").includes("application/json");
    if (response.status === 401 || !isJson) {
      location.href = "/login";
      throw new Error("로그인이 필요합니다.");
    }
    const json = await response.json();
    if (!json.success) {
      showError(json.message);
      throw new Error(json.message);
    }
    return json.data;
  }

  function withJson(method, url, body) {
    return send(method, url, {
      headers: { "Content-Type": "application/json" },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  }

  return {
    get: (url) => send("GET", url),
    post: (url, body) => withJson("POST", url, body),
    patch: (url, body) => withJson("PATCH", url, body),
    delete: (url, body) => withJson("DELETE", url, body),
    upload: (url, formData) => send("POST", url, { body: formData }),
    showError,
  };
})();
