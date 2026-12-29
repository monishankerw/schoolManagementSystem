package com.school.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionSettingsTest {

    @Test
    void namesEveryMissingSetting() {
        MockEnvironment environment = new MockEnvironment();
        ProductionSettings.REQUIRED.forEach(name -> environment.setProperty(name, "secret-value"));
        assertThatCode(() -> ProductionSettings.check(environment)).doesNotThrowAnyException();

        environment.setProperty("APP_BASE_URL", " ");
        environment.setProperty("DB_PASSWORD", "");
        assertThatThrownBy(() -> ProductionSettings.check(environment)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DB_PASSWORD, APP_BASE_URL").hasMessageNotContaining("secret-value");
    }
}
