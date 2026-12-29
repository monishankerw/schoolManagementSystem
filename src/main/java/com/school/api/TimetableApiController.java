package com.school.api;

import com.school.dto.*;
import com.school.dto.ApiModels.*;
import com.school.entity.*;
import com.school.entity.enums.*;
import com.school.exception.BusinessException;
import com.school.security.SecurityUser;
import com.school.service.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Weekly timetable of a section or a teacher. */
@RestController
@RequestMapping("/api/timetable")
@PreAuthorize("hasAnyRole('OWNER','PRINCIPAL','TEACHER')")
public class TimetableApiController {

    private final TimetableService timetable;

    public TimetableApiController(TimetableService timetable) {
        this.timetable = timetable;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<SlotView> section(@RequestParam Long sectionId) {
        return SlotView.of(timetable.sectionGrid(sectionId));
    }

    @GetMapping("/teacher/{teacherId}")
    @Transactional(readOnly = true)
    public List<SlotView> teacher(@PathVariable Long teacherId) {
        timetable.getTeacher(teacherId);
        return SlotView.of(timetable.teacherGrid(teacherId));
    }

    @GetMapping("/my")
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('TEACHER')")
    public List<SlotView> mine(@AuthenticationPrincipal SecurityUser user) {
        return timetable.teacherOfUser(user.getId()).map(t -> SlotView.of(timetable.teacherGrid(t.getId()))).orElse(List.of());
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public SlotView get(@PathVariable Long id) {
        return SlotView.of(timetable.get(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    @ResponseStatus(HttpStatus.CREATED)
    public SlotView create(@Valid @RequestBody TimetableForm form) {
        form.setId(null);
        requireTimes(form);
        return SlotView.of(timetable.get(timetable.create(form).getId()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    public SlotView update(@PathVariable Long id, @Valid @RequestBody TimetableForm form) {
        form.setId(id);
        requireTimes(form);
        timetable.update(id, form);
        return SlotView.of(timetable.get(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER','PRINCIPAL')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        timetable.delete(id);
    }

    private static void requireTimes(TimetableForm form) {
        if (form.getStartTime() != null && form.getEndTime() != null && !form.getEndTime().isAfter(form.getStartTime())) {
            throw new BusinessException("End time must be after the start time.");
        }
    }
}
