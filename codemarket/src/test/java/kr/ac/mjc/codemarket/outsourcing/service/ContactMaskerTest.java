package kr.ac.mjc.codemarket.outsourcing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.util.stream.Stream;
import kr.ac.mjc.codemarket.outsourcing.service.ContactMasker.Result;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/** 스펙 7.5와 12장: 결제 전 대화의 전화번호, 이메일, 계좌번호, 메신저 ID를 가린다. 잘못 가리면 되돌릴 수 없으므로 흔한 숫자와 낱말은 그대로 둔다. */
class ContactMaskerTest {

    /** 글자 하나를 처리하는 데 드는 시간이 길이에 비례해야 한다. 5,000자도 이 안에 끝나야 한다. */
    private static final Duration FAST = Duration.ofMillis(500);

    private static String masked(String text) {
        return ContactMasker.mask(text).text();
    }

    /** 클래스 초기화(정규식 컴파일, 유니코드 표)가 시간을 재는 시험에 섞이지 않게 먼저 한 번 부른다. */
    @BeforeAll
    static void warmUp() {
        ContactMasker.mask("카톡 ０１０-１２３４-５６７８ salon@gmail.com");
    }

    @ParameterizedTest
    @ValueSource(strings = {"010-1234-5678", "010 1234 5678", "010.1234.5678", "01012345678", "+82 10-1234-5678", "+821012345678"})
    void masksMobileNumbersWrittenInEveryCommonWay(String phone) {
        Result result = ContactMasker.mask("제 번호는 " + phone + "입니다.");

        assertThat(result.text()).isEqualTo("제 번호는 ***입니다.");
        assertThat(result.masked()).isTrue();
    }

    @Test
    void masksLandlineAndRepresentativeNumbers() {
        assertThat(masked("매장 02-123-4567, 본사 031-1234-5678, 인터넷 070-1234-5678, 대표 1588-1234"))
                .isEqualTo("매장 ***, 본사 ***, 인터넷 ***, 대표 ***");
    }

    @Test
    void masksEmailAddresses() {
        assertThat(masked("연락은 salon.kim+work@gmail.com 으로 주세요")).isEqualTo("연락은 *** 으로 주세요");
    }

    @Test
    void masksBankAccountsWithOrWithoutHyphens() {
        assertThat(masked("국민 123456-01-234567, 신한 110-123-456789, 기업 1002345678901"))
                .isEqualTo("국민 ***, 신한 ***, 기업 ***");
    }

