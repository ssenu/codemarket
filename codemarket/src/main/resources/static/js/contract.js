/* 계약(O04). 계약서 동의, 결제(확인 창), 취소, 마일스톤 납품·승인·수정 요청·수정 시작. 성공하면 화면을 다시 불러 바뀐 상태를 보인다. */
document.addEventListener("DOMContentLoaded", () => {
  const root = document.getElementById("contract");
  if (!root) return;
  const contractId = root.dataset.contractId;
  const MAX_FILE = 100 * 1024 * 1024;
  const questions = {
    cancel: "결제 전 계약을 취소할까요? 되돌릴 수 없고, 다시 계약하려면 제작자가 새 견적을 보내야 합니다.",
    "start-revision": "수정을 시작할까요? 다시 납품할 때까지 이 단계는 진행 중이 됩니다.",
  };
  let milestoneId = null;

  async function done() {
    location.reload();
    await new Promise(() => {});
  }

  async function deliver() {
    const file = document.getElementById("deliver-file").files[0];
    if (file && file.size > MAX_FILE) {
      api.showError("파일은 100MB까지 올릴 수 있습니다.");
      return;
    }
    let fileId = null;
    if (file) {
      const data = new FormData();
      data.append("file", file);
      data.append("purpose", "DELIVERY");
      fileId = (await api.upload("/api/files", data)).id;
    }
    await api.post(`/api/milestones/${milestoneId}/deliver`, {
      note: document.getElementById("deliver-note").value,
      link: document.getElementById("deliver-link").value,
      fileId,
    });
  }

  const submits = {
    approve: () => api.post(`/api/milestones/${milestoneId}/approve`),
    revision: () => api.post(`/api/milestones/${milestoneId}/request-revision`, {
      reason: document.getElementById("revision-reason").value,
    }),
    deliver,
  };

  document.getElementById("approve-check")?.addEventListener("change", (e) => {
    document.querySelector('[data-milestone-submit="approve"]').disabled = !e.target.checked;
  });

  document.addEventListener("click", (e) => {
    const opener = e.target.closest("[data-milestone-open]");
    if (opener) {
      milestoneId = opener.dataset.milestoneId;
      const modal = document.getElementById(opener.dataset.milestoneOpen + "-modal");
      modal.querySelectorAll("[data-milestone-name]").forEach((node) => { node.textContent = opener.dataset.milestoneName; });
      modal.querySelectorAll("[data-milestone-amount]").forEach((node) => { node.textContent = opener.dataset.milestoneAmount; });
      modal.classList.add("open");
      return;
    }

    const submit = e.target.closest("[data-milestone-submit]");
    if (submit) {
      api.busy(submit, async () => {
        await submits[submit.dataset.milestoneSubmit]();
        await done();
      });
      return;
    }

    const button = e.target.closest("[data-contract-action], [data-milestone-action]");
    if (!button) return;
    const action = button.dataset.contractAction || button.dataset.milestoneAction;
    if (questions[action] && !confirm(questions[action])) return;
    const url = button.dataset.contractAction
      ? `/api/contracts/${contractId}/${action}`
      : `/api/milestones/${button.dataset.milestoneId}/${action}`;
    api.busy(button, async () => {
      await api.post(url);
      await done();
    });
  });
});
