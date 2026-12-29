package com.school.service;

import com.school.entity.enums.RoleName;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Exposes the guide's page links to tests in other packages. */
public final class GuideLinks {

    private GuideLinks() {
    }

    public static Map<RoleName, List<String>> byRole() {
        return GuidePdfService.FLOWS.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                e -> e.getValue().steps().stream().map(GuidePdfService.Step::path).toList()));
    }
}
