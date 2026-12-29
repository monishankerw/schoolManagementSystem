package com.school.utility;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class UtilityTest {

    @Test
    void generatedPasswordsAlwaysPassThePolicy() {
        for (int i = 0; i < 5_000; i++) {
            assertThat(com.school.security.PasswordPolicy.isStrong(ReferenceGenerator.randomPassword(10))).isTrue();
        }
    }

    @Test
    void amountInWordsUsesIndianNumbering() {
        assertThat(AmountInWords.convert(new BigDecimal("125000"))).isEqualTo("Rupees One Lakh Twenty Five Thousand Only");
        assertThat(AmountInWords.convert(new BigDecimal("10500000.50")))
                .isEqualTo("Rupees One Crore Five Lakh and Fifty Paise Only");
        assertThat(AmountInWords.convert(BigDecimal.ZERO)).isEqualTo("Rupees Zero Only");
    }

    @Test
    void gradeBoundaries() {
        assertThat(GradeCalculator.grade(new BigDecimal("91"))).isEqualTo("A1");
        assertThat(GradeCalculator.grade(new BigDecimal("90.99"))).isEqualTo("A2");
        assertThat(GradeCalculator.grade(new BigDecimal("33"))).isEqualTo("D");
        assertThat(GradeCalculator.grade(new BigDecimal("32.99"))).isEqualTo("E");
        assertThat(GradeCalculator.percentage(new BigDecimal("45"), new BigDecimal("60"))).isEqualByComparingTo("75.00");
        assertThat(GradeCalculator.percentage(BigDecimal.ONE, BigDecimal.ZERO)).isEqualByComparingTo("0");
    }

    @Test
    void pageableWhitelistsSortAndCapsSize() {
        Pageable p = PageUtils.pageable(-3, 10_000, "password,desc", Set.of("name"), Sort.by("id"));
        assertThat(p.getPageNumber()).isZero();
        assertThat(p.getPageSize()).isEqualTo(PageUtils.MAX_SIZE);
        assertThat(p.getSort()).isEqualTo(Sort.by("id"));

        Pageable ok = PageUtils.pageable(2, 20, "name,desc", Set.of("name"), Sort.by("id"));
        assertThat(ok.getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "name"));
    }

    @Test
    void queryStringSkipsBlankAndEncodes() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("q", "a&b c");
        params.put("classId", null);
        params.put("status", "");
        assertThat(PageUtils.queryString(params)).isEqualTo("q=a%26b+c");
        assertThat(PageUtils.normalize("   ")).isNull();
    }

    @Test
    void excelSanitizesFormulaInjectionAndProducesWorkbook() {
        assertThat(ExcelExporter.sanitize("=HYPERLINK(\"x\")")).startsWith("'=");
        assertThat(ExcelExporter.sanitize("Rahul")).isEqualTo("Rahul");
        byte[] bytes = ExcelExporter.export("S", List.of("A", "B"), List.of(List.of("x", new BigDecimal("1.5"))));
        assertThat(bytes).isNotEmpty();
        assertThat(new String(bytes, 0, 2)).isEqualTo("PK");
    }

    @Test
    void jsonIsSafeInsideScriptTags() {
        assertThat(JsonUtils.toJson(Map.of("x", "</script><b>"))).doesNotContain("<").doesNotContain(">");
    }

    @Test
    void referenceFormats() {
        assertThat(ReferenceGenerator.receiptNo(java.time.LocalDate.of(2026, 4, 5), 42)).isEqualTo("RCP-20260405-000042");
        assertThat(ReferenceGenerator.admissionNo(2026, 7)).isEqualTo("ADM202600007");
        assertThat(ReferenceGenerator.randomPassword(12)).hasSize(12);
        assertThat(ReferenceGenerator.idempotencyKey()).isNotEqualTo(ReferenceGenerator.idempotencyKey());
    }
}
