package kr.ac.mjc.codemarket.market.model;

import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.junit.jupiter.api.Test;

class LicenseTierTest {

    private final Product executable = new Product(user(1), ProductType.EXECUTABLE, ProductCategory.UTILITY, "t", "s", "d");
    private final Product source = new Product(user(1), ProductType.SOURCE, ProductCategory.WEB_TEMPLATE, "t", "s", "d");

    @Test
    void executableUsesKeyTierOnly() {
        assertThat(new LicenseTier(executable, LicenseTierType.KEY, 29_000, 1).getDeviceLimit()).isEqualTo(1);
        assertThatThrownBy(() -> new LicenseTier(executable, LicenseTierType.PERSONAL, 29_000, null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void sourceUsesLicenseTiersOnly() {
        assertThat(new LicenseTier(source, LicenseTierType.COMMERCIAL, 89_000, null).getTier()).isEqualTo(LicenseTierType.COMMERCIAL);
        assertThatThrownBy(() -> new LicenseTier(source, LicenseTierType.KEY, 89_000, 1)).isInstanceOf(BusinessException.class);
    }

    @Test
    void priceIsFreeOrAtLeastOneThousandWon() {
        assertThatThrownBy(() -> new LicenseTier(source, LicenseTierType.PERSONAL, 999, null)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> new LicenseTier(source, LicenseTierType.PERSONAL, 500, null)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> new LicenseTier(source, LicenseTierType.PERSONAL, -1, null)).isInstanceOf(BusinessException.class);
        assertThat(new LicenseTier(source, LicenseTierType.PERSONAL, 0, null).getPrice()).isZero();
        LicenseTier tier = new LicenseTier(source, LicenseTierType.PERSONAL, 1_000, null);
        tier.changePrice(0);
        assertThat(tier.getPrice()).isZero();
        assertThatThrownBy(() -> tier.changePrice(1)).isInstanceOf(BusinessException.class);
        tier.changePrice(2_000);
        assertThat(tier.getPrice()).isEqualTo(2_000);
    }

    @Test
    void soldTierIsDeactivatedNotDeleted() {
        LicenseTier tier = new LicenseTier(source, LicenseTierType.PERSONAL, 1_000, null);
        assertThat(tier.isActive()).isTrue();
        tier.deactivate();
        assertThat(tier.isActive()).isFalse();
    }

    @Test
    void deactivatedTierCanBeSoldAgain() {
        LicenseTier tier = new LicenseTier(source, LicenseTierType.PERSONAL, 1_000, null);
        tier.deactivate();
        tier.activate();
        assertThat(tier.isActive()).isTrue();
    }
}
