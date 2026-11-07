package kr.ac.mjc.codemarket.outsourcing.service;

import static org.assertj.core.api.Assertions.assertThat;

import kr.ac.mjc.codemarket.outsourcing.service.ContactMasker.Result;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 스펙 7.5와 12장: 결제 전 대화의 전화번호, 이메일, 계좌번호, 메신저 ID를 가린다. 잘못 가리면 되돌릴 수 없으므로 흔한 숫자와 낱말은 그대로 둔다. */
class ContactMaskerTest {

    private static String masked(String text) {
        return ContactMasker.mask(text).text();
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
}
