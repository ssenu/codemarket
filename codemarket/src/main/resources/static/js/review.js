/* 리뷰 탭(M02 상품 상세, O01 제작자 프로필). 팀원 1.
   페이지의 <div id="reviews" data-product-id="1"> 또는 data-seller-id="1"을 찾아 /api/.../reviews로 채운다.
   자리가 없거나 API가 실패해도 페이지의 다른 부분은 그대로 둔다.
   사용자가 쓴 글(닉네임, 리뷰, 답글)은 모두 textContent로 넣는다. innerHTML을 쓰지 않는다. */
document.addEventListener("DOMContentLoaded", () => {
  const root = document.getElementById("reviews");
  if (!root || !window.api) return;

  const productId = root.dataset.productId;
  const sellerId = root.dataset.sellerId;
  const url = productId ? `/api/products/${productId}/reviews`
    : sellerId ? `/api/sellers/${sellerId}/reviews` : null;
  if (!url) return;

  /* ---------- 작은 도우미 ---------- */

  function el(tag, className, text) {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined && text !== null) node.textContent = text;
    return node;
  }

  function iconOf(name, cls) {
    return window.icon ? window.icon(name, cls) : document.createTextNode("");
  }

  /* 별 다섯 개. 채운 별은 노란색, 빈 별은 테두리만. 화면 읽기 프로그램에는 "별점 n점"으로 읽힌다. */
  function stars(rating, cls) {
    const box = el("span", "rating");
    box.setAttribute("role", "img");
    box.setAttribute("aria-label", `별점 ${rating}점`);
    for (let i = 1; i <= 5; i++) {
      box.appendChild(iconOf("star", i <= rating ? `icon-fill ${cls || ""}`.trim() : cls));
    }
    return box;
  }

  function button(label, className, onClick) {
    const b = el("button", className, label);
    b.type = "button";
    b.addEventListener("click", onClick);
    return b;
  }

  /* 별점 고르기와 내용 입력. 작성과 수정이 같이 쓴다. */
  function reviewForm({ rating = 5, body = "", submitLabel, onSubmit, onCancel }) {
    const form = el("div", "stack");
    form.style.gap = "0";

    const ratingField = el("div", "field");
    const ratingId = `review-rating-${Math.random().toString(36).slice(2)}`;
    const ratingLabel = el("label", "label", "별점");
    ratingLabel.htmlFor = ratingId;
    const select = el("select", "select");
    select.id = ratingId;
    for (let i = 5; i >= 1; i--) {
      const option = el("option", null, `${i}점`);
      option.value = String(i);
      if (i === rating) option.selected = true;
      select.appendChild(option);
    }
    ratingField.append(ratingLabel, select);

    const bodyField = el("div", "field");
    const bodyId = `review-body-${Math.random().toString(36).slice(2)}`;
    const bodyLabel = el("label", "label", "내용");
    bodyLabel.htmlFor = bodyId;
    const textarea = el("textarea", "textarea");
    textarea.id = bodyId;
    textarea.maxLength = 2000;
    textarea.placeholder = "써 보니 어땠는지 다른 구매자에게 알려 주세요.";
    textarea.value = body;
    bodyField.append(bodyLabel, textarea, el("span", "hint", "2,000자까지 쓸 수 있습니다."));

    const actions = el("div", "row wrap");
    actions.appendChild(button(submitLabel, "btn btn-primary btn-sm", (e) => {
      const text = textarea.value.trim();
      if (!text) {
        api.showError("리뷰 내용을 입력해 주세요.");
        return;
      }
      api.busy(e.currentTarget, () => onSubmit({ rating: Number(select.value), body: text }));
    }));
    if (onCancel) actions.appendChild(button("취소", "btn btn-ghost btn-sm", onCancel));

    form.append(ratingField, bodyField, actions);
    return form;
  }

  /* ---------- 그리기 ---------- */

  function summary(data) {
    const card = el("div", "card card-pad mb-16 row wrap");
    card.style.gap = "32px";

    const left = el("div");
    left.style.textAlign = "center";
    const avg = el("div", null, Number(data.average).toFixed(1));
    avg.style.cssText = "font-size:40px;font-weight:800";
    left.append(avg, stars(Math.round(Number(data.average))), el("div", "xs subtle", `리뷰 ${data.count}개`));

    const bars = el("div", "stack");
    bars.style.cssText = "flex:1;min-width:200px;gap:6px";
    data.distribution.forEach((n, index) => {
      const score = 5 - index;
      const row = el("div", "row small");
      const label = el("span", null, `${score}점`);
      label.style.width = "28px";
      const progress = el("div", "progress");
      progress.style.flex = "1";
      progress.setAttribute("aria-hidden", "true");
      const fill = el("span");
      fill.style.width = `${data.count ? Math.round((n / data.count) * 100) : 0}%`;
      progress.appendChild(fill);
      const count = el("span", "subtle", String(n));
      count.style.width = "36px";
      row.append(label, progress, count);
      bars.appendChild(row);
    });

    card.append(left, bars);
    return card;
  }

  function writeBox(data) {
    if (!productId) return null;
    if (data.canWrite) {
      const card = el("div", "card card-pad mb-16");
      card.appendChild(el("h3", "bold mb-8", "리뷰 쓰기"));
      card.appendChild(reviewForm({
        submitLabel: "리뷰 등록",
        onSubmit: async (input) => {
          await api.post(`/api/products/${productId}/reviews`, input);
          await load();
        },
      }));
      return card;
    }
    if (!data.loggedIn) {
      const note = el("p", "small muted mb-16");
      note.append("구매한 회원만 리뷰를 쓸 수 있습니다. ");
      const login = el("a", null, "로그인");
      login.href = "/login?next=" + encodeURIComponent(location.pathname + "#reviews");
      note.appendChild(login);
      return note;
    }
    return null;
  }

  function sellerReplyBox(review) {
    const box = el("div", "comment-box mt-8");
    const head = el("div", "comment-head seller");
    head.append(el("b", null, review.sellerName), el("span", "badge badge-primary", "판매자"));
    if (review.sellerRepliedAt) head.appendChild(el("span", "xs subtle", review.sellerRepliedAt));
    const body = el("div", "comment-body", review.sellerReply);
    body.style.whiteSpace = "pre-line";
    box.append(head, body);
    return box;
  }

  function replyArea(review, container) {
    const open = button("답글 달기", "btn btn-ghost btn-sm mt-8", () => {
      open.hidden = true;
      const form = el("div", "mt-8");
      const textarea = el("textarea", "textarea");
      textarea.maxLength = 1000;
      textarea.setAttribute("aria-label", "판매자 답글");
      textarea.placeholder = "리뷰에 답글을 남겨 주세요. 리뷰마다 한 번만 쓸 수 있습니다.";
      const actions = el("div", "row wrap mt-8");
      actions.appendChild(button("답글 등록", "btn btn-primary btn-sm", (e) => {
        const text = textarea.value.trim();
        if (!text) {
          api.showError("답글 내용을 입력해 주세요.");
          return;
        }
        api.busy(e.currentTarget, async () => {
          await api.post(`/api/reviews/${review.id}/reply`, { body: text });
          await load();
        });
      }));
      actions.appendChild(button("취소", "btn btn-ghost btn-sm", () => {
        form.remove();
        open.hidden = false;
      }));
      form.append(textarea, actions);
      container.appendChild(form);
      textarea.focus();
    });
    container.appendChild(open);
  }

  function reviewItem(review) {
    const item = el("div", "list-item");
    item.appendChild(el("span", "avatar avatar-sm", review.authorName.charAt(0)));

    const main = el("div");
    main.style.cssText = "flex:1;min-width:0";

    const head = el("div", "row wrap");
    head.append(el("b", null, review.authorName), stars(review.rating, "icon-sm"));
    if (review.verified) head.appendChild(el("span", "badge badge-success", "구매 인증"));
    if (review.mine) head.appendChild(el("span", "badge badge-outline", "내 리뷰"));
    head.appendChild(el("span", "xs subtle", review.createdAt + (review.edited ? " (수정됨)" : "")));
    main.appendChild(head);

    // 판매자 프로필에서는 어느 상품의 리뷰인지 보인다.
    if (sellerId) {
      const link = el("a", "xs subtle", review.productTitle);
      link.href = `/products/${review.productId}`;
      const line = el("div", "mt-8");
      line.appendChild(link);
      main.appendChild(line);
    }

    const body = el("p", "small mt-8", review.body);
    body.style.whiteSpace = "pre-line";
    main.appendChild(body);

    if (review.mine) {
      const actions = el("div", "row wrap mt-8");
      actions.appendChild(button("수정", "btn btn-ghost btn-sm", () => {
        const form = reviewForm({
          rating: review.rating,
          body: review.body,
          submitLabel: "수정 완료",
          onSubmit: async (input) => {
            await api.patch(`/api/reviews/${review.id}`, input);
            await load();
          },
          onCancel: () => load(),
        });
        form.classList.add("mt-8");
        body.replaceWith(form);
        actions.remove();
      }));
      actions.appendChild(button("삭제", "btn btn-ghost btn-sm", (e) => {
        if (!confirm("리뷰를 삭제할까요? 삭제하면 되돌릴 수 없습니다.")) return;
        api.busy(e.currentTarget, async () => {
          await api.delete(`/api/reviews/${review.id}`);
          await load();
        });
      }));
      main.appendChild(actions);
    }

    if (review.sellerReply) main.appendChild(sellerReplyBox(review));
    else if (review.canReply) replyArea(review, main);

    item.appendChild(main);
    return item;
  }

  function render(data) {
    const parts = [];
    if (data.count > 0) parts.push(summary(data));
    const write = writeBox(data);
    if (write) parts.push(write);

    if (data.count > 0) {
      const list = el("div", "card");
      data.reviews.forEach((review) => list.appendChild(reviewItem(review)));
      parts.push(list);
    } else {
      const empty = el("div", "card card-pad");
      empty.append(
        el("p", "bold mb-8", "아직 리뷰가 없습니다."),
        el("p", "small muted", productId ? "구매한 회원이 첫 리뷰를 남기면 여기에 보입니다." : "판매 중인 상품에 리뷰가 달리면 여기에 모입니다."));
      parts.push(empty);
    }
    root.replaceChildren(...parts);
  }

  async function load() {
    let data;
    try {
      data = await api.get(url);
    } catch (e) {
      root.replaceChildren(el("div", "card card-pad small muted", "리뷰를 불러오지 못했습니다. 잠시 뒤에 다시 시도해 주세요."));
      return;
    }
    render(data);
  }

  load();
});