    @Test
    void masksMessengerIdsAndInviteLinks() {
        assertThat(masked("카톡 아이디 salonkim")).isEqualTo("카톡 아이디 ***");
        assertThat(masked("카톡: salonkim")).isEqualTo("카톡: ***");
        assertThat(masked("카카오톡 salon_kim92 로 연락 주세요")).isEqualTo("카카오톡 *** 로 연락 주세요");
        assertThat(masked("인스타 @salon.kim 보세요")).isEqualTo("인스타 *** 보세요");
        assertThat(masked("텔레그램 id salon123")).isEqualTo("텔레그램 id ***");
        assertThat(masked("open.kakao.com/o/sAbCdEf 로 오세요")).isEqualTo("*** 로 오세요");
        assertThat(masked("https://t.me/salonkim")).isEqualTo("***");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "2026-11-08 오후 3:30까지 보내 드릴게요", "총액 ₩3,800,000", "3800000원이면 됩니다", "주문 #1234 확인했습니다",
            "1차 500,000원", "카카오 API와 카카오 로그인을 붙입니다", "온라인 shop_1 화면", "버전 2.3.1에서 고쳤습니다",
            "10 20 30 40 50", "error on line 300"})
    void leavesOrdinaryNumbersAndWordsAlone(String text) {
        Result result = ContactMasker.mask(text);

        assertThat(result.text()).isEqualTo(text);
        assertThat(result.masked()).isFalse();
    }

    @Test
    void masksSeveralThingsInOneMessage() {
        assertThat(masked("제 번호는 010-1234-5678이고 메일은 a@b.co, 계좌는 110-123-456789입니다."))
                .isEqualTo("제 번호는 ***이고 메일은 ***, 계좌는 ***입니다.");
    }

    @Test
    void emptyTextStaysAsItIs() {
        assertThat(ContactMasker.mask(null)).isEqualTo(new Result(null, false));
        assertThat(ContactMasker.mask("")).isEqualTo(new Result("", false));
    }

    // 리뷰(task-1-review)에서 찾은 정규식 지연, 스택 넘침, 놓친 표기

    @Test
    void longWhitespaceAfterAMessengerNameFinishesQuickly() {
        String text = "카톡" + " ".repeat(4997) + "!";

        Result result = assertTimeoutPreemptively(FAST, () -> ContactMasker.mask(text));

        assertThat(text).hasSize(5000);
        assertThat(result).isEqualTo(new Result(text, false));
    }

    @Test
    void longDottedEmailDomainIsMaskedWithoutOverflowingTheStack() {
        String text = "a@" + "a.".repeat(2495) + "com";

        Result result = assertTimeoutPreemptively(FAST, () -> ContactMasker.mask(text));

        assertThat(result.text()).isEqualTo("***");
    }

    @ParameterizedTest
    @MethodSource("longHostileInputs")
    void finishesQuicklyOnLongHostileInput(String text) {
        assertTimeoutPreemptively(FAST, () -> ContactMasker.mask(text));
    }

    static Stream<String> longHostileInputs() {
        return Stream.of(
                ".".repeat(5000), "@".repeat(5000), "-".repeat(5000), "1 ".repeat(2500), "0 1 0 ".repeat(833),
                "010 ".repeat(1250), "02 ".repeat(1666), "a.".repeat(2500), "a@".repeat(2500), "a ".repeat(2499) + "@",
                "a".repeat(2000) + "@" + "a.".repeat(1499), "공일".repeat(2500), "카톡 아이디" + " ".repeat(4990) + ":",
                "카톡 ".repeat(1666), "line" + " ".repeat(4996), "1588" + " ".repeat(4996), "a" + " ".repeat(4998) + "@");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "010 - 1234 - 5678", "010/1234/5678", "010_1234_5678", "010 12 34 56 78", "０１０-１２３４-５６７８", "０１０－１２３４－５６７８",
            "⓪①⓪-①②③④-⑤⑥⑦⑧", "공일공 1234 5678", "영일영 일이삼사 오육칠팔", "공일공-일이삼사-오육칠팔"})
    void masksMobileNumbersWithLooserSeparatorsLookAlikeDigitsAndKoreanNumerals(String phone) {
        Result result = ContactMasker.mask("제 번호는 " + phone + "입니다.");

        assertThat(result.text()).isEqualTo("제 번호는 ***입니다.");
        assertThat(result.masked()).isTrue();
    }

    @Test
    void masksLandlineAndRepresentativeNumbersWithLooserSeparators() {
        assertThat(masked("매장 02 - 123 - 4567, 본사 031/1234/5678, 대표 1588 1234"))
                .isEqualTo("매장 ***, 본사 ***, 대표 ***");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "salon＠gmail.com", "ｓａｌｏｎ＠ｇｍａｉｌ．ｃｏｍ", "salon골뱅이gmail.com", "salon 골뱅이 gmail.com", "salon(at)gmail.com",
            "salon [at] gmail.com", "salon @ gmail.com"})
    void masksEmailsWrittenToDodgeTheFilter(String email) {
        assertThat(masked("메일은 " + email + " 으로 주세요")).isEqualTo("메일은 *** 으로 주세요");
    }

    @Test
    void masksMoreMessengerNamesAndKakaoShortLinks() {
        assertThat(masked("kko.to/AbCdEf 로 들어오세요")).isEqualTo("*** 로 들어오세요");
        assertThat(masked("tg: @salonkim")).isEqualTo("tg: ***");
        assertThat(masked("signal salon_kim 으로")).isEqualTo("signal *** 으로");
        assertThat(masked("시그널 아이디 salonkim")).isEqualTo("시그널 아이디 ***");
        assertThat(masked("Line ID: salon123")).isEqualTo("Line ID: ***");
        assertThat(masked("line: salonkim")).isEqualTo("line: ***");
        assertThat(masked("카톡으로 salon_kim92 보내 주세요")).isEqualTo("카톡으로 *** 보내 주세요");
        assertThat(masked("카톡아이디 salonkim")).isEqualTo("카톡아이디 ***");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "instagram.com 같은 화면으로 만들어 주세요", "kakao.com 로그인", "discord.js 봇", "버전 3.02.123.4567로 올렸습니다",
            "2026.02.1234 5678", "1990-2000년대 게임처럼", "카카오 identity 연동", "영일만 공사 일정", "ㅋㅋㅋ 좋아요 ① 로그인 ⑩ 결제 3㎏",
            "현재 1800/2000자", "1500 2000원 정도", "screenshot_02_1234_5678.png", "KakaoTalk_20261108_123456789.jpg"})
    void leavesLookAlikeWordsAndNumbersAlone(String text) {
        Result result = ContactMasker.mask(text);

        assertThat(result.text()).isEqualTo(text);
        assertThat(result.masked()).isFalse();
    }

    /** 가린 글은 NFKC로 접은 글이지만, 한글 낱자(ㅋ)는 그대로 두고 글이 길어지는 글자(⑩ → 10)는 접지 않는다. */
    @Test
    void foldsOnlyLookAlikeCharactersAndNeverLengthensTheText() {
        String text = "ㅋㅋ ①번 3㎏ ⑩ ０１０-１２３４-５６７８";

        Result result = ContactMasker.mask(text);

        assertThat(result).isEqualTo(new Result("ㅋㅋ 1번 3㎏ ⑩ ***", true));
        assertThat(result.text().length()).isLessThanOrEqualTo(text.length());
    }

    // 최종 리뷰(S5T1)에서 좁힌 규칙: 띄어 쓴 @, 영어 line·signal·tg 뒤의 콜론, 숫자 목록 속의 15xx·16xx·18xx

    @ParameterizedTest
    @ValueSource(strings = {
            "y = x @ self.weights", "scores = q @ k.transpose", "error on line: 300", "kill signal: SIGTERM", "signal: killed",
            "tg: deploy 끝", "해상도 1600 1200 800 600 중에서", "800 600 1600 1200 1920 1080"})
    void leavesCodeAndNumberListsAlone(String text) {
        Result result = ContactMasker.mask(text);

        assertThat(result.text()).isEqualTo(text);
        assertThat(result.masked()).isFalse();
    }

    @Test
    void masksSpacedAtSignsOnlyBeforeWellKnownMailDomains() {
        assertThat(masked("메일 salon @ naver.com 이요")).isEqualTo("메일 *** 이요");
        assertThat(masked("메일 salon@ daum.net")).isEqualTo("메일 ***");
        assertThat(masked("메일 salon @hanmail.net")).isEqualTo("메일 ***");
        assertThat(masked("메일 salon@mysite.kr")).isEqualTo("메일 ***");
        assertThat(masked("메일 salon 골뱅이 mysite.kr")).isEqualTo("메일 ***");
        assertThat(masked("메일 salon [at] mysite.kr")).isEqualTo("메일 ***");
        assertThat(masked("메일 salon (at) mysite.kr")).isEqualTo("메일 ***");
    }

    @Test
    void englishLineSignalAndTgNeedAnIdLabelOrAMarkedId() {
        assertThat(masked("signal 아이디 salonkim")).isEqualTo("signal 아이디 ***");
        assertThat(masked("tg id: salonkim")).isEqualTo("tg id: ***");
        assertThat(masked("line 계정 salonkim")).isEqualTo("line 계정 ***");
        assertThat(masked("line: kim123")).isEqualTo("line: ***");
        assertThat(masked("tg @salonkim")).isEqualTo("tg ***");
        assertThat(masked("텔레그램: salonkim")).isEqualTo("텔레그램: ***");
        assertThat(masked("라인: salonkim")).isEqualTo("라인: ***");
        assertThat(masked("시그널: salonkim")).isEqualTo("시그널: ***");
        assertThat(masked("telegram: salonkim")).isEqualTo("telegram: ***");
    }

    @Test
    void representativeNumbersNextToOtherDigitGroups() {
        assertThat(masked("대표 1588 1234 1번 누르세요")).isEqualTo("대표 *** 1번 누르세요");
        assertThat(masked("1588-1234 1588-5678")).isEqualTo("*** ***");
        // 받아들인 오탐(Javadoc): 옆에 다른 숫자 묶음이 없으면 해상도도 대표번호로 본다.
        assertThat(masked("1600 1200 해상도")).isEqualTo("*** 해상도");
    }

    @ParameterizedTest
    @ValueSource(strings = {"a @ ", "1588 ", "1600 1200 ", "line: ", "signal: ", "x @ gmail."})
    void finishesQuicklyOnLongRepeatsOfTheNarrowedForms(String unit) {
        String text = unit.repeat(5000 / unit.length());

        assertTimeoutPreemptively(FAST, () -> ContactMasker.mask(text));
    }

    @Test
    void maskingTwiceGivesTheSameText() {
        String sample = "번호 ０１０ - 1234 - 5678, 메일 salon 골뱅이 gmail.com, 카톡: salonkim, 계좌 110-123-456789, "
                + "공일공 1234 5678, 대표 1588 1234, 인스타 @salon.kim, 링크 kko.to/abc";

        String once = masked(sample);

        assertThat(once).isEqualTo("번호 ***, 메일 ***, 카톡: ***, 계좌 ***, ***, 대표 ***, 인스타 ***, 링크 ***");
        assertThat(masked(once)).isEqualTo(once);
    }
}
