/* 시안의 app.js에서 상단 메뉴와 푸터 생성 코드를 뺀 화면 동작 모음.
   - 탭: [data-tabs] 안의 .tab[data-tab="x"] ↔ .tab-panel[data-panel="x"]
   - 모달: [data-modal-open="id"] → #id.modal-backdrop, [data-modal-close]
   - 칩: .chip[data-toggle], 세그먼트: .seg button
   - 갤러리: .gallery-thumbs > div (data-th="th-2" → .gallery-main 클래스 교체)
*/
/* SVG 아이콘 도우미. 스크립트가 만드는 화면 조각에서 쓴다: window.icon("bell", "icon-sm").
   템플릿의 layout/icons 조각과 같은 마크업이고, 이름은 static/images/icons.svg의 id(i-이름)다. */
window.icon = function (name, cls) {
  const NS = "http://www.w3.org/2000/svg";
  const svg = document.createElementNS(NS, "svg");
  svg.setAttribute("class", cls ? "icon " + cls : "icon");
  svg.setAttribute("aria-hidden", "true");
  svg.setAttribute("focusable", "false");
  const use = document.createElementNS(NS, "use");
  use.setAttribute("href", "/images/icons.svg#i-" + name);
  svg.appendChild(use);
  return svg;
};

(function () {
  const saved = localStorage.getItem("cm-theme");
  if (saved) document.documentElement.setAttribute("data-theme", saved);

  // 나타나기 효과(style.css "나타나기"). <head>에서 js-reveal을 먼저 붙여 대상이 숨긴 채로 그려지게 하고(깜빡임 없음),
  // 화면에 들어오면 is-revealed를 붙인다. 동작 줄이기 설정이 켜져 있거나 IntersectionObserver가 없으면 켜지 않는다.
  const reveal = "IntersectionObserver" in window && !window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  if (reveal) document.documentElement.classList.add("js-reveal");

  // 필터 시트(style.css "필터 시트"). 좁은 화면에서 [data-sheet-toggle="id"]가 #id.sheet를 아래에서 올린다.
  // 열면 시트를 대화상자로 알리고 닫기 버튼으로 초점을 옮기며, 닫으면 연 버튼으로 초점을 돌려준다.
  let sheetOpener = null;
  function openSheet(sheet, opener) {
    if (sheet.classList.contains("sheet-open")) { closeSheets(); return; }
    closeSheets();
    sheetOpener = opener;
    sheet.classList.add("sheet-open");
    sheet.setAttribute("role", "dialog");
    sheet.setAttribute("aria-modal", "true");
    opener.setAttribute("aria-expanded", "true");
    sheet.querySelector("[data-sheet-close]")?.focus();
  }
  // restoreFocus가 false면 연 버튼으로 초점을 돌려주지 않는다(화면이 넓어지거나 되돌아오기로 닫을 때).
  function closeSheets(restoreFocus = true) {
    const open = document.querySelectorAll(".sheet.sheet-open");
    open.forEach((sheet) => {
      sheet.classList.remove("sheet-open");
      sheet.removeAttribute("role");
      sheet.removeAttribute("aria-modal");
    });
    document.querySelectorAll("[data-sheet-toggle]").forEach((b) => b.setAttribute("aria-expanded", "false"));
    if (restoreFocus && open.length && sheetOpener) sheetOpener.focus();
    sheetOpener = null;
  }
  // PC로 넓어지면 열린 시트를 닫아 대화상자 표시를 정리하고, 뒤로 가기로 돌아온 화면(bfcache)에서도 닫힌 채로 보인다.
  window.matchMedia("(max-width: 960px)").addEventListener("change", (e) => { if (!e.matches) closeSheets(false); });
  window.addEventListener("pageshow", (e) => { if (e.persisted) closeSheets(false); });

  // 헤더 검색 줄을 닫는다. 열려 있었으면 true.
  function closeSearch() {
    const gnb = document.getElementById("gnb");
    const was = Boolean(gnb?.classList.contains("search-open"));
    gnb?.classList.remove("search-open");
    document.querySelector("[data-search-toggle]")?.setAttribute("aria-expanded", "false");
    return was;
  }

  document.addEventListener("DOMContentLoaded", () => {
    // 좁은 화면: 가로로 미는 탭 줄에서 선택된 탭이 보이게 한다. 페이지 세로 스크롤은 건드리지 않는다.
    if (window.matchMedia("(max-width: 720px)").matches) {
      document.querySelectorAll(".tabs").forEach((tabs) => {
        const active = tabs.querySelector(".tab.active");
        if (!active) return;
        const left = active.offsetLeft - tabs.offsetLeft;
        const right = left + active.offsetWidth;
        if (left < tabs.scrollLeft) tabs.scrollLeft = left;
        else if (right > tabs.scrollLeft + tabs.clientWidth) tabs.scrollLeft = right - tabs.clientWidth;
      });
    }
    if (reveal) {
      // 묶음은 통째로 지켜보고, 자식에게 차례로 늦어지는 시간(--reveal-delay)을 준다.
      document.querySelectorAll("[data-reveal-stagger]").forEach((group) => {
        const gap = Number(group.dataset.revealStagger) || 70;
        Array.from(group.children).forEach((child, i) => child.style.setProperty("--reveal-delay", i * gap + "ms"));
      });
      const observer = new IntersectionObserver((entries) => {
        entries.forEach((entry) => {
          if (!entry.isIntersecting) return;
          entry.target.classList.add("is-revealed");
          observer.unobserve(entry.target);
        });
      }, { rootMargin: "0px 0px -8% 0px" });
      document.querySelectorAll("[data-reveal], [data-reveal-stagger]").forEach((el) => observer.observe(el));
    }

    const syncThemeButtons = () => {
      const dark = document.documentElement.getAttribute("data-theme") === "dark";
      document.querySelectorAll("[data-theme-toggle]").forEach((b) => b.setAttribute("aria-pressed", String(dark)));
    };
    syncThemeButtons();

    document.querySelectorAll("[data-tabs]").forEach((root) => {
      const tabs = root.querySelectorAll(":scope .tab[data-tab]");
      const activate = (name) => {
        tabs.forEach((t) => t.classList.toggle("active", t.dataset.tab === name));
        root.querySelectorAll(":scope .tab-panel[data-panel]").forEach((p) =>
          p.classList.toggle("active", p.dataset.panel === name));
      };
      tabs.forEach((t) => t.addEventListener("click", () => activate(t.dataset.tab)));
      const hash = location.hash.slice(1);
      if (hash && root.querySelector(`.tab[data-tab="${CSS.escape(hash)}"]`)) activate(hash);
    });

    // 하단 고정 바(style.css "하단 고정 바"): 대상 상자가 화면에 보이면 바를 숨기고, 바의 링크는 상자로 스크롤한다.
    // 바는 PC에서 display:none이라 hidden을 붙여도 달라지는 것이 없다. IntersectionObserver가 없으면 바를 그대로 둔다.
    // data-watch: 보이면 바를 숨길 요소(기본 data-target). data-scroll: 스크롤할 곳(기본 data-target). data-bar-focus: 초점을 줄 요소.
    document.querySelectorAll("[data-bottom-bar]").forEach((bar) => {
      const watch = document.querySelector(bar.dataset.watch || bar.dataset.target || "");
      const target = document.querySelector(bar.dataset.scroll || bar.dataset.target || "");
      if (!target) return;
      if (watch && "IntersectionObserver" in window) {
        new IntersectionObserver((entries) => {
          bar.hidden = entries[entries.length - 1].isIntersecting;
        }).observe(watch);
      }
      bar.querySelector("a")?.addEventListener("click", (e) => {
        e.preventDefault();
        const calm = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
        target.scrollIntoView({ behavior: calm ? "auto" : "smooth", block: "start" });
        const focus = (bar.dataset.barFocus && document.querySelector(bar.dataset.barFocus))
          || target.querySelector("input:not([type=hidden]), select, textarea, button, a[href]");
        focus?.focus({ preventScroll: true });
      });
    });

    // 모바일 메뉴를 닫는다. 열려 있었으면 true.
    function closeMenu() {
      const gnb = document.getElementById("gnb");
      const toggle = document.querySelector("[data-menu-toggle]");
      const was = Boolean(gnb?.classList.contains("menu-open"));
      gnb?.classList.remove("menu-open");
      toggle?.setAttribute("aria-expanded", "false");
      toggle?.setAttribute("aria-label", "메뉴 열기");
      return was;
    }

    document.addEventListener("click", (e) => {
      const t = e.target;
      if (t.closest("[data-theme-toggle]")) {
        const cur = document.documentElement.getAttribute("data-theme") === "dark" ? "light" : "dark";
        document.documentElement.setAttribute("data-theme", cur);
        localStorage.setItem("cm-theme", cur);
        syncThemeButtons();
      }
      const menuToggle = t.closest("[data-menu-toggle]");
      if (menuToggle) {
        const gnb = document.getElementById("gnb");
        const open = gnb?.classList.toggle("menu-open");
        gnb?.classList.remove("search-open");
        document.querySelector("[data-search-toggle]")?.setAttribute("aria-expanded", "false");
        menuToggle.setAttribute("aria-expanded", String(Boolean(open)));
        menuToggle.setAttribute("aria-label", open ? "메뉴 닫기" : "메뉴 열기");
      } else if (document.getElementById("gnb")?.classList.contains("menu-open")
          && (!t.closest("#gnb") || t.closest(".gnb-menu a, [data-dropdown]"))) {
        // 헤더 밖, 메뉴 안 링크, 아바타 메뉴 버튼을 누르면 메뉴를 닫는다.
        closeMenu();
      }
      const searchToggle = t.closest("[data-search-toggle]");
      if (searchToggle) {
        const gnb = document.getElementById("gnb");
        const open = gnb?.classList.toggle("search-open");
        closeMenu();
        searchToggle.setAttribute("aria-expanded", String(Boolean(open)));
        if (open) gnb.querySelector(".gnb-search input")?.focus();
      } else if (!t.closest(".gnb-search")) {
        closeSearch(); // 검색 줄 밖을 누르면 닫는다.
      }
      const dd = t.closest("[data-dropdown]");
      document.querySelectorAll(".dropdown.open").forEach((d) => {
        if (!dd || d !== dd.parentElement) d.classList.remove("open");
      });
      if (dd) dd.parentElement.classList.toggle("open");
      const mo = t.closest("[data-modal-open]");
      if (mo) {
        e.preventDefault();
        document.getElementById(mo.dataset.modalOpen)?.classList.add("open");
      }
      if (t.closest("[data-modal-close]") || t.classList.contains("modal-backdrop")) {
        t.closest(".modal-backdrop")?.classList.remove("open");
      }
      const sheetToggle = t.closest("[data-sheet-toggle]");
      if (sheetToggle) {
        const sheet = document.getElementById(sheetToggle.dataset.sheetToggle);
        if (sheet) openSheet(sheet, sheetToggle);
      }
      if (t.closest("[data-sheet-close]")) closeSheets();
      const chip = t.closest(".chip[data-toggle]");
      if (chip) chip.classList.toggle("active");
      const sb = t.closest(".seg button");
      if (sb) sb.parentElement.querySelectorAll("button").forEach((b) => b.classList.toggle("active", b === sb));
      const th = t.closest(".gallery-thumbs > div");
      if (th) {
        th.parentElement.querySelectorAll("div").forEach((d) => d.classList.toggle("active", d === th));
        const main = th.closest(".gallery")?.querySelector(".gallery-main");
        if (main && th.dataset.th) main.className = "gallery-main " + th.dataset.th;
      }
    });
    document.addEventListener("keydown", (e) => {
      if (e.key === "Escape") document.querySelectorAll(".modal-backdrop.open").forEach((m) => m.classList.remove("open"));
      if (e.key === "Escape") closeSheets();
      if (e.key === "Escape" && closeMenu()) document.querySelector("[data-menu-toggle]")?.focus();
      if (e.key === "Escape" && closeSearch()) document.querySelector("[data-search-toggle]")?.focus();
      // 열린 시트 안에서 Tab이 시트 밖으로 나가지 않게 돌린다.
      if (e.key === "Tab") {
        const sheet = document.querySelector(".sheet.sheet-open");
        if (!sheet) return;
        const items = Array.from(sheet.querySelectorAll("a[href], button:not([disabled]), input:not([disabled]):not([type=hidden]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex='-1'])"))
          .filter((el) => el.getClientRects().length > 0);
        if (!items.length) return;
        const first = items[0];
        const last = items[items.length - 1];
        if (!sheet.contains(document.activeElement)) { e.preventDefault(); first.focus(); }
        else if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last.focus(); }
        else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first.focus(); }
      }
    });
  });
})();
