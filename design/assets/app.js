/* Codemarket mockup helpers
   - 공통 GNB/푸터 주입:  <header id="gnb" data-active="market"></header>  <footer id="footer"></footer>
     data-active: home | market | outsourcing | creators | ai
   - 탭: [data-tabs] 안의 .tab[data-tab="x"] ↔ .tab-panel[data-panel="x"]
   - 모달: [data-modal-open="id"] → #id.modal-backdrop,  [data-modal-close]
   - 칩 토글: .chip[data-toggle]  /  세그먼트: .seg button
   - 갤러리: .gallery-thumbs > div  (data-th="th-2" → .gallery-main 클래스 교체)
*/
(function () {
  const SERVICE = "Codemarket";

  // ---- Theme (run early) ----
  const saved = localStorage.getItem("cm-theme");
  if (saved) document.documentElement.setAttribute("data-theme", saved);

  function gnb(active) {
    const a = (k) => (active === k ? " active" : "");
    return `
    <div class="container gnb-inner">
      <button class="icon-btn menu-toggle" aria-label="메뉴 열기" data-menu-toggle>☰</button>
      <a href="index.html" class="logo"><span class="logo-mark">&lt;/&gt;</span>${SERVICE}</a>
      <nav class="gnb-menu" aria-label="주 메뉴">
        <a href="market.html" class="${a("market")}">마켓</a>
        <a href="outsourcing.html" class="${a("outsourcing")}">외주</a>
        <a href="creator.html" class="${a("creators")}">제작자</a>
        <a href="ai-estimate.html" class="ai${a("ai")}">✦ AI 견적</a>
      </nav>
      <form class="gnb-search" role="search" onsubmit="location.href='market.html';return false;">
        <input type="search" placeholder="소프트웨어, 제작자 검색" aria-label="검색">
      </form>
      <div class="gnb-actions">
        <button class="icon-btn" aria-label="다크 모드 전환" data-theme-toggle>◐</button>
        <a href="chat.html" class="icon-btn" aria-label="채팅">💬<span class="dot"></span></a>
        <div class="dropdown">
          <button class="icon-btn" aria-label="알림" data-dropdown>🔔<span class="dot"></span></button>
          <div class="dropdown-menu" style="min-width:300px">
            <div class="xs bold" style="padding:8px 12px">알림</div>
            <a href="chat.html"><b>박지훈</b>님이 견적 카드를 보냈습니다<div class="xs subtle">5분 전</div></a>
            <a href="product-issues.html">이슈 <b>#42</b>가 <span class="badge badge-success">해결됨</span>으로 변경<div class="xs subtle">1시간 전</div></a>
            <a href="contract.html">마일스톤 2 승인 기한이 <b>3일</b> 남았습니다<div class="xs subtle">어제</div></a>
          </div>
        </div>
        <div class="dropdown">
          <button class="icon-btn" aria-label="내 정보" data-dropdown><span class="avatar avatar-sm">김</span></button>
          <div class="dropdown-menu">
            <div style="padding:8px 12px"><b>김민준</b><div class="xs subtle">minjun@example.com</div></div>
            <hr>
            <a href="mypage.html">구매 내역 · 라이선스</a>
            <a href="mypage.html#outsourcing">내 외주</a>
            <a href="chat.html">채팅</a>
            <a href="mypage.html#issues">내 이슈</a>
            <hr>
            <a href="seller-dashboard.html"><b>판매자 센터</b></a>
            <a href="admin.html" class="subtle">관리자 (운영자 전용)</a>
            <hr>
            <a href="auth.html">로그아웃</a>
          </div>
        </div>
      </div>
    </div>`;
  }

  function footer() {
    return `
    <div class="container">
      <div class="footer-grid">
        <div>
          <a href="index.html" class="logo mb-8"><span class="logo-mark">&lt;/&gt;</span>${SERVICE}</a>
          <p class="mt-8">소프트웨어를 사고, 팔고, 맡기는 가장 안전한 방법.</p>
        </div>
        <div><h4>서비스</h4><ul><li><a href="market.html">마켓</a></li><li><a href="outsourcing.html">외주</a></li><li><a href="ai-estimate.html">AI 견적</a></li></ul></div>
        <div><h4>판매자</h4><ul><li><a href="seller-dashboard.html">판매자 센터</a></li><li><a href="seller-product-edit.html">상품 등록</a></li><li><a href="seller-settlement.html">정산</a></li></ul></div>
        <div><h4>고객지원</h4><ul><li>이용약관</li><li><b>개인정보처리방침</b></li><li>안전거래 정책</li><li>환불 정책</li></ul></div>
      </div>
      <p class="biz">(주)코드마켓(가칭) · 대표 홍길동 · 사업자등록번호 000-00-00000 · 통신판매업신고 제0000-서울-0000호<br>
      ${SERVICE}는 통신판매중개자로서 거래 당사자가 아니며, 판매자가 등록한 상품 정보 및 거래에 대한 책임은 판매자에게 있습니다.<br>
      © 2026 ${SERVICE}. 본 페이지는 디자인 시안입니다.</p>
    </div>`;
  }

  document.addEventListener("DOMContentLoaded", () => {
    const h = document.getElementById("gnb");
    if (h) { h.classList.add("gnb"); h.innerHTML = gnb(h.dataset.active); }
    const f = document.getElementById("footer");
    if (f) { f.classList.add("footer"); f.innerHTML = footer(); }

    // Tabs
    document.querySelectorAll("[data-tabs]").forEach((root) => {
      const tabs = root.querySelectorAll(":scope .tab[data-tab]");
      const activate = (name) => {
        tabs.forEach((t) => t.classList.toggle("active", t.dataset.tab === name));
        root.querySelectorAll(":scope .tab-panel[data-panel]").forEach((p) =>
          p.classList.toggle("active", p.dataset.panel === name));
      };
      tabs.forEach((t) => t.addEventListener("click", () => activate(t.dataset.tab)));
      const hash = location.hash.slice(1);
      if (hash && root.querySelector(`.tab[data-tab="${hash}"]`)) activate(hash);
    });

    document.addEventListener("click", (e) => {
      const t = e.target;
      // Theme
      if (t.closest("[data-theme-toggle]")) {
        const cur = document.documentElement.getAttribute("data-theme") === "dark" ? "light" : "dark";
        document.documentElement.setAttribute("data-theme", cur);
        localStorage.setItem("cm-theme", cur);
      }
      // Mobile menu
      if (t.closest("[data-menu-toggle]")) document.getElementById("gnb")?.classList.toggle("menu-open");
      // Dropdown
      const dd = t.closest("[data-dropdown]");
      document.querySelectorAll(".dropdown.open").forEach((d) => {
        if (!dd || d !== dd.parentElement) d.classList.remove("open");
      });
      if (dd) dd.parentElement.classList.toggle("open");
      // Modal
      const mo = t.closest("[data-modal-open]");
      if (mo) { e.preventDefault(); document.getElementById(mo.dataset.modalOpen)?.classList.add("open"); }
      if (t.closest("[data-modal-close]") || t.classList.contains("modal-backdrop"))
        t.closest(".modal-backdrop")?.classList.remove("open");
      // Chips
      const chip = t.closest(".chip[data-toggle]");
      if (chip) chip.classList.toggle("active");
      // Segments
      const sb = t.closest(".seg button");
      if (sb) sb.parentElement.querySelectorAll("button").forEach((b) => b.classList.toggle("active", b === sb));
      // Gallery
      const th = t.closest(".gallery-thumbs > div");
      if (th) {
        th.parentElement.querySelectorAll("div").forEach((d) => d.classList.toggle("active", d === th));
        const main = th.closest(".gallery")?.querySelector(".gallery-main");
        if (main && th.dataset.th) main.className = "gallery-main " + th.dataset.th;
      }
    });
    document.addEventListener("keydown", (e) => {
      if (e.key === "Escape") document.querySelectorAll(".modal-backdrop.open").forEach((m) => m.classList.remove("open"));
    });
  });
})();
