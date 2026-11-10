package kr.ac.mjc.codemarket.user.service;

/** 구글 로그인 결과. 연결된 계정으로 로그인하거나, 닉네임을 정하러 가거나, 거부한다. */
public sealed interface GoogleLoginResult {

    record Login(long userId) implements GoogleLoginResult {
    }

    record SignupRequired(String sub, String email) implements GoogleLoginResult {
        @Override
        public String toString() {
            return "SignupRequired[email=" + email + "]";
        }
    }

    record Rejected(Reason reason) implements GoogleLoginResult {
    }

    enum Reason {
        /** 구글이 확인하지 않은 이메일인데 같은 이메일 계정이 있다. 연결하지 않는다. */
        UNVERIFIED_EXISTING,
        /** 구글이 확인하지 않은 이메일이라 새로 가입시키지 않는다. */
        UNVERIFIED_NEW,
        /** 같은 이메일 계정이 이메일 확인을 마치지 않았다. 비밀번호 찾기로 확인하기 전에는 연결하지 않는다. */
        UNVERIFIED_LOCAL,
        /** 같은 이메일 계정이 이미 다른 구글 계정과 연결되어 있다. */
        OTHER_GOOGLE,
        /** 탈퇴 등으로 쓸 수 없는 계정이다. */
        INACTIVE,
        /** 이 사이트가 받지 않는 이메일 형식이다. */
        INVALID_EMAIL
    }
}
