/* 계약(O04). 결제(확인 창), 취소, 마일스톤 납품·승인·수정 요청·수정 시작. 계약서 서명은 contract-sign.js가 맡는다. 성공하면 화면을 다시 불러 바뀐 상태를 보인다. */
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

  // 올리기 전에 확인한다. 오류가 있으면 api.busy를 거치지 않으므로 화면을 다시 불러오지 않고 입력한 내용이 남는다.
  function deliverError() {
    const file = document.getElementById("deliver-file").files[0];
    if (file && file.size > MAX_FILE) return "파일은 100MB까지 올릴 수 있습니다.";
    const link = document.getElementById("deliver-link").value.trim();
    if (link && !/^https?:\/\/\S+$/.test(link)) return "링크는 http:// 또는 https://로 시작하는 주소만 넣을 수 있습니다.";
    return null;
  }

  async function deliver() {
    const file = document.getElementById("deliver-file").files[0];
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

  // 자동 승인 기한(납품 후 7일)이 지난 수정 요청은 서버가 자동 승인으로 처리하고 409를 돌려준다(MilestoneService.requestRevision의
  // "…이 단계는 자동으로 승인되었습니다."). 화면의 승인·수정 요청 버튼이 낡았으므로 메시지를 보인 뒤 다시 불러온다.
  async function requestRevision() {
    try {
      await api.post(`/api/milestones/${milestoneId}/request-revision`, {
        reason: document.getElementById("revision-reason").value,
      });
    } catch (e) {
      if (e?.message?.includes("자동으로 승인되었습니다")) {
        alert(e.message);
        await done();
      }
      throw e;
    }
  }

  const submits = {
    approve: () => api.post(`/api/milestones/${milestoneId}/approve`),
    revision: requestRevision,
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
      const problem = submit.dataset.milestoneSubmit === "deliver" ? deliverError() : null;
      if (problem) {
        api.showError(problem);
        return;
      }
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
