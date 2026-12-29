package com.school.performance;

import com.school.security.CustomUserDetailsService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * The database may be a network hop away (a managed cloud MySQL), so the number of round trips decides how fast a
 * page is. This opens every page and fails when one starts to need many more queries or transactions.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PageQueryBudgetIT {

    private static final int MAX_STATEMENTS = 15;
    private static final int MAX_TRANSACTIONS = 6;

    @Autowired MockMvc mvc;
    @Autowired CustomUserDetailsService users;
    @Autowired EntityManagerFactory emf;
    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings;

    private Statistics stats;

    record Cost(String role, String url, long statements, long transactions) {
        @Override
        public String toString() {
            return String.format("%-10s %-45s %3d statements %3d transactions", role, url, statements, transactions);
        }
    }

    @BeforeEach
    void enable() {
        stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
    }

    @AfterEach
    void disable() {
        stats.setStatisticsEnabled(false);
    }

    /** Cost of a page once caches are warm, or null when it is not an HTML page this user can open. */
    private Cost cost(String username, String url) throws Exception {
        var principal = user(users.loadUserByUsername(username));
        mvc.perform(get(url).with(principal));
        stats.clear();
        MockHttpServletResponse response = mvc.perform(get(url).with(principal)).andReturn().getResponse();
        boolean page = response.getStatus() == 200 && response.getForwardedUrl() != null
                && !MediaType.APPLICATION_JSON_VALUE.equals(response.getContentType());
        return page ? new Cost(username, url, stats.getPrepareStatementCount(), stats.getTransactionCount()) : null;
    }

    private TreeSet<String> pages() {
        TreeSet<String> urls = new TreeSet<>();
        mappings.getHandlerMethods().forEach((info, method) -> {
            if (method.getBeanType().getPackageName().equals("com.school.controller")
                    && info.getMethodsCondition().getMethods().contains(RequestMethod.GET)) {
                info.getPatternValues().forEach(p -> urls.add(p.replaceAll("\\{[^}]+}", "1")));
            }
        });
        urls.removeIf(u -> u.contains("logout"));
        return urls;
    }

    @Test
    void everyPageStaysWithinItsQueryBudget() throws Exception {
        List<Cost> costs = new ArrayList<>();
        for (String username : List.of("admin", "teacher", "parent", "student")) {
            for (String url : pages()) {
                Cost c = cost(username, url);
                if (c != null) {
                    costs.add(c);
                }
            }
        }
        assertThat(costs).hasSizeGreaterThan(40);
        assertThat(costs).allSatisfy(c -> {
            assertThat(c.statements()).as(c.toString()).isLessThanOrEqualTo(MAX_STATEMENTS);
            assertThat(c.transactions()).as(c.toString()).isLessThanOrEqualTo(MAX_TRANSACTIONS);
        });
    }
}
