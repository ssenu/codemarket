/* 가입, 구글 가입(닉네임), 비밀번호 찾기, 비밀번호 재설정 화면 */
document.addEventListener("DOMContentLoaded", () => {
  const $ = (id) => document.getElementById(id);
  const notice = (message) => {
    const box = $("auth-notice");
    box.textContent = message;
    box.hidden = false;
  };

  const join = $("join-form");
  if (join) {
    const needsCode = join.dataset.verification === "true";
    const boxes = join.querySelectorAll('.terms input[type="checkbox"]:not([data-all])');

    join.querySelector("[data-all]").addEventListener("change", (e) => {
      boxes.forEach((b) => { b.checked = e.target.checked; });
    });

    if (needsCode) {
      $("send-code").addEventListener("click", async (e) => api.busy(e.currentTarget, async () => {
        await api.post("/api/auth/email-code", { email: $("email").value });
        notice("메일을 보냈습니다. 받은 코드를 입력해 주세요. 코드는 10분간 유효합니다.");
      }));
      $("verify-code").addEventListener("click", async (e) => api.busy(e.currentTarget, async () => {
        await api.post("/api/auth/email-code/verify", { email: $("email").value, code: $("code").value });
        notice("이메일을 인증했습니다. 나머지 내용을 입력해 주세요.");
      }));
    }

    join.addEventListener("submit", async (e) => {
      e.preventDefault();
      if ($("password").value !== $("password2").value) {
        api.showError("비밀번호가 서로 다릅니다.");
        return;
      }
      await api.busy(e.submitter, async () => {
        await api.post("/api/auth/join", {
          email: $("email").value,
          nickname: $("nickname").value,
          password: $("password").value,
          termsAgreed: $("terms").checked,
          privacyAgreed: $("privacy").checked,
          ageConfirmed: $("age").checked,
          marketingAgreed: $("marketing").checked,
        });
        location.href = "/login?joined";
      });
    });
  }

  const googleJoin = $("google-join-form");
  if (googleJoin) {
    const boxes = googleJoin.querySelectorAll('.terms input[type="checkbox"]:not([data-all])');
    googleJoin.querySelector("[data-all]").addEventListener("change", (e) => {
      boxes.forEach((b) => { b.checked = e.target.checked; });
    });
    googleJoin.addEventListener("submit", async (e) => {
      e.preventDefault();
      await api.busy(e.submitter, async () => {
        const result = await api.post("/api/auth/join/google", {
          nickname: $("nickname").value,
          termsAgreed: $("terms").checked,
          privacyAgreed: $("privacy").checked,
          ageConfirmed: $("age").checked,
          marketingAgreed: $("marketing").checked,
        });
        location.href = result.redirect;
      });
    });
  }

  const forgot = $("forgot-form");
  if (forgot) {
    forgot.addEventListener("submit", async (e) => {
      e.preventDefault();
      await api.busy(e.submitter, async () => {
        await api.post("/api/auth/password/forgot", { email: $("email").value });
        notice("가입된 이메일이면 재설정 링크를 보냈습니다. 링크는 30분간 유효합니다.");
      });
    });
  }

  const reset = $("reset-form");
  if (reset) {
    reset.addEventListener("submit", async (e) => {
      e.preventDefault();
      if ($("password").value !== $("password2").value) {
        api.showError("비밀번호가 서로 다릅니다.");
        return;
      }
      await api.busy(e.submitter, async () => {
        await api.post("/api/auth/password/reset", { token: $("token").value, newPassword: $("password").value });
        location.href = "/login?reset";
      });
    });
  }
});
