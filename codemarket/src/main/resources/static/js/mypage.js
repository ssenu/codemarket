/* 내 정보(U01). 구매 내역의 키 보기·환불·다운로드와 설정 탭. API를 부르는 버튼은 모두 api.busy로 감싼다. */
document.addEventListener("DOMContentLoaded", () => {
  const $ = (id) => document.getElementById(id);

  // 왼쪽 메뉴나 아바타 메뉴의 #purchases, #settings 링크로 탭을 바꾼다.
  // 좁은 화면에서 탭 줄이 이미 위로 지나가 있으면(헤더 높이 64px 위) 탭 줄이 화면 위쪽에 오게 올려 준다.
  // 탭을 직접 누를 때는 스크롤하지 않는다.
  window.addEventListener("hashchange", () => {
    document.querySelector(`.tab[data-tab="${CSS.escape(location.hash.slice(1))}"]`)?.click();
    const tabs = document.querySelector(".tabs");
    if (tabs && window.matchMedia("(max-width: 960px)").matches && tabs.getBoundingClientRect().top < 64) {
      const calm = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
      tabs.scrollIntoView({ behavior: calm ? "auto" : "smooth", block: "start" });
    }
  });

  // 결제 직후(?paid)나 무료로 받은 직후(?free)에는 이번 화면에만 완료 배너를 보이고, 주소에서 지워 새로고침하면 배너가 다시 뜨지 않게 한다.
  const params = new URLSearchParams(location.search);
  if (params.has("paid") || params.has("free")) {
    history.replaceState(null, "", `/me${location.hash}`);
  }

  // 저장이나 환불 뒤에는 ?paid 같은 쿼리를 남기지 않고 알맞은 탭으로 새로고침한다.
  const reloadAt = (hash) => {
    history.replaceState(null, "", `/me#${hash}`);
    location.reload();
  };

  // 구매가 확정되면 환불 버튼과 안내를 없애고 상태 표시와 다운로드·키 보기 동작을 바꾼다.
  const markConfirmed = (card) => {
    card.querySelector("[data-refund]")?.remove();
    card.querySelector("[data-paid-note]")?.remove();
    const status = card.querySelector("[data-status]");
    status.textContent = "구매 확정";
    status.className = "badge badge-success";
    const download = card.querySelector("[data-download]");
    if (download) download.dataset.confirmDownload = "false";
    const reveal = card.querySelector("[data-reveal]");
    if (reveal) reveal.dataset.confirmed = "true";
  };

  document.querySelectorAll(".card[data-order-id]").forEach((card) => {
    const orderId = card.dataset.orderId;

    // 키를 보면 구매가 확정된다. 확정 전이면 먼저 묻는다.
    card.querySelector("[data-reveal]")?.addEventListener("click", (e) => {
      const button = e.currentTarget;
      if (button.dataset.confirmed !== "true" && !confirm("키를 보면 구매가 확정되어 환불할 수 없습니다. 계속할까요?")) return;
      api.busy(button, async () => {
        const data = await api.post(`/api/orders/${orderId}/license/reveal`);
        card.querySelector("[data-key]").textContent = data.licenseKey;
        button.hidden = true;
        const copy = card.querySelector("[data-copy]");
        copy.dataset.value = data.licenseKey;
        copy.hidden = false;
        markConfirmed(card);
      });
    });

    card.querySelector("[data-copy]")?.addEventListener("click", async (e) => {
      try {
        await navigator.clipboard.writeText(e.currentTarget.dataset.value);
        e.currentTarget.textContent = "복사됨";
      } catch (error) {
        api.showError("복사하지 못했습니다. 키를 직접 선택해 복사해 주세요.");
      }
    });

    card.querySelector("[data-download]")?.addEventListener("click", (e) => {
      if (e.currentTarget.dataset.confirmDownload === "true"
        && !confirm("내려받으면 구매가 확정되어 환불할 수 없습니다. 계속할까요?")) {
        e.preventDefault();
        return;
      }
      // 내려받기가 시작되면 서버가 구매를 확정한다. 결제 상태(PAID) 카드만 확정 표시로 바꾼다.
      if (card.querySelector("[data-status]").classList.contains("badge-warning")) markConfirmed(card);
    });

    card.querySelector("[data-refund]")?.addEventListener("click", (e) => {
      if (!confirm("환불하면 라이선스 키가 무효가 되고 다시 내려받을 수 없습니다. 환불할까요?")) return;
      api.busy(e.currentTarget, async () => {
        await api.post(`/api/orders/${orderId}/refund`);
        reloadAt("purchases");
      });
    });
  });

  let avatarFileId = null;
  $("avatar-input")?.addEventListener("change", async (e) => {
    const file = e.currentTarget.files[0];
    e.currentTarget.value = "";
    if (!file) return;
    if (file.size > 5 * 1024 * 1024) {
      api.showError("프로필 이미지는 5MB까지 올릴 수 있습니다.");
      return;
    }
    const data = new FormData();
    data.append("file", file);
    data.append("purpose", "AVATAR");
    const uploaded = await api.busy(null, () => api.upload("/api/files", data));
    if (!uploaded) return;
    avatarFileId = uploaded.id;
    const img = document.createElement("img");
    img.src = uploaded.url;
    img.alt = "프로필 이미지";
    img.className = "avatar avatar-lg";
    img.style.objectFit = "cover";
    $("avatar-preview").replaceChildren(img);
  });

  document.querySelector('[data-action="save-profile"]')?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    await api.patch("/api/me/profile", { nickname: $("nickname").value, bio: $("bio").value, avatarFileId });
    reloadAt("settings");
  }));

  document.querySelector('[data-action="change-password"]')?.addEventListener("click", (e) => {
    if ($("new-password").value !== $("new-password2").value) {
      api.showError("새 비밀번호가 서로 다릅니다.");
      return;
    }
    api.busy(e.currentTarget, async () => {
      await api.patch("/api/me/password", { currentPassword: $("current-password").value, newPassword: $("new-password").value });
      ["current-password", "new-password", "new-password2"].forEach((id) => { $(id).value = ""; });
      $("password-done").hidden = false;
    });
  });

  const sellerButton = document.querySelector('[data-action="save-seller"]');
  sellerButton?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    const number = (id) => ($(id).value === "" ? null : Number($(id).value));
    const body = {
      sellerType: document.querySelector('input[name="sellerType"]:checked')?.value ?? null,
      headline: $("seller-headline").value,
      bio: $("seller-bio").value,
      portfolioUrl: $("seller-portfolio").value.trim() || null,
      outsourcingAvailable: $("seller-outsourcing").checked,
      priceMin: number("seller-price-min"),
      priceMax: number("seller-price-max"),
      techStack: $("seller-tech").value.split(",").map((tech) => tech.trim()).filter(Boolean),
    };
    if (sellerButton.dataset.mode === "register") {
      await api.post("/api/me/seller-profile", body);
    } else {
      await api.patch("/api/me/seller-profile", body);
    }
    reloadAt("settings");
  }));

  document.querySelector('[data-action="withdraw"]')?.addEventListener("click", (e) => {
    if (!confirm("탈퇴하면 구매 내역과 라이선스 키를 더 이상 볼 수 없고 되돌릴 수 없습니다. 탈퇴할까요?")) return;
    api.busy(e.currentTarget, async () => {
      await api.delete("/api/me", { password: $("withdraw-password")?.value ?? null, confirmText: $("withdraw-confirm")?.value ?? null });
      location.href = "/";
    });
  });
});
