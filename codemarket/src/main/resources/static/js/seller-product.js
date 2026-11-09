/* 내 상품 목록(P04)과 상품 등록·수정(P02). API를 부르는 버튼은 모두 api.busy로 감싸 중복 전송을 막는다. */
document.addEventListener("DOMContentLoaded", () => {
  document.querySelectorAll("[data-product-action]").forEach((button) => {
    button.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
      const id = button.closest("[data-product-id]").dataset.productId;
      await api.post(`/api/products/${id}/${button.dataset.productAction}`);
      location.reload();
    }));
  });

  const form = document.getElementById("product-form");
  if (form) productForm(form);
});

function productForm(form) {
  const MAX_SHOTS = 10;
  const MAX_SHOT_BYTES = 5 * 1024 * 1024;
  const MAX_FILE_BYTES = 500 * 1024 * 1024;
  const $ = (id) => document.getElementById(id);

  let productId = form.dataset.productId || null;
  // 새 상품 화면에서는 저장 버튼이 첫 버전까지 올린다. 처음 저장한 뒤에도 같은 화면이면 그대로 둔다.
  const newPage = !productId;
  let versionUploaded = false;
  let uploaded = null; // { file, id }: 버전 등록이 실패해도 같은 파일을 다시 올리지 않는다.

  const currentType = () =>
    (form.querySelector('input[name="type"]:checked') || form.querySelector('input[name="type"]')).value;
  const checkedTiers = () => [...form.querySelectorAll(`[data-tier-group="${currentType()}"] .tier`)]
    .filter((row) => row.querySelector(".tier-check").checked);
  const screenshotIds = () => [...$("shots").querySelectorAll(".shot")].map((shot) => Number(shot.dataset.fileId));
  const techTags = () => [...$("tech-tags").querySelectorAll("[data-tech]")].map((tag) => tag.dataset.tech);

  function body() {
    return {
      type: currentType(),
      category: $("category").value,
      title: $("title").value,
      summary: $("summary").value,
      description: $("description").value,
      demoUrl: $("demoUrl").value,
      screenshotFileIds: screenshotIds(),
      operatingSystems: [...form.querySelectorAll('input[name="os"]:checked')].map((box) => box.value),
      techStack: techTags(),
      tiers: checkedTiers().map((row) => {
        const price = row.querySelector(".tier-price").value;
        return {
          tier: row.dataset.tier,
          price: price === "" ? null : Number(price),
          deviceLimit: row.dataset.deviceLimit ? Number(row.dataset.deviceLimit) : null,
        };
      }),
    };
  }

  function mark(name, done, count) {
    const item = document.querySelector(`[data-check="${name}"]`);
    item.classList.toggle("done", Boolean(done));
    item.querySelector("[data-state]").textContent = done ? "완료" : "남음";
    if (count !== undefined) item.querySelector("[data-count]").textContent = count;
  }

  // 미리보기 카드, 글자 수, 체크리스트를 입력에 맞춰 바꾼다.
  function refresh() {
    const type = currentType();
    form.querySelectorAll("[data-tier-group]").forEach((group) => { group.hidden = group.dataset.tierGroup !== type; });
    form.querySelectorAll('input[name="os"]').forEach((box) => box.closest(".check-chip").classList.toggle("active", box.checked));

    $("preview-title").textContent = $("title").value.trim() || "제목을 입력해 주세요";
    const badge = $("preview-type");
    badge.textContent = type === "EXECUTABLE" ? "실행파일" : "소스코드";
    badge.className = "badge " + (type === "EXECUTABLE" ? "badge-exe" : "badge-src");
    // 빈 칸은 건너뛰고, 0원은 무료로 보인다.
    const prices = checkedTiers().map((row) => row.querySelector(".tier-price").value.trim())
      .filter((value) => value !== "").map(Number).filter((price) => price >= 0);
    const lowest = prices.length ? Math.min(...prices) : null;
    $("preview-price").textContent = lowest === null ? "가격 미정"
      : lowest === 0 ? "무료"
      : "₩" + lowest.toLocaleString("ko-KR") + (prices.length > 1 ? "~" : "");
    const firstShot = $("shots").querySelector(".shot img");
    $("preview-image").hidden = !firstShot;
    if (firstShot) $("preview-image").src = firstShot.src;
    document.querySelectorAll("[data-count-for]").forEach((hint) => {
      const input = $(hint.dataset.countFor);
      hint.textContent = `${input.value.length} / ${input.maxLength}`;
    });

    mark("basic", $("title").value.trim() && $("summary").value.trim() && $("description").value.trim());
    mark("shots", screenshotIds().length > 0, screenshotIds().length);
    mark("tiers", checkedTiers().length > 0, checkedTiers().length);
    const fileItem = document.querySelector('[data-check="file"]');
    mark("file", fileItem.dataset.hasVersion === "true" || versionUploaded || $("version-file").files.length > 0);
  }

  form.addEventListener("input", refresh);
  form.addEventListener("change", refresh);

  function addShot(id, url) {
    const shot = document.createElement("div");
    shot.className = "shot";
    shot.dataset.fileId = id;
    const img = document.createElement("img");
    img.src = url;
    img.alt = "스크린샷";
    const remove = document.createElement("button");
    remove.type = "button";
    remove.className = "x";
    remove.setAttribute("aria-label", "스크린샷 빼기");
    remove.appendChild(window.icon("x", "icon-sm"));
    shot.append(img, remove);
    $("shot-add").before(shot);
  }

  $("shot-input").addEventListener("change", async (e) => {
    const input = e.currentTarget;
    const files = [...input.files];
    input.value = "";
    for (const file of files) {
      if (screenshotIds().length >= MAX_SHOTS) {
        api.showError("스크린샷은 10장까지 올릴 수 있습니다.");
        break;
      }
      if (file.size > MAX_SHOT_BYTES) {
        api.showError(`${file.name}: 스크린샷은 5MB까지 올릴 수 있습니다.`);
        continue;
      }
      const data = new FormData();
      data.append("file", file);
      data.append("purpose", "SCREENSHOT");
      const result = await api.busy(null, () => api.upload("/api/files", data));
      if (result) addShot(result.id, result.url);
    }
    refresh();
  });

  $("shots").addEventListener("click", (e) => {
    const remove = e.target.closest(".x");
    if (!remove) return;
    remove.closest(".shot").remove();
    refresh();
  });

  function addTag(value) {
    const tag = document.createElement("span");
    tag.className = "tag";
    tag.dataset.tech = value;
    const text = document.createElement("span");
    text.textContent = value;
    const remove = document.createElement("button");
    remove.type = "button";
    remove.className = "tag-x";
    remove.setAttribute("aria-label", "빼기");
    remove.appendChild(window.icon("x", "icon-sm"));
    tag.append(text, remove);
    $("tech-tags").append(tag);
  }

  $("tech-input").addEventListener("keydown", (e) => {
    if (e.key !== "Enter" || e.isComposing) return;
    e.preventDefault();
    const value = e.currentTarget.value.trim();
    if (!value) return;
    if (techTags().length >= 10) {
      api.showError("기술 스택은 10개까지 넣을 수 있습니다.");
      return;
    }
    if (!techTags().some((tag) => tag.toLowerCase() === value.toLowerCase())) addTag(value);
    e.currentTarget.value = "";
  });

  $("tech-tags").addEventListener("click", (e) => {
    const remove = e.target.closest(".tag-x");
    if (remove) remove.closest(".tag").remove();
  });

  // 파일을 골랐으면 크기와 버전 정보를 먼저 확인한다. 큰 파일을 올린 뒤에 실패하지 않게 하기 위해서다.
  function versionReady() {
    const file = $("version-file").files[0];
    if (!file || versionUploaded) return true;
    if (file.size > MAX_FILE_BYTES) {
      api.showError("상품 파일은 500MB까지 올릴 수 있습니다.");
      return false;
    }
    if (!$("version-name").value.trim()) {
      api.showError("버전을 입력해 주세요.");
      return false;
    }
    if (!$("changelog").value.trim()) {
      api.showError("변경 내용을 입력해 주세요.");
      return false;
    }
    return true;
  }

  async function uploadVersion() {
    const file = $("version-file").files[0];
    if (!file || versionUploaded) return;
    if (!uploaded || uploaded.file !== file) {
      const data = new FormData();
      data.append("file", file);
      data.append("purpose", "PRODUCT");
      const result = await api.upload("/api/files", data);
      uploaded = { file, id: result.id };
    }
    await api.post(`/api/products/${productId}/versions`, {
      version: $("version-name").value.trim(),
      changelog: $("changelog").value,
      fileId: uploaded.id,
    });
    versionUploaded = true;
  }

  async function save() {
    if (productId) {
      await api.patch(`/api/products/${productId}`, body());
      return;
    }
    const created = await api.post("/api/products", body());
    productId = created.id;
    form.dataset.productId = productId;
    history.replaceState(null, "", `/seller/products/${productId}/edit`);
  }

  form.querySelectorAll('[data-action="save"], [data-action="submit"]').forEach((button) => {
    button.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
      if (newPage && !versionReady()) return;
      if (!newPage && $("version-file")?.files[0]) {
        // 게시된 상품을 저장하면 심사 중이 되어 승인 전까지 버전을 올릴 수 없으므로, 고른 파일을 먼저 올리게 한다.
        api.showError("고른 파일은 아직 올라가지 않았습니다. 먼저 '이 버전 올리기'를 눌러 주세요.");
        return;
      }
      await save();
      if (newPage) await uploadVersion();
      if (button.dataset.action === "submit") await api.post(`/api/products/${productId}/submit`);
      location.href = "/seller/products";
    }));
  });

  form.querySelector('[data-action="upload-version"]')?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    if (!$("version-file").files[0]) {
      api.showError("올릴 파일을 골라 주세요.");
      return;
    }
    if (!versionReady()) return;
    await uploadVersion();
    location.reload();
  }));

  refresh();
}
