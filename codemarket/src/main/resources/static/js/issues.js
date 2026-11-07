/* 상품 이슈(M03). 새 이슈, 댓글, 판매자의 상태 변경과 공개 전환, 작성자의 다시 열기.
   API를 부르는 버튼은 모두 api.busy로 감싸고, 확인 창은 그 밖에서 띄운다. 성공하면 같은 주소를 다시 읽는다. */
document.addEventListener("DOMContentLoaded", () => {
  const $ = (id) => document.getElementById(id);
  const modal = $("new-issue");

  // 내 정보(U01)의 "이슈 남기기"는 #new로 들어온다. 쓸 수 있는 사람이면 바로 작성 창을 연다.
  if (modal && location.hash === "#new") modal.classList.add("open");

  document.querySelector("[data-create-issue]")?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    const title = $("ni-t").value.trim();
    const body = $("ni-b").value;
    if (!title || !body.trim()) {
      api.showError("제목과 내용을 입력해 주세요.");
      return;
    }
    const version = $("ni-v").value;
    const created = await api.post(`/api/products/${modal.dataset.productId}/issues`, {
      type: document.querySelector('input[name="issue-type"]:checked').value,
      title,
      body,
      environment: $("ni-e").value,
      affectedVersionId: version ? Number(version) : null,
    });
    location.href = `/products/${modal.dataset.productId}/issues/${created.id}`;
  }));

  const detail = document.querySelector("[data-issue-id]");
  if (!detail) return;
  const issueId = detail.dataset.issueId;

  document.querySelector("[data-comment]")?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    const body = $("comment-body").value;
    if (!body.trim()) {
      api.showError("댓글을 입력해 주세요.");
      return;
    }
    await api.post(`/api/issues/${issueId}/comments`, { body });
    location.reload();
  }));

  document.querySelectorAll("[data-status]").forEach((button) => {
    button.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
      await api.patch(`/api/issues/${issueId}/status`, { status: button.dataset.status });
      location.reload();
    }));
  });

  document.querySelector("[data-resolve]")?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    const version = $("resolve-version").value;
    await api.patch(`/api/issues/${issueId}/status`, { status: "RESOLVED", resolvedVersionId: version ? Number(version) : null });
    location.reload();
  }));

  document.querySelector("[data-reject]")?.addEventListener("click", (e) => {
    const button = e.currentTarget;
    const reason = $("reject-reason").value.trim();
    if (!reason) {
      api.showError("반려 사유를 입력해 주세요.");
      return;
    }
    if (!confirm("이 이슈를 반려할까요? 작성자는 한 번 다시 열 수 있습니다.")) return;
    api.busy(button, async () => {
      await api.patch(`/api/issues/${issueId}/status`, { status: "REJECTED", reason });
      location.reload();
    });
  });

  document.querySelector("[data-privacy]")?.addEventListener("click", (e) => {
    const button = e.currentTarget;
    const makePrivate = button.dataset.private === "true";
    if (makePrivate && !confirm("비공개로 바꾸면 작성자, 판매자, 관리자만 이 이슈를 볼 수 있습니다. 계속할까요?")) return;
    api.busy(button, async () => {
      await api.post(`/api/issues/${issueId}/private`, { privateIssue: makePrivate });
      location.reload();
    });
  });

  document.querySelector("[data-reopen]")?.addEventListener("click", (e) => {
    const button = e.currentTarget;
    if (!confirm("이슈는 한 번만 다시 열 수 있습니다. 다시 열까요?")) return;
    api.busy(button, async () => {
      await api.post(`/api/issues/${issueId}/reopen`);
      location.reload();
    });
  });
});
