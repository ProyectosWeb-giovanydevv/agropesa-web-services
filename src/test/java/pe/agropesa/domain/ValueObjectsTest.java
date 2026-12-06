package pe.agropesa.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import pe.agropesa.accounts.domain.Email;
import pe.agropesa.accounts.domain.Logo;
import pe.agropesa.accounts.domain.Ruc;
import pe.agropesa.shared.domain.BusinessRuleException;
import pe.agropesa.shared.domain.Kilograms;
import pe.agropesa.shared.domain.PricePerKg;

/** Rules of the value objects: RUC, kilograms, price per kg, e-mail and logo. */
class ValueObjectsTest {

    @Test
    void validRucWithCheckDigit() {
        assertThat(new Ruc("20100070970").number()).isEqualTo("20100070970");
        assertThat(new Ruc(" 10467793549 ").number()).isEqualTo("10467793549");
        assertThat(Ruc.optional("  ")).isNull();
    }

    @Test
    void invalidRucIsRejected() {
        assertThatThrownBy(() -> new Ruc("20100070971")).isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("verificador");
        assertThatThrownBy(() -> new Ruc("30100070970")).hasMessageContaining("empezar");
        assertThatThrownBy(() -> new Ruc("2010007097")).hasMessageContaining("11 dígitos");
        assertThatThrownBy(() -> new Ruc("2010007097A")).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void kilogramsAreNeverNegativeAndRoundToTwoDecimals() {
        assertThat(Kilograms.of("10.005").value()).isEqualByComparingTo("10.01");
        assertThatThrownBy(() -> Kilograms.of("-1")).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> Kilograms.positive(BigDecimal.ZERO, "kilos")).hasMessageContaining("mayor que cero");
        assertThatThrownBy(() -> Kilograms.of("1000001")).hasMessageContaining("máximo");
    }

    @Test
    void pricePerKgTimesKilogramsGivesTheAmount() {
        PricePerKg price = PricePerKg.of(new BigDecimal("1.35"));
        assertThat(price.times(Kilograms.of("102.50")).amount()).isEqualByComparingTo("138.38");
        assertThatThrownBy(() -> PricePerKg.of(BigDecimal.ZERO)).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> PricePerKg.of(new BigDecimal("-2"))).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void emailIsNormalized() {
        assertThat(new Email("  Papa@Correo.PE ").value()).isEqualTo("papa@correo.pe");
        assertThatThrownBy(() -> new Email("no-at-sign")).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void logoOnlyAcceptsPngOrJpg() {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0};
        assertThat(Logo.of(png).contentType()).isEqualTo("image/png");
        assertThatThrownBy(() -> Logo.of("<svg/>".getBytes())).hasMessageContaining("PNG o JPG");
    }
}
